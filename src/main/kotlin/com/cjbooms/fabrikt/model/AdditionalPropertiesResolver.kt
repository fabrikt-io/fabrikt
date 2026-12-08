package com.cjbooms.fabrikt.model

import com.cjbooms.fabrikt.model.PropertyInfo.AdditionalProperties
import com.cjbooms.fabrikt.util.NormalisedString.camelCase
import com.cjbooms.fabrikt.util.SchemaParserExtensions.discriminatedRoot
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isPolymorphicSuperType
import com.cjbooms.fabrikt.model.OpenApi3Document as OpenApi3
import com.cjbooms.fabrikt.model.OpenApiSchema as Schema

internal object AdditionalPropertiesResolver {
    fun Schema.nameAdditionalProperties(
        map: AdditionalProperties,
        declaredNames: Set<String>,
        api: OpenApi3,
    ): AdditionalProperties {
        if (map.closed) return map
        val hierarchyRoot =
            when {
                isPolymorphicSuperType() -> this
                map.isInherited -> discriminatedRoot()
                else -> null
            }
        val occupiedNames =
            if (hierarchyRoot != null) {
                // Inherited maps need the same Kotlin name on the parent and its subclasses.
                declaredNames + (listOf(hierarchyRoot) + api.allOfDescendants(hierarchyRoot)).declaredPropertyNames()
            } else {
                declaredNames
            }
        val availableName =
            if (AdditionalProperties.DEFAULT_NAME in occupiedNames) {
                generateSequence("additionalProperties") { "_$it" }.first { it !in occupiedNames }
            } else {
                AdditionalProperties.DEFAULT_NAME
            }
        return if (map.name == availableName) map else map.copy(name = availableName)
    }

    private fun List<Schema>.declaredPropertyNames(): Set<String> {
        val names = mutableSetOf<String>()
        val visited = mutableSetOf<String>()
        val pending = ArrayDeque(this)
        while (pending.isNotEmpty()) {
            val schema = pending.removeFirst()
            if (!visited.add(schema.jsonReference)) continue
            schema.properties.keys.mapTo(names) { it.camelCase() }
            pending.addAll(schema.allOfSchemas)
            pending.addAll(schema.anyOfSchemas)
        }
        return names
    }

    // Follows the intent of the author, not the strict `allOf` semantics of JSON Schema (see README).
    fun Schema.resolveAdditionalProperties(
        properties: List<PropertyInfo>,
        api: OpenApi3,
    ): List<PropertyInfo> {
        val maps = properties.filterIsInstance<AdditionalProperties>()
        val resolved =
            inheritedMap(maps)?.let { if (forbidsAdditionalProperties) it.copy(closed = true) else it }
                ?: ownMap(maps)?.takeIf { isPolymorphicSuperType() }?.widenedAcross(api.allOfDescendants(this))
                ?: return properties
        return properties.filterNot { it is AdditionalProperties } + resolved
    }

    private fun Schema.inheritedMap(maps: List<AdditionalProperties>) = maps.firstOrNull { it.isInherited && !it.isDeclaredBy(this) }

    private fun Schema.ownMap(maps: List<AdditionalProperties>) = maps.firstOrNull { it.isDeclaredBy(this) }

    private fun AdditionalProperties.isDeclaredBy(schema: Schema) = parentSchema.jsonReference == schema.jsonReference

    private fun AdditionalProperties.widenedAcross(descendants: List<Schema>) =
        if (descendants.any { valueTypeDiffersIn(it) }) copy(widened = true) else this

    private fun AdditionalProperties.valueTypeDiffersIn(descendant: Schema) =
        descendant.declaresAdditionalProperties &&
            !descendant.forbidsAdditionalProperties &&
            AdditionalProperties.typeInfoOf(descendant.additionalPropertiesSchema, direction) != typeInfo
}
