package com.cjbooms.fabrikt.parser

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ArrayNode
import com.fasterxml.jackson.databind.node.ObjectNode

/**
 * In OAS 3.0 every keyword of a schema object is a conjunct. A component schema that declares `properties`
 * (and `required`) beside `allOf`, `oneOf` or `anyOf` therefore equals the same schema with those keywords
 * in an extra `allOf` member. `oneOf` and `anyOf` qualify only when every variant references an object schema.
 * A schema that combines `allOf` with `oneOf` or `anyOf` is left to
 * [ComposedOneOfNormalizer]. A schema whose own sub-paths other schemas reference stays unchanged.
 */
internal object SiblingAllOfNormalizer {
    private val unionKeywords = listOf("oneOf", "anyOf")

    fun normalize(root: JsonNode): Boolean {
        val schemas = root.path("components").path("schemas") as? ObjectNode ?: return false
        val references = root.findValues("\$ref").map { it.asText() }.toSet()
        var changed = false
        schemas.properties().asSequence().toList().forEach { (name, schema) ->
            if (schema is ObjectNode && normalizeSchema(name, schema, references, root)) changed = true
        }
        return changed
    }

    private fun normalizeSchema(
        name: String,
        schema: ObjectNode,
        references: Set<String>,
        root: JsonNode,
    ): Boolean {
        val properties = schema.path("properties")
        if (!properties.isObject || properties.isEmpty) return false
        val subPathPrefix = "#/components/schemas/" + name.replace("~", "~0").replace("/", "~1") + "/"
        if (references.any { it.startsWith(subPathPrefix) }) return false

        val allOf = schema.path("allOf") as? ArrayNode
        val unions = unionKeywords.filter { schema.has(it) }
        val members =
            when {
                allOf != null && !allOf.isEmpty && unions.isEmpty() -> allOf
                allOf == null && unions.size == 1 && schema.path(unions.single()).all { isObjectReference(it, root) } ->
                    schema.putArray("allOf")
                else -> return false
            }
        val union = unions.singleOrNull()?.let { it to schema.remove(it) }

        val member = members.addObject().put("type", "object")
        member.set<JsonNode>("properties", schema.remove("properties"))
        schema.remove("required")?.let { member.set<JsonNode>("required", it) }
        union?.let { (keyword, value) -> members.addObject().set<JsonNode>(keyword, value) }
        return true
    }

    private fun isObjectReference(
        variant: JsonNode,
        root: JsonNode,
    ): Boolean {
        val ref = variant.path("\$ref").asText()
        if (!ref.startsWith("#/components/schemas/")) return false
        val target = root.at(ref.removePrefix("#"))
        return target.path("type").asText() == "object" || target.has("properties") || target.has("allOf")
    }
}
