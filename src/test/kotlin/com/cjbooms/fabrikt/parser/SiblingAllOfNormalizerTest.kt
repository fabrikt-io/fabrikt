package com.cjbooms.fabrikt.parser

import com.cjbooms.fabrikt.util.YamlObjectMapper
import com.fasterxml.jackson.databind.JsonNode
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class SiblingAllOfNormalizerTest {
    private fun spec(schemas: String): JsonNode =
        YamlObjectMapper.instance.readTree("openapi: 3.0.3\ncomponents:\n  schemas:\n" + schemas.prependIndent("    "))

    private fun JsonNode.schema(name: String): JsonNode = path("components").path("schemas").path(name)

    @Test
    fun `sibling properties and required become an extra allOf member`() {
        val root =
            spec(
                """
                Parent: {type: object, properties: {a: {type: string}}}
                Child:
                  type: object
                  description: kept
                  allOf: [{${'$'}ref: '#/components/schemas/Parent'}]
                  required: [b]
                  properties: {b: {type: string}}
                """.trimIndent(),
            )

        assertThat(SiblingAllOfNormalizer.normalize(root)).isTrue()
        val child = root.schema("Child")
        assertThat(child.has("properties")).isFalse()
        assertThat(child.has("required")).isFalse()
        assertThat(child.path("description").asText()).isEqualTo("kept")
        assertThat(child.path("allOf")).hasSize(2)
        assertThat(
            child
                .path("allOf")
                .get(1)
                .path("required")
                .get(0)
                .asText(),
        ).isEqualTo("b")
        assertThat(
            child
                .path("allOf")
                .get(1)
                .path("properties")
                .has("b"),
        ).isTrue()
    }

    @Test
    fun `sibling redefining an inherited property is left for validation to reject`() {
        val root =
            spec(
                """
                Parent: {type: object, properties: {a: {type: string}}}
                Child:
                  allOf: [{${'$'}ref: '#/components/schemas/Parent'}]
                  properties: {a: {type: integer}}
                """.trimIndent(),
            )

        assertThat(SiblingAllOfNormalizer.normalize(root)).isFalse()
        assertThat(root.schema("Child").has("properties")).isTrue()
    }

    @Test
    fun `sibling properties beside anyOf are not rewritten`() {
        val root = spec("Mixed: {allOf: [{type: object}], anyOf: [{type: object}], properties: {a: {type: string}}}")

        assertThat(SiblingAllOfNormalizer.normalize(root)).isFalse()
    }
}
