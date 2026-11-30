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
    fun `sibling properties beside anyOf are not rewritten`() {
        val root = spec("Mixed: {allOf: [{type: object}], anyOf: [{type: object}], properties: {a: {type: string}}}")

        assertThat(SiblingAllOfNormalizer.normalize(root)).isFalse()
    }

    @Test
    fun `sibling properties beside oneOf and anyOf wrap the union in an outer allOf`() {
        val root =
            spec(
                """
                A: {type: object, properties: {a: {type: string}}}
                B: {type: object, properties: {b: {type: string}}}
                One:
                  discriminator: {propertyName: a}
                  required: [id]
                  properties: {id: {type: string}}
                  oneOf: [{${'$'}ref: '#/components/schemas/A'}, {${'$'}ref: '#/components/schemas/B'}]
                Any:
                  properties: {id: {type: string}}
                  anyOf: [{${'$'}ref: '#/components/schemas/A'}, {${'$'}ref: '#/components/schemas/B'}]
                """.trimIndent(),
            )

        assertThat(SiblingAllOfNormalizer.normalize(root)).isTrue()
        val one = root.schema("One")
        assertThat(one.has("oneOf")).isFalse()
        assertThat(one.path("discriminator").path("propertyName").asText()).isEqualTo("a")
        assertThat(
            one
                .path("allOf")
                .get(0)
                .path("required")
                .get(0)
                .asText(),
        ).isEqualTo("id")
        assertThat(
            one
                .path("allOf")
                .get(0)
                .path("properties")
                .has("id"),
        ).isTrue()
        assertThat(one.path("allOf").get(1).path("oneOf")).hasSize(2)
        assertThat(
            root
                .schema("Any")
                .path("allOf")
                .get(1)
                .path("anyOf"),
        ).hasSize(2)
    }

    @Test
    fun `sibling properties beside a union of non-object variants stay rejected`() {
        val root = spec("Mixed: {properties: {a: {type: string}}, oneOf: [{type: string}, {type: integer}]}")

        assertThat(SiblingAllOfNormalizer.normalize(root)).isFalse()
        assertThat(root.schema("Mixed").has("oneOf")).isTrue()
    }

    @Test
    fun `allOf combined with a union is left to the composed oneOf normalizer`() {
        val root =
            spec(
                """
                A: {type: object, properties: {a: {type: string}}}
                Mixed:
                  allOf: [{${'$'}ref: '#/components/schemas/A'}]
                  oneOf: [{${'$'}ref: '#/components/schemas/A'}]
                  properties: {id: {type: string}}
                """.trimIndent(),
            )

        assertThat(SiblingAllOfNormalizer.normalize(root)).isFalse()
    }

    @Test
    fun `schema whose sub-path is referenced is not rewritten`() {
        val root =
            spec(
                """
                Base: {type: object, properties: {a: {type: string}}}
                Child:
                  allOf: [{${'$'}ref: '#/components/schemas/Base'}]
                  properties: {x: {type: string}}
                User:
                  properties: {x: {${'$'}ref: '#/components/schemas/Child/properties/x'}}
                """.trimIndent(),
            )

        assertThat(SiblingAllOfNormalizer.normalize(root)).isFalse()
        assertThat(root.schema("Child").has("properties")).isTrue()
    }
}
