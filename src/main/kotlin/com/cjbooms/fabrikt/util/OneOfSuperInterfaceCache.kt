package com.cjbooms.fabrikt.util

import com.cjbooms.fabrikt.model.OpenApiSchema
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isInlinedOneOfSuperInterface
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isInlinedOneOfUnderTopLevelArrayDefinition
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isOneOfSuperInterface
import com.cjbooms.fabrikt.util.SchemaParserExtensions.nestedArrayItems
import com.cjbooms.fabrikt.util.SchemaParserExtensions.propertiesInInlineObjects
import com.cjbooms.fabrikt.util.SchemaParserExtensions.safeName

internal class OneOfSuperInterfaceCache(
    private val schemas: List<OpenApiSchema>,
) {
    private class Index(
        val topLevelByMemberName: Map<String, List<OpenApiSchema>>,
        val inlineByMemberName: Map<String, List<Pair<OpenApiSchema, OpenApiSchema>>>,
        val topLevelArrayByMemberName: Map<String, List<OpenApiSchema>>,
    )

    private val index: Index by lazy { buildIndex() }

    private fun buildIndex(): Index {
        val topLevelByMemberName = mutableMapOf<String, MutableList<OpenApiSchema>>()
        val inlineByMemberName = mutableMapOf<String, MutableList<Pair<OpenApiSchema, OpenApiSchema>>>()
        val topLevelArrayByMemberName = mutableMapOf<String, MutableList<OpenApiSchema>>()

        for (schema in schemas) {
            // Top-level oneOf schemas
            val oneOfMembers = schema.oneOfSchemas
            if (oneOfMembers.isNotEmpty() && schema.isOneOfSuperInterface()) {
                for (memberName in oneOfMembers.map { it.safeName() }.distinct()) {
                    topLevelByMemberName.getOrPut(memberName) { mutableListOf() }.add(schema)
                }
            }

            // Inline oneOf within properties of all schemas
            for (property in schema.propertiesInInlineObjects()) {
                for (items in property.nestedArrayItems()) {
                    if (items.isInlinedOneOfSuperInterface()) {
                        for (memberName in items.oneOfSchemas.map { it.safeName() }.distinct()) {
                            inlineByMemberName.getOrPut(memberName) { mutableListOf() }.add(items to schema)
                        }
                    }
                }
                if (property.isInlinedOneOfSuperInterface()) {
                    for (memberName in property.oneOfSchemas.map { it.safeName() }.distinct()) {
                        inlineByMemberName.getOrPut(memberName) { mutableListOf() }.add(property to schema)
                    }
                }
            }

            // Top-level named array schemas whose items form a oneOf super interface
            val items = schema.itemsSchema
            if (items.isInlinedOneOfUnderTopLevelArrayDefinition()) {
                for (memberName in items.oneOfSchemas.map { it.safeName() }.distinct()) {
                    topLevelArrayByMemberName.getOrPut(memberName) { mutableListOf() }.add(schema)
                }
            }
        }

        return Index(topLevelByMemberName, inlineByMemberName, topLevelArrayByMemberName)
    }

    fun matchesCandidates(candidates: List<OpenApiSchema>): Boolean =
        schemas === candidates ||
            (schemas.size == candidates.size && schemas.indices.all { schemas[it] === candidates[it] })

    fun find(schema: OpenApiSchema): List<OpenApiSchema> {
        val idx = index
        val targetName = schema.safeName()
        val topLevelCandidates = idx.topLevelByMemberName[targetName]
        val topLevel = topLevelCandidates?.filter { it.oneOfSchemas.contains(schema) }.orEmpty()
        val inlineEntries = idx.inlineByMemberName[targetName].orEmpty()
        inlineEntries.forEach { (inline, enclosing) ->
            ModelNameRegistry.preRegisterInlineSchema(inline, enclosing)
        }
        val topLevelArray = idx.topLevelArrayByMemberName[targetName].orEmpty()
        if (topLevel.isEmpty() && inlineEntries.isEmpty() && topLevelArray.isEmpty()) {
            return emptyList()
        }
        return buildList(topLevel.size + inlineEntries.size + topLevelArray.size) {
            addAll(topLevel)
            inlineEntries.forEach { add(it.first) }
            addAll(topLevelArray)
        }.distinctBy { it.jsonReference }
    }
}
