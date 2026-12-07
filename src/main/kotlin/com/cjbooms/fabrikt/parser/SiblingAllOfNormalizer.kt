package com.cjbooms.fabrikt.parser

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ArrayNode
import com.fasterxml.jackson.databind.node.ObjectNode

/**
 * Rewrites a component schema that declares `properties` (and `required`) beside `allOf`, `oneOf` or `anyOf`.
 *
 * In OAS 3.0 every keyword of a schema object is a conjunct, so the sibling keywords equal an extra `allOf` member.
 * A `oneOf` or `anyOf` moves into a second member, but only when every variant references an object schema.
 *
 * A schema that combines `allOf` with `oneOf` or `anyOf` is left to [ComposedOneOfNormalizer].
 * `additionalProperties`, `discriminator` and annotations stay on the outer schema.
 */
internal object SiblingAllOfNormalizer {
    private val unionKeywords = listOf("oneOf", "anyOf")

    /** Returns true when at least one component schema was rewritten in place. */
    fun normalize(root: JsonNode): Boolean {
        val schemas = root.path("components").path("schemas") as? ObjectNode ?: return false
        return schemas
            .properties()
            .map { (_, schema) -> schema is ObjectNode && rewrite(schema, root) }
            .any { it }
    }

    private fun rewrite(
        schema: ObjectNode,
        root: JsonNode,
    ): Boolean {
        val properties = schema.path("properties")
        if (!properties.isObject || properties.isEmpty) return false

        val allOf = schema.path("allOf") as? ArrayNode
        val unions = unionKeywords.filter { schema.has(it) }
        val members =
            when {
                unions.isEmpty() -> allOf?.takeIf { !it.isEmpty } ?: return false
                unions.size == 1 && allOf == null && schema.path(unions.single()).all { referencesObjectSchema(it, root) } ->
                    schema.putArray("allOf")
                else -> return false
            }
        val union = unions.singleOrNull()?.let { it to schema.remove(it) }

        members.add(siblingMember(schema))
        union?.let { (keyword, variants) -> members.addObject().set<JsonNode>(keyword, variants) }
        return true
    }

    /** Moves `properties` and `required` out of [schema] into a new object schema. */
    private fun siblingMember(schema: ObjectNode): ObjectNode =
        schema.objectNode().put("type", "object").also { member ->
            member.set<JsonNode>("properties", schema.remove("properties"))
            schema.remove("required")?.let { member.set<JsonNode>("required", it) }
        }

    private fun referencesObjectSchema(
        variant: JsonNode,
        root: JsonNode,
    ): Boolean {
        val reference = variant.path("\$ref").asText().withDecodedJsonPointerFragment()
        if (!reference.startsWith("#/components/schemas/")) return false
        val target = root.at(reference.removePrefix("#"))
        return target.path("type").asText() == "object" || target.has("properties") || target.has("allOf")
    }
}
