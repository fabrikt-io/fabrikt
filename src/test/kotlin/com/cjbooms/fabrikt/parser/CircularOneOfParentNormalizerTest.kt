package com.cjbooms.fabrikt.parser

import com.cjbooms.fabrikt.util.YamlObjectMapper
import com.fasterxml.jackson.databind.JsonNode
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class CircularOneOfParentNormalizerTest {
    private fun spec(schemas: String): JsonNode =
        YamlObjectMapper.instance.readTree("openapi: 3.0.3\ncomponents:\n  schemas:\n" + schemas.prependIndent("    "))

    private fun JsonNode.schema(name: String): JsonNode = path("components").path("schemas").path(name)

    @Test
    fun `a parent with a variant that does not extend it loses its polymorphism`() {
        val root =
            spec(
                """
                Parent:
                  discriminator: {propertyName: type}
                  oneOf:
                    - {${'$'}ref: '#/components/schemas/A'}
                    - {${'$'}ref: '#/components/schemas/B'}
                A:
                  allOf: [{${'$'}ref: '#/components/schemas/Parent'}]
                B:
                  type: object
                  properties:
                    b: {type: integer}
                """.trimIndent(),
            )

        CircularOneOfParentNormalizer.normalize(root)

        assertThat(root.schema("Parent").has("oneOf")).isFalse()
        assertThat(root.schema("Parent").has("discriminator")).isFalse()
        assertThat(root.schema("B").has("allOf")).isFalse()
    }

    @Test
    fun `two parents that list one variant both lose their polymorphism in either schema order`() {
        val p1 = "P1:\n  discriminator: {propertyName: t1}\n  oneOf: [{${'$'}ref: '#/components/schemas/Child'}]"
        val p2 = "P2:\n  discriminator: {propertyName: t2}\n  oneOf: [{${'$'}ref: '#/components/schemas/Child'}]"
        val child = "Child:\n  allOf: [{${'$'}ref: '#/components/schemas/P1'}, {${'$'}ref: '#/components/schemas/P2'}]"

        listOf("$p1\n$p2\n$child", "$p2\n$p1\n$child").forEach { schemas ->
            val root = spec(schemas)
            CircularOneOfParentNormalizer.normalize(root)
            listOf("P1", "P2").forEach { name ->
                assertThat(root.schema(name).has("oneOf")).describedAs(name).isFalse()
                assertThat(root.schema(name).has("discriminator")).describedAs(name).isFalse()
            }
        }
    }
}
