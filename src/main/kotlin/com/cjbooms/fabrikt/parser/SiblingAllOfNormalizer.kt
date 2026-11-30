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
 * The rewrite skips two cases and leaves them to the existing validation or to [ComposedOneOfNormalizer]:
 * a schema that combines `allOf` with `oneOf` or `anyOf`, and a schema whose own sub-paths other schemas reference.
 * `additionalProperties`, `discriminator` and annotations stay on the outer schema.
 */
internal object SiblingAllOfNormalizer {
    private val unionKeywords = listOf("oneOf", "anyOf")

    /** Returns true when at least one component schema was rewritten in place. */
    fun normalize(root: JsonNode): Boolean {
        val schemas = root.path("components").path("schemas") as? ObjectNode ?: return false
        val references = root.findValues("\$ref").map { it.asText() }.toSet()
        return schemas
            .properties()
            .map { (name, schema) -> schema is ObjectNode && rewrite(name, schema, references, root) }
            .any { it }
    }

    private fun rewrite(
        name: String,
        schema: ObjectNode,
        references: Set<String>,
        root: JsonNode,
    ): Boolean {
        val properties = schema.path("properties")
        if (!properties.isObject || properties.isEmpty || isReferencedBySubPath(name, references)) return false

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

    private fun isReferencedBySubPath(
        name: String,
        references: Set<String>,
    ): Boolean {
        val subPathPrefix = "#/components/schemas/" + name.replace("~", "~0").replace("/", "~1") + "/"
        return references.any { it.startsWith(subPathPrefix) }
    }

    private fun referencesObjectSchema(
        variant: JsonNode,
        root: JsonNode,
    ): Boolean {
        val reference = variant.path("\$ref").asText()
        if (!reference.startsWith("#/components/schemas/")) return false
        val target = root.at(reference.removePrefix("#"))
        return target.path("type").asText() == "object" || target.has("properties") || target.has("allOf")
    }
}
