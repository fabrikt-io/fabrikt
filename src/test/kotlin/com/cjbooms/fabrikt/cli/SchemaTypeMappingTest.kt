package com.cjbooms.fabrikt.cli

import com.beust.jcommander.ParameterException
import com.squareup.kotlinpoet.ClassName
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class SchemaTypeMappingTest {
    @Test
    fun `parses a schema type mapping with a kotlinx serializer`() {
        val mapping =
            SchemaTypeMapping.parse(
                "MerchantId=com.example.MerchantId;kotlinx=com.example.MerchantIdSerializer",
            )

        assertThat(mapping.schemaName).isEqualTo("MerchantId")
        assertThat(mapping.kotlinType.canonicalName).isEqualTo("com.example.MerchantId")
        assertThat(mapping.kotlinxSerializer?.canonicalName).isEqualTo("com.example.MerchantIdSerializer")
    }

    @Test
    fun `rejects a type and format in place of a schema name`() {
        assertThrows<ParameterException> {
            SchemaTypeMapping.parse("string:uuid=com.example.MerchantId")
        }
    }

    @Test
    fun `rejects a Kotlin type without a package`() {
        assertThrows<ParameterException> {
            SchemaTypeMapping.parse("MerchantId=MerchantId")
        }
    }

    @Test
    fun `accepts repeated and comma separated CLI mappings`() {
        val args =
            CodeGenArgs.parse(
                arrayOf(
                    "--base-package",
                    "com.example",
                    "--schema-type-mapping",
                    "MerchantId=com.example.MerchantId;kotlinx=com.example.MerchantIdSerializer,Money=com.example.Money",
                    "--schema-type-mapping",
                    "Order.v2=com.example.Order",
                ),
            )

        assertThat(args.schemaTypeMappings).containsExactly(
            SchemaTypeMapping(
                schemaName = "MerchantId",
                kotlinType = ClassName("com.example", "MerchantId"),
                kotlinxSerializer = ClassName("com.example", "MerchantIdSerializer"),
            ),
            SchemaTypeMapping(
                schemaName = "Money",
                kotlinType = ClassName("com.example", "Money"),
            ),
            SchemaTypeMapping(
                schemaName = "Order.v2",
                kotlinType = ClassName("com.example", "Order"),
            ),
        )
    }
}
