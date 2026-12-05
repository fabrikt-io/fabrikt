package com.cjbooms.fabrikt.generators.model

import com.cjbooms.fabrikt.cli.SerializationLibrary
import com.cjbooms.fabrikt.generators.MutableSettings
import com.cjbooms.fabrikt.model.KotlinTypeInfo
import com.cjbooms.fabrikt.model.OpenApiDiscriminator
import com.cjbooms.fabrikt.model.OpenApiSchema
import com.cjbooms.fabrikt.util.NormalisedString.pascalCase
import com.cjbooms.fabrikt.util.SchemaParserExtensions.mappingKeys
import com.cjbooms.fabrikt.util.toLowerCase
import com.squareup.kotlinpoet.AnnotationSpec
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.TypeName

object JacksonMetadata {
    private const val JACKSON_2_DATABIND_PACKAGE = "com.fasterxml.jackson.databind"
    private const val JACKSON_2_KOTLIN_PACKAGE = "com.fasterxml.jackson.module.kotlin"
    private const val JACKSON_2_TYPE_REFERENCE_PACKAGE = "com.fasterxml.jackson.core.type"
    private const val JACKSON_3_DATABIND_PACKAGE = "tools.jackson.databind"
    private const val JACKSON_3_KOTLIN_PACKAGE = "tools.jackson.module.kotlin"
    private const val JACKSON_3_TYPE_REFERENCE_PACKAGE = "tools.jackson.core.type"

    private val isJackson3: Boolean
        get() = MutableSettings.serializationLibrary == SerializationLibrary.JACKSON_3

    val OBJECT_MAPPER_CLASS: ClassName
        get() =
            if (isJackson3) {
                ClassName("$JACKSON_3_DATABIND_PACKAGE.json", "JsonMapper")
            } else {
                ClassName(JACKSON_2_DATABIND_PACKAGE, "ObjectMapper")
            }

    val JSON_NODE_CLASS: ClassName
        get() =
            ClassName(
                if (isJackson3) JACKSON_3_DATABIND_PACKAGE else JACKSON_2_DATABIND_PACKAGE,
                "JsonNode",
            )

    val TYPE_REFERENCE_IMPORT: Pair<String, String>
        get() =
            Pair(
                if (isJackson3) JACKSON_3_KOTLIN_PACKAGE else JACKSON_2_KOTLIN_PACKAGE,
                "jacksonTypeRef",
            )

    val TYPE_REFERENCE_CLASS: ClassName
        get() =
            ClassName(
                if (isJackson3) JACKSON_3_TYPE_REFERENCE_PACKAGE else JACKSON_2_TYPE_REFERENCE_PACKAGE,
                "TypeReference",
            )

    private val JSON_PROPERTY_CLASS = ClassName("com.fasterxml.jackson.annotation", "JsonProperty")
    private val JSON_VALUE_CLASS = ClassName("com.fasterxml.jackson.annotation", "JsonValue")
    private val JSON_TYPE_INFO_CLASS = ClassName("com.fasterxml.jackson.annotation", "JsonTypeInfo")
    private val JSON_SUB_TYPES_CLASS = ClassName("com.fasterxml.jackson.annotation", "JsonSubTypes")
    private val JSON_ANY_SETTER = ClassName("com.fasterxml.jackson.annotation", "JsonAnySetter")
    private val JSON_ANY_GETTER = ClassName("com.fasterxml.jackson.annotation", "JsonAnyGetter")
    private val JSON_IGNORE = ClassName("com.fasterxml.jackson.annotation", "JsonIgnore")
    private val JSON_IGNORE_PROPERTIES = ClassName("com.fasterxml.jackson.annotation", "JsonIgnoreProperties")
    private val JSON_INCLUDE_CLASS = ClassName("com.fasterxml.jackson.annotation", "JsonInclude")
    private val JSON_ENUM_DEFAULT_VALUE_CLASS = ClassName("com.fasterxml.jackson.annotation", "JsonEnumDefaultValue")

    val JSON_VALUE = AnnotationSpec.builder(JSON_VALUE_CLASS).build()
    val JSON_INCLUDE_NON_NULL =
        AnnotationSpec
            .builder(JSON_INCLUDE_CLASS)
            .useSiteTarget(AnnotationSpec.UseSiteTarget.PARAM)
            .addMember("%T.Include.NON_NULL", JSON_INCLUDE_CLASS)
            .build()

    val JSON_INCLUDE_ALWAYS =
        AnnotationSpec
            .builder(JSON_INCLUDE_CLASS)
            .useSiteTarget(AnnotationSpec.UseSiteTarget.PARAM)
            .addMember("%T.Include.ALWAYS", JSON_INCLUDE_CLASS)
            .build()

