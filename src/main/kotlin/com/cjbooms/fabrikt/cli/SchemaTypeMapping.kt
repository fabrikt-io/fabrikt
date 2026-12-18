package com.cjbooms.fabrikt.cli

import com.beust.jcommander.IStringConverter
import com.beust.jcommander.ParameterException
import com.squareup.kotlinpoet.ClassName

data class SchemaTypeMapping(
    val schemaName: String,
    val kotlinType: ClassName,
    val kotlinxSerializer: ClassName? = null,
) {
    companion object {
        // The schema name follows the OpenAPI pattern for keys in `components`.
        private val schemaTypeMappingPattern =
            Regex("""^(?<schemaName>[a-zA-Z0-9.\-_]+)=(?<kotlinType>[^;\s]+)(?:;kotlinx=(?<kotlinxSerializer>\S+))?$""")

        fun parse(value: String): SchemaTypeMapping {
            val match =
                schemaTypeMappingPattern.matchEntire(value)
                    ?: throw ParameterException("Schema type mapping must have the form SchemaName=KotlinFqcn[;kotlinx=SerializerFqcn].")

            return SchemaTypeMapping(
                schemaName = match.groups["schemaName"]!!.value,
                kotlinType = fullyQualifiedClassName(match.groups["kotlinType"]!!.value, "Kotlin type"),
                kotlinxSerializer = match.groups["kotlinxSerializer"]?.value?.let { fullyQualifiedClassName(it, "kotlinx serializer") },
            )
        }
    }
}

class SchemaTypeMappingConverter : IStringConverter<SchemaTypeMapping> {
    override fun convert(value: String): SchemaTypeMapping = SchemaTypeMapping.parse(value)
}
