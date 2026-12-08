package com.cjbooms.fabrikt.parser

import com.cjbooms.fabrikt.parser.ComposedOneOfNormalizer.resolve
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ArrayNode
import com.fasterxml.jackson.databind.node.ObjectNode
import java.util.logging.Logger

/**
 * Drops the `oneOf` of a discriminated parent whose variants extend it through `allOf`, so the parent generates as a class hierarchy.
 * A parent whose variants cannot form one hierarchy loses its `oneOf` and `discriminator` instead.
 */
internal object CircularOneOfParentNormalizer {
    private val logger = Logger.getGlobal()

    /** Returns true when at least one component schema was rewritten in place. */
    fun normalize(root: JsonNode): Boolean {
        val schemas = root.path("components").path("schemas") as? ObjectNode ?: return false
        val parents =
            schemas
                .properties()
                .mapNotNull { (name, schema) -> (schema as? ObjectNode)?.takeIf { isCircularParent(it, root) }?.let { name to it } }
        // Decide every parent before rewriting any, so the result does not depend on schema order.
        parents
            .map { (name, parent) -> Triple(name, parent, unsupportedCause(parent, root)) }
            .forEach { (name, parent, cause) -> if (cause == null) rewrite(name, parent, root) else degrade(name, parent, cause) }
        return parents.isNotEmpty()
    }

    private fun isCircularParent(
        schema: ObjectNode,
        root: JsonNode,
    ): Boolean =
        schema.path("discriminator").path("propertyName").isTextual &&
            schema.path("oneOf").any { extends(it, schema, root) }

    private fun unsupportedCause(
        parent: ObjectNode,
        root: JsonNode,
    ): String? {
        val variants = parent.path("oneOf")
        if (parent.has("anyOf")) return "it has its own anyOf"
        variants.firstOrNull { !extends(it, parent, root) }?.let { return "its variant '${it.label()}' does not extend it" }
        return variants
            .firstOrNull { variant -> ancestors(resolve(variant, root), root).any { it !== parent && it.has("discriminator") } }
            ?.let { "its variant '${it.label()}' also extends another discriminated schema" }
    }

    private fun rewrite(
        name: String,
        parent: ObjectNode,
        root: JsonNode,
    ) {
        parent.remove("oneOf")
        val property = parent.path("discriminator").path("propertyName").asText()
        if ((ancestors(parent, root) + parent).any { it.path("properties").has(property) }) return

        val properties = parent.get("properties") as? ObjectNode ?: parent.putObject("properties")
        properties.putObject(property).put("type", "string")
        val required = parent.get("required") as? ArrayNode ?: parent.putArray("required")
        if (required.none { it.asText() == property }) required.add(property)
        logger.warning(
            "Schema '$name' declares discriminator '$property' but no such property. " +
                "Fabrikt adds a required string property '$property'. Declare it in '$name' to override.",
        )
    }

    private fun degrade(
        name: String,
        parent: ObjectNode,
        cause: String,
    ) {
        parent.remove(listOf("oneOf", "discriminator"))
        logger.warning(
            "Schema '$name' lists oneOf variants that extend it through allOf, but $cause. " +
                "Fabrikt drops its oneOf and discriminator and generates '$name' without polymorphism. " +
                "To keep the hierarchy, make every variant extend only '$name' and remove its anyOf.",
        )
    }

    private fun extends(
        variant: JsonNode,
        parent: JsonNode,
        root: JsonNode,
    ): Boolean = variant.has("\$ref") && ancestors(resolve(variant, root), root).any { it === parent }

    /** Every schema reachable from [node] through `allOf`, each once, so a cycle ends. */
    private fun ancestors(
        node: JsonNode,
        root: JsonNode,
        found: MutableList<JsonNode> = mutableListOf(),
    ): List<JsonNode> {
        node.path("allOf").forEach { branch ->
            val ancestor = resolve(branch, root)
            if (found.none { it === ancestor }) {
                found.add(ancestor)
                ancestors(ancestor, root, found)
            }
        }
        return found
    }

    private fun JsonNode.label(): String = path("\$ref").asText().substringAfterLast('/').ifEmpty { "inline schema" }
}
