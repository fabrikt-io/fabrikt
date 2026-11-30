package com.cjbooms.fabrikt.parser

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ArrayNode
import com.fasterxml.jackson.databind.node.ObjectNode

/**
 * In OAS 3.0 every keyword of a schema object is a conjunct. A component schema that declares `properties`
 * (and `required`) beside `allOf` therefore equals the same schema with one extra `allOf` member holding them.
 * A sibling property that redefines an inherited property stays in place, so validation rejects the schema.
 */
internal object SiblingAllOfNormalizer {
    fun normalize(root: JsonNode): Boolean {
        val schemas = root.path("components").path("schemas") as? ObjectNode ?: return false
        var changed = false
        schemas.properties().asSequence().toList().forEach { (_, schema) ->
            if (schema is ObjectNode && normalizeSchema(schema, root)) changed = true
        }
        return changed
    }

    private fun normalizeSchema(
        schema: ObjectNode,
        root: JsonNode,
    ): Boolean {
        val allOf = schema.path("allOf") as? ArrayNode ?: return false
        if (allOf.isEmpty || schema.has("oneOf") || schema.has("anyOf")) return false
        val properties = schema.path("properties")
        if (!properties.isObject || properties.isEmpty) return false
        val inherited = allOf.flatMap { inheritedPropertyNames(it, root, emptySet()) }.toSet()
        if (properties.fieldNames().asSequence().any { it in inherited }) return false

        val member = allOf.addObject().put("type", "object")
        member.set<JsonNode>("properties", schema.remove("properties"))
        schema.remove("required")?.let { member.set<JsonNode>("required", it) }
        return true
    }

    private fun inheritedPropertyNames(
        node: JsonNode,
        root: JsonNode,
        seen: Set<JsonNode>,
    ): Set<String> {
        val ref = node.path("\$ref").asText()
        val target = if (ref.startsWith("#/")) root.at(ref.removePrefix("#")) else node
        if (target.isMissingNode || target in seen) return emptySet()
        return target
            .path("properties")
            .fieldNames()
            .asSequence()
            .toSet() +
            target.path("allOf").flatMap { inheritedPropertyNames(it, root, seen + setOf(target)) }
    }
}
