package com.cjbooms.fabrikt.generators.model

import com.cjbooms.fabrikt.model.OpenApiSchema
import com.cjbooms.fabrikt.util.OneOfSuperInterfaceCache
import com.cjbooms.fabrikt.util.SchemaParserExtensions.componentKey
import com.cjbooms.fabrikt.util.SchemaParserExtensions.hasDiscriminator
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isOneOfSuperInterface

/**
 * Identifies discriminated `oneOf` sealed-interface hierarchies whose connected component uses
 * more than one distinct discriminator property name (e.g. nested `direction -> status -> country`
 * unions, or unions sharing leaves across different discriminator fields).
 *
 * `kotlinx.serialization`'s default `SealedClassSerializer` flattens a sealed hierarchy into a
 * single discriminator and rejects duplicate `@SerialName` values or conflicting backing fields.
 * Every discriminated `oneOf` union in a multi-discriminator connected component therefore uses
 * `JsonContentPolymorphicSerializer` instead, and its concrete leaves retain their discriminator
 * properties with fixed defaults.
 */
internal class ContentPolymorphicOneOfAnalyzer(
    allSchemas: List<OpenApiSchema>,
    oneOfInterfaceCache: OneOfSuperInterfaceCache = OneOfSuperInterfaceCache(allSchemas),
) {
    private val parentsOf: Map<String, List<OpenApiSchema>>
    private val contentPolymorphicUnions: Set<String>
    private val contentPolymorphicNodes: Set<String>

    init {
        val unionByRef = linkedMapOf<String, OpenApiSchema>()
        val pendingUnions = ArrayDeque<OpenApiSchema>()

        fun enqueueUnion(schema: OpenApiSchema) {
            if (schema.hasDiscriminator() && unionByRef.putIfAbsent(schema.jsonReference, schema) == null) {
                pendingUnions.add(schema)
            }
        }

        allSchemas.forEach { schema ->
            if (schema.isOneOfSuperInterface()) {
                enqueueUnion(schema)
            }
            oneOfInterfaceCache.find(schema).forEach(::enqueueUnion)
        }

        val adjacency = linkedMapOf<String, MutableSet<String>>()
        val parentMap = linkedMapOf<String, MutableList<OpenApiSchema>>()

        while (pendingUnions.isNotEmpty()) {
            val union = pendingUnions.removeFirst()
            val unionRef = union.jsonReference
            adjacency.getOrPut(unionRef) { linkedSetOf() }
            for (member in union.oneOfSchemas) {
                if (member.isOneOfSuperInterface()) {
                    enqueueUnion(member)
                }
                val memberRef = member.jsonReference
                adjacency.getOrPut(unionRef) { linkedSetOf() }.add(memberRef)
                adjacency.getOrPut(memberRef) { linkedSetOf() }.add(unionRef)
                val parents = parentMap.getOrPut(memberRef) { mutableListOf() }
                if (parents.none { it.jsonReference == unionRef }) {
                    parents.add(union)
                }
            }
        }

        val visited = mutableSetOf<String>()
        val polyUnions = mutableSetOf<String>()
        val polyNodes = mutableSetOf<String>()

        for (startRef in adjacency.keys) {
            if (!visited.add(startRef)) continue
            val component = mutableListOf<String>()
            val queue = ArrayDeque<String>()
            queue.add(startRef)
            while (queue.isNotEmpty()) {
                val current = queue.removeFirst()
                component.add(current)
                for (neighbor in adjacency[current].orEmpty()) {
                    if (visited.add(neighbor)) {
                        queue.add(neighbor)
                    }
                }
            }

            val componentUnions = component.mapNotNull { unionByRef[it] }
            val distinctDiscriminators =
                componentUnions.mapNotNull { it.discriminator.propertyName }.toSet()
            if (distinctDiscriminators.size > 1) {
                componentUnions.forEach { polyUnions.add(it.jsonReference) }
                polyNodes.addAll(component)
            }
        }

        parentsOf = parentMap
        contentPolymorphicUnions = polyUnions
        contentPolymorphicNodes = polyNodes
    }

    fun isContentPolymorphicUnion(schema: OpenApiSchema): Boolean = schema.jsonReference in contentPolymorphicUnions

    fun isContentPolymorphicMember(schema: OpenApiSchema): Boolean = schema.jsonReference in contentPolymorphicNodes

    /**
     * Resolves unambiguous discriminator property defaults for [schema] by walking upwards through
     * all discriminated `oneOf` ancestors in the hierarchy.
     */
    fun discriminatorDefaultsFor(schema: OpenApiSchema): Map<String, String> {
        if (!isContentPolymorphicMember(schema)) return emptyMap()

        val valuesByProperty = linkedMapOf<String, MutableSet<String>>()
        val visited = mutableSetOf(schema.jsonReference)
        val queue = ArrayDeque<OpenApiSchema>()
        queue.add(schema)

        while (queue.isNotEmpty()) {
            val child = queue.removeFirst()
            for (parent in parentsOf[child.jsonReference].orEmpty()) {
                val propertyName = parent.discriminator.propertyName ?: continue
                val keys = mappingKeysForMember(parent, child)
                if (keys.isNotEmpty()) {
                    valuesByProperty.getOrPut(propertyName) { linkedSetOf() }.addAll(keys)
                }
                if (visited.add(parent.jsonReference)) {
                    queue.add(parent)
                }
            }
        }

        return valuesByProperty
            .mapNotNull { (prop, values) ->
                values.singleOrNull()?.let { prop to it }
            }.toMap()
    }

    private fun mappingKeysForMember(
        parent: OpenApiSchema,
        member: OpenApiSchema,
    ): Set<String> {
        val mappings = parent.discriminator.mappings
        if (mappings.isEmpty()) {
            return setOfNotNull(member.name)
        }
        val memberKey = member.componentKey()
        val memberName = member.name
        return mappings
            .filterValues { ref ->
                val refKey = ref.substringAfterLast('/')
                refKey == memberKey || (memberName != null && refKey == memberName)
            }.keys
    }
}
