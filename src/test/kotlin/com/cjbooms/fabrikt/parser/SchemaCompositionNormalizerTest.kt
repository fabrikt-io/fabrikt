package com.cjbooms.fabrikt.parser

import com.cjbooms.fabrikt.util.YamlObjectMapper
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class SchemaCompositionNormalizerTest {
    @Test
    fun `sibling properties beside oneOf are distributed into each variant`() {
        val root =
            YamlObjectMapper.instance.readTree(
                """
                openapi: 3.0.3
                components:
                  schemas:
                    A: {type: object, properties: {a: {type: string}}}
                    B: {type: object, properties: {b: {type: string}}}
                    Shape:
                      properties: {id: {type: string}}
                      oneOf: [{${'$'}ref: '#/components/schemas/A'}, {${'$'}ref: '#/components/schemas/B'}]
                """.trimIndent(),
            )

        assertThat(SchemaCompositionNormalizer.normalize(root)).isTrue()
        val shape = root.path("components").path("schemas").path("Shape")
        assertThat(shape.has("allOf")).isFalse()
        assertThat(shape.path("oneOf").map { it.path("\$ref").asText() })
            .containsExactly("#/components/schemas/ShapeA", "#/components/schemas/ShapeB")
    }

    @Test
    fun `a document without composition problems is left unchanged`() {
        val root = YamlObjectMapper.instance.readTree("openapi: 3.0.3\ncomponents:\n  schemas:\n    A: {type: object}")

        assertThat(SchemaCompositionNormalizer.normalize(root)).isFalse()
    }
}
