package com.cjbooms.fabrikt.parser

import com.fasterxml.jackson.databind.JsonNode

/**
 * Rewrites schema compositions that the generator cannot read into equivalent ones it can read.
 *
 * The order matters: [SiblingAllOfNormalizer] must run before [ComposedOneOfNormalizer], which then
 * distributes the sibling properties of a `oneOf` into each variant.
 */
internal object SchemaCompositionNormalizer {
    private val rules: List<(JsonNode) -> Boolean> =
        listOf(
            SiblingAllOfNormalizer::normalize,
            ComposedOneOfNormalizer::normalize,
        )

    /** Applies every rule to [root] in place. Returns true when any rule rewrote the document. */
    fun normalize(root: JsonNode): Boolean = rules.map { it(root) }.any { it }
}