    val JSON_ENUM_DEFAULT_VALUE = AnnotationSpec.builder(JSON_ENUM_DEFAULT_VALUE_CLASS).build()

    fun jacksonPropertyAnnotation(name: String) =
        AnnotationSpec
            .builder(JSON_PROPERTY_CLASS)
            .useSiteTarget(AnnotationSpec.UseSiteTarget.GET)
            .addMember("%S", name)
            .build()

    fun jacksonParameterAnnotation(
        name: String,
        required: Boolean = false,
    ) = AnnotationSpec
        .builder(JSON_PROPERTY_CLASS)
        .useSiteTarget(AnnotationSpec.UseSiteTarget.PARAM)
        .addMember("%S", name)
        .apply { if (required) addMember("required = %L", true) }
        .build()

    val anySetter = AnnotationSpec.builder(JSON_ANY_SETTER).build()

    // Jackson binds a JSON key to a creator parameter of the same name. The map parameter gets a name that
    // payloads do not use, and the class ignores that name, so every unknown key reaches the any-setter.
    private const val ADDITIONAL_PROPERTIES_PARAMETER_NAME = "__properties__"
    val additionalPropertiesParameterName =
        AnnotationSpec
            .builder(JSON_PROPERTY_CLASS)
            .useSiteTarget(AnnotationSpec.UseSiteTarget.PARAM)
            .addMember("%S", ADDITIONAL_PROPERTIES_PARAMETER_NAME)
            .build()
    val ignoreAdditionalPropertiesParameter =
        AnnotationSpec
            .builder(JSON_IGNORE_PROPERTIES)
            .addMember("%S", ADDITIONAL_PROPERTIES_PARAMETER_NAME)
            .build()
    val disabledAnySetter = AnnotationSpec.builder(JSON_ANY_SETTER).addMember("enabled = false").build()
    val anyGetter = AnnotationSpec.builder(JSON_ANY_GETTER).build()
    val ignore =
        AnnotationSpec
            .builder(JSON_IGNORE)
            .useSiteTarget(AnnotationSpec.UseSiteTarget.GET)
            .build()

    fun basePolymorphicType(discriminatorFieldName: String) =
        AnnotationSpec
            .builder(JSON_TYPE_INFO_CLASS)
            .addMember(
                "use = %T.Id.NAME",
                JSON_TYPE_INFO_CLASS,
            ).addMember(
                "include = %T.As.EXISTING_PROPERTY",
                JSON_TYPE_INFO_CLASS,
            ).addMember("property = %S", discriminatorFieldName)
            .addMember("visible = true")
            .build()

    fun discriminatorMappings(
        discriminator: OpenApiDiscriminator,
        schema: OpenApiSchema,
        type: TypeName,
        fallbackName: String? = null,
    ): Map<String, TypeName> =
        discriminator
            .mappingKeys(schema)
            .filter { it.value == schema.name || it.key == schema.name }
            .keys
            .ifEmpty { fallbackName?.let(::setOf).orEmpty() }
            .associateWith { type }

    fun polymorphicSubTypes(
        typePairs: Map<String, TypeName>,
        enumDiscriminator: KotlinTypeInfo.Enum?,
    ): AnnotationSpec {
        val codeBuilder = CodeBlock.builder()
        typePairs.forEach { (name, type) ->
            if (codeBuilder.isNotEmpty()) codeBuilder.add(",")
            val maybeSchemaEnumValue =
                enumDiscriminator?.entries?.firstOrNull {
                    // lowercase to cover UPPER_SNAKE_CASE
                    it.pascalCase() == name || it.toLowerCase().pascalCase() == name
                }
            codeBuilder.add(
                "%T.Type(value = %T::class, name = %S)",
                JSON_SUB_TYPES_CLASS,
                type,
                maybeSchemaEnumValue ?: name,
            )
        }

        return AnnotationSpec
            .builder(JSON_SUB_TYPES_CLASS)
            .addMember(codeBuilder.build())
            .build()
    }

    fun deductionPolymorphicType(): AnnotationSpec =
        AnnotationSpec
            .builder(JSON_TYPE_INFO_CLASS)
            .addMember("use = %T.Id.DEDUCTION", JSON_TYPE_INFO_CLASS)
            .build()

    fun deductionPolymorphicSubTypes(types: List<TypeName>): AnnotationSpec {
        val codeBuilder = CodeBlock.builder()
        types.forEach { type ->
            if (codeBuilder.isNotEmpty()) codeBuilder.add(",")
            codeBuilder.add("%T.Type(value = %T::class)", JSON_SUB_TYPES_CLASS, type)
        }
        return AnnotationSpec
            .builder(JSON_SUB_TYPES_CLASS)
            .addMember(codeBuilder.build())
            .build()
    }
}
