package com.cjbooms.fabrikt.model

import com.cjbooms.fabrikt.cli.CodeGenTypeOverride
import com.cjbooms.fabrikt.cli.CodeGenerationType
import com.cjbooms.fabrikt.cli.InstantLibrary
import com.cjbooms.fabrikt.cli.ModelCodeGenOptionType
import com.cjbooms.fabrikt.cli.SerializationLibrary.KOTLINX_SERIALIZATION
import com.cjbooms.fabrikt.generators.MutableSettings
import com.cjbooms.fabrikt.model.OasType.Companion.toOasType
import com.cjbooms.fabrikt.util.ModelNameRegistry
import com.cjbooms.fabrikt.util.SchemaParserExtensions.getEnumValues
import com.cjbooms.fabrikt.util.SchemaParserExtensions.hasInlinedItemsSchemaOfTypeObject
import com.cjbooms.fabrikt.util.SchemaParserExtensions.hasInlinedItemsSchemaWithOneOf
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isEnumDefinition
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isExtensibleEnumDefinition
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isInlinedDiscriminatedOneOfSuperInterface
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isInlinedEnumDefinition
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isInlinedObjectDefinition
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isInlinedOneOfSuperInterface
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isInlinedTypedAdditionalProperties
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isNamedComponent
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isNamedEnumUnion
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isOneOfSuperInterface
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isOneOfSuperInterfaceWithDiscriminator
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isSchemaAbsent
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isSimpleType
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isSubTypeDeductionEnabled
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isUnsupportedComplexInlinedDefinition
import com.cjbooms.fabrikt.util.SchemaParserExtensions.singleAggregatedAliasSchema
import com.cjbooms.fabrikt.util.SchemaParserExtensions.singleAggregatedEnumAliasSchema
import com.cjbooms.fabrikt.util.SchemaParserExtensions.singleHierarchyAliasSchema
import com.squareup.kotlinpoet.ClassName
import java.math.BigDecimal
import java.net.URI
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.UUID
import java.util.logging.Level
import java.util.logging.Logger
import kotlin.reflect.KClass

sealed class KotlinTypeInfo(
    val modelKClass: KClass<*>,
    val generatedModelClassName: String? = null,
) {
    object Text : KotlinTypeInfo(String::class)

    object Date : KotlinTypeInfo(LocalDate::class)

    object KotlinxLocalDate : KotlinTypeInfo(kotlinx.datetime.LocalDate::class)

    object DateTime : KotlinTypeInfo(OffsetDateTime::class)

    object Instant : KotlinTypeInfo(java.time.Instant::class)

    object KotlinxInstant : KotlinTypeInfo(kotlinx.datetime.Instant::class)

    object KotlinInstant : KotlinTypeInfo(kotlin.time.Instant::class)

    object LocalDateTime : KotlinTypeInfo(java.time.LocalDateTime::class)

    object OffsetTime : KotlinTypeInfo(java.time.OffsetTime::class)

    object LocalTime : KotlinTypeInfo(java.time.LocalTime::class)

    object Double : KotlinTypeInfo(kotlin.Double::class)

    object Float : KotlinTypeInfo(kotlin.Float::class)

    object Numeric : KotlinTypeInfo(BigDecimal::class)

    object Integer : KotlinTypeInfo(Int::class)

    object BigInt : KotlinTypeInfo(Long::class)

    object Uuid : KotlinTypeInfo(UUID::class)

    object KotlinUuid : KotlinTypeInfo(kotlin.uuid.Uuid::class)

    object Uri : KotlinTypeInfo(URI::class)

    object ByteArray : KotlinTypeInfo(kotlin.ByteArray::class)

    object InputStream : KotlinTypeInfo(java.io.InputStream::class)

    object Boolean : KotlinTypeInfo(kotlin.Boolean::class)

    object UntypedObject : KotlinTypeInfo(Any::class)

    object AnyType : KotlinTypeInfo(Any::class)

    object JsonElement : KotlinTypeInfo(kotlinx.serialization.json.JsonElement::class)

    object JsonObject : KotlinTypeInfo(kotlinx.serialization.json.JsonObject::class)

    data class Custom(
        val className: ClassName,
        val kotlinxSerializer: ClassName?,
        val isObject: kotlin.Boolean,
        val enforcesSchemaConstraints: kotlin.Boolean = false,
    ) : KotlinTypeInfo(Any::class)

    data class Object(
        val simpleClassName: String,
    ) : KotlinTypeInfo(GeneratedType::class, simpleClassName)

    data class Array(
        val parameterizedType: KotlinTypeInfo,
        val isParameterizedTypeNullable: kotlin.Boolean = false,
        val hasUniqueItems: kotlin.Boolean = false,
    ) : KotlinTypeInfo(if (hasUniqueItems) Set::class else List::class)

    data class Map(
        val parameterizedType: KotlinTypeInfo,
    ) : KotlinTypeInfo(Map::class)

    object UnknownAdditionalProperties : KotlinTypeInfo(Any::class)

    object UntypedObjectAdditionalProperties : KotlinTypeInfo(Any::class)

    data class GeneratedTypedAdditionalProperties(
        val simpleClassName: String,
    ) : KotlinTypeInfo(GeneratedType::class, simpleClassName)

    data class SimpleTypedAdditionalProperties(
        val parameterizedType: KotlinTypeInfo,
    ) : KotlinTypeInfo(Map::class)

    data class MapTypeAdditionalProperties(
        val parameterizedType: KotlinTypeInfo,
    ) : KotlinTypeInfo(Map::class)

    data class Enum(
        val entries: List<String>,
        val enumClassName: String,
        val isFaultTolerant: kotlin.Boolean = false,
    ) : KotlinTypeInfo(GeneratedType::class, enumClassName)

    val isComplexType: kotlin.Boolean
        get() =
            when (this) {
                is Array, is Object, is Map, is GeneratedTypedAdditionalProperties -> true
                is Custom -> isObject
                else -> false
            }

    /** Bean Validation rejects a constraint on a type that has no validator for it, even when the value is valid. */
    val supportsConstraintAnnotations: kotlin.Boolean
        get() = !(this is Custom && enforcesSchemaConstraints)

    val isContainer: kotlin.Boolean
        get() = this is Array || this is Map

    val isPrimitiveType: kotlin.Boolean
        get() =
            when (this) {
                is Integer, is BigInt, is Double, is Float, is Boolean -> true
                else -> false
            }

    internal fun forReference(contracts: kotlin.collections.Map<String, String>): KotlinTypeInfo =
        when (this) {
            is Object -> contracts[simpleClassName]?.let(::Object) ?: this
            is GeneratedTypedAdditionalProperties -> contracts[simpleClassName]?.let(::GeneratedTypedAdditionalProperties) ?: this
            is Array -> copy(parameterizedType = parameterizedType.forReference(contracts))
            is Map -> copy(parameterizedType = parameterizedType.forReference(contracts))
            is SimpleTypedAdditionalProperties -> copy(parameterizedType = parameterizedType.forReference(contracts))
            is MapTypeAdditionalProperties -> copy(parameterizedType = parameterizedType.forReference(contracts))
            else -> this
        }

    companion object {
        private val logger = Logger.getGlobal()

        fun fromRequest(schema: OpenApiSchema): KotlinTypeInfo =
            from(schema, direction = requestDirection()).forReference(ModelNameRegistry.intermediateReferences)

        fun fromResponse(schema: OpenApiSchema): KotlinTypeInfo =
            from(schema, direction = responseDirection()).forReference(ModelNameRegistry.intermediateReferences)

        fun fromRequestParameterSchema(
            schema: OpenApiSchema,
            oasKey: String,
        ): KotlinTypeInfo = fromParameterSchema(schema, oasKey, requestDirection()).forReference(ModelNameRegistry.intermediateReferences)

        fun requestDirection(): ModelDirection? =
            ModelDirection.REQUEST.takeIf {
                ModelCodeGenOptionType.REQUEST_RESPONSE_MODELS in MutableSettings.modelOptions
            }

        private fun responseDirection(): ModelDirection? =
            ModelDirection.RESPONSE.takeIf {
                ModelCodeGenOptionType.REQUEST_RESPONSE_MODELS in MutableSettings.modelOptions
            }

        fun from(
            schema: OpenApiSchema,
            oasKey: String = "",
            enclosingSchema: OpenApiSchema? = null,
            direction: ModelDirection? = null,
            seenArraySchemas: Set<String> = emptySet(),
        ): KotlinTypeInfo {
            schemaTypeMapping(schema)?.let { return it }
            MutableSettings.customTypeMappings
                .find {
                    it.openApiType.equals(schema.type, ignoreCase = true) &&
                        it.format.ifEmpty { null }.equals(schema.format, ignoreCase = true)
                }?.let { return Custom(it.kotlinType, it.kotlinxSerializer, it.openApiType.equals("object", ignoreCase = true)) }
            if (schema.hasMultipleNonNullTypes) {
                val fallbackType =
                    if (MutableSettings.serializationLibrary == KOTLINX_SERIALIZATION) {
                        JsonElement
                    } else {
                        getOverridableAnyType()
                    }
                logger.warning(
                    "Schema at ${schema.jsonPathFromRoot} declares multiple non-null types; " +
                        "generating ${fallbackType.modelKClass.simpleName}. " +
                        "Use a single type or a supported oneOf schema to generate a specific Kotlin type.",
                )
                return fallbackType
            }
            schema.singleAggregatedEnumAliasSchema()?.let {
                return from(it, oasKey, enclosingSchema, direction = direction, seenArraySchemas = seenArraySchemas)
            }
            schema.singleHierarchyAliasSchema()?.let {
                return from(it, oasKey, direction = direction, seenArraySchemas = seenArraySchemas)
            }
            if (schema.isUnsupportedComplexInlinedDefinition() && !ModelNameRegistry.hasPreRegisteredReference(schema)) {
                /*
                 * Defaults to Any for complex schemas under paths unless SourceApi discovered and named the schema.
                 */
                return if (schema.isEnumDefinition()) Text else getOverridableAnyType()
            }
            if (schema.isNamedEnumUnion()) {
                return Enum(
                    schema.oneOfSchemas.flatMap { it.getEnumValues() }.distinct(),
                    ModelNameRegistry.getOrRegister(schema, enclosingSchema, direction = direction),
                    isFaultTolerant = schema.oneOfSchemas.any { it.isExtensibleEnumDefinition() },
                )
            }
            return when (schema.toOasType(oasKey)) {
                OasType.Date -> {
                    if (MutableSettings.typeOverrides.contains(CodeGenTypeOverride.DATE_AS_STRING)) {
                        Text
                    } else if (MutableSettings.typeOverrides.contains(CodeGenTypeOverride.DATE_AS_LOCALDATE)) {
                        Date
                    } else if (MutableSettings.typeOverrides.contains(CodeGenTypeOverride.DATE_AS_KOTLINXLOCALDATE)) {
                        KotlinxLocalDate
                    } else if (MutableSettings.serializationLibrary == KOTLINX_SERIALIZATION) {
                        KotlinxLocalDate
                    } else {
                        Date
                    }
                }

                OasType.DateTime -> {
                    if (MutableSettings.typeOverrides.contains(CodeGenTypeOverride.DATETIME_AS_STRING)) {
                        Text
                    } else if (MutableSettings.typeOverrides.contains(CodeGenTypeOverride.DATETIME_AS_INSTANT)) {
                        Instant
                    } else if (MutableSettings.typeOverrides.contains(CodeGenTypeOverride.DATETIME_AS_LOCALDATETIME)) {
                        LocalDateTime
                    } else if (MutableSettings.typeOverrides.contains(CodeGenTypeOverride.DATETIME_AS_OFFSETDATETIME)) {
                        DateTime
                    } else if (MutableSettings.serializationLibrary == KOTLINX_SERIALIZATION) {
                        if (MutableSettings.instantLibrary == InstantLibrary.KOTLINX_INSTANT) {
                            KotlinxInstant
                        } else {
                            KotlinInstant
                        }
                    } else {
                        DateTime
                    }
                }

                OasType.Time ->
                    when {
                        CodeGenTypeOverride.TIME_AS_STRING in MutableSettings.typeOverrides -> Text
                        CodeGenTypeOverride.TIME_AS_OFFSETTIME in MutableSettings.typeOverrides -> OffsetTime
                        CodeGenTypeOverride.TIME_AS_LOCALTIME in MutableSettings.typeOverrides -> LocalTime
                        else -> Text
                    }

                OasType.Text -> Text
                OasType.Enum ->
                    Enum(schema.getEnumValues(), ModelNameRegistry.getOrRegister(schema, enclosingSchema, direction = direction))

                OasType.Uuid ->
                    when {
                        CodeGenTypeOverride.UUID_AS_STRING in MutableSettings.typeOverrides -> Text
                        CodeGenTypeOverride.UUID_AS_UUID in MutableSettings.typeOverrides -> Uuid
                        CodeGenTypeOverride.UUID_AS_KOTLIN_UUID in MutableSettings.typeOverrides -> KotlinUuid
                        else -> Uuid
                    }

                OasType.Uri -> {
                    if (MutableSettings.typeOverrides.contains(CodeGenTypeOverride.URI_AS_STRING)) {
                        Text
                    } else if (MutableSettings.typeOverrides.contains(CodeGenTypeOverride.URI_AS_URI)) {
                        Uri
                    } else {
                        Uri
                    }
                }

                OasType.Base64String -> {
                    if (MutableSettings.typeOverrides.contains(CodeGenTypeOverride.BYTE_AS_STRING)) {
                        Text
                    } else {
                        ByteArray
                    }
                }

                OasType.Binary -> {
                    if (MutableSettings.typeOverrides.contains(CodeGenTypeOverride.BINARY_AS_STRING)) {
                        Text
                    } else if (MutableSettings.typeOverrides.contains(CodeGenTypeOverride.BINARY_AS_BYTEARRAY)) {
                        ByteArray
                    } else {
                        getOverridableByteArray()
                    }
                }

                OasType.Double -> Double
                OasType.Float -> Float
                OasType.Number -> Numeric
                OasType.Int32 -> Integer
                OasType.Int64 -> BigInt
                OasType.Integer -> Integer
                OasType.Boolean -> Boolean
                OasType.Set -> {
                    val parameterizedType =
                        getParameterizedTypeForArray(schema, enclosingSchema, oasKey, direction, seenArraySchemas)
                    Array(parameterizedType, schema.itemsSchema.isNullable, true)
                }

                OasType.Array -> {
                    val parameterizedType =
                        getParameterizedTypeForArray(schema, enclosingSchema, oasKey, direction, seenArraySchemas)
                    Array(parameterizedType, schema.itemsSchema.isNullable, schema.itemsSchema.isUniqueItems)
                }

                OasType.Object -> {
                    val aliasedSchema = schema.singleAggregatedAliasSchema()
                    if (aliasedSchema != null) {
                        from(aliasedSchema, oasKey, enclosingSchema, direction = direction, seenArraySchemas = seenArraySchemas)
                    } else {
                        Object(ModelNameRegistry.getOrRegister(schema, enclosingSchema, direction = direction))
                    }
                }

                OasType.Map ->
                    Map(
                        from(
                            schema.additionalPropertiesSchema,
                            OasType.ADDITIONAL_PROPERTIES_VALUE,
                            enclosingSchema,
                            direction = direction,
                            seenArraySchemas = seenArraySchemas,
                        ),
                    )

                OasType.TypedObjectAdditionalProperties ->
                    GeneratedTypedAdditionalProperties(
                        ModelNameRegistry.getOrRegister(
                            schema,
                            valueSuffix = schema.isInlinedTypedAdditionalProperties(),
                            direction = direction,
                        ),
                    )

                OasType.SimpleTypedAdditionalProperties ->
                    SimpleTypedAdditionalProperties(
                        from(schema, OasType.ADDITIONAL_PROPERTIES_VALUE, direction = direction, seenArraySchemas = seenArraySchemas),
                    )

                OasType.UntypedObjectAdditionalProperties -> UntypedObjectAdditionalProperties
                OasType.UntypedObject -> if (isAnyAsJsonElementActive()) JsonObject else UntypedObject
                OasType.UnknownAdditionalProperties -> UnknownAdditionalProperties
                OasType.TypedMapAdditionalProperties ->
                    MapTypeAdditionalProperties(
                        from(
                            schema.additionalPropertiesSchema,
                            "",
                            enclosingSchema,
                            direction = direction,
                            seenArraySchemas = seenArraySchemas,
                        ),
                    )

                OasType.Any ->
                    schema
                        .singleAggregatedAliasSchema()
                        ?.takeIf { schema.oneOfSchemas.isEmpty() }
                        ?.let { from(it, oasKey, enclosingSchema, direction = direction, seenArraySchemas = seenArraySchemas) }
                        ?: getOverridableAnyType()
                OasType.OneOfAny ->
                    if (schema.isOneOfSuperInterfaceWithDiscriminator() ||
                        (
                            schema.isOneOfSuperInterface() &&
                                schema.isSubTypeDeductionEnabled() &&
                                MutableSettings.serializationLibrary != KOTLINX_SERIALIZATION
                        )
                    ) {
                        Object(ModelNameRegistry.getOrRegister(schema, enclosingSchema, direction = direction))
                    } else {
                        getOverridableAnyType()
                    }
            }
        }

        private fun schemaTypeMapping(schema: OpenApiSchema): Custom? {
            if (MutableSettings.schemaTypeMappings.isEmpty() || !schema.isNamedComponent()) return null
            val mapping = MutableSettings.schemaTypeMappings.find { it.schemaName == schema.name } ?: return null
            if (!schema.isSimpleType() || schema.isNamedEnumUnion()) {
                logger.warning(
                    "Ignoring --schema-type-mapping for schema ${schema.name}: Fabrikt generates a class for this schema. " +
                        "Map an object schema with --custom-type-mapping object:<format>=<KotlinFqcn>.",
                )
                return null
            }
            return Custom(
                mapping.kotlinType,
                mapping.kotlinxSerializer,
                isObject = schema.type == OasType.Object.type,
                enforcesSchemaConstraints = true,
            )
        }

        // Matches a $ref directly into a component's property (e.g. Product/properties/state).
        // Depth-1 only: a nested property $ref (.../meta/properties/state) falls through unresolved.
        private val COMPONENT_PROPERTY_PATH = Regex("^/components/schemas/([^/]+)/properties/([^/]+)$")

        // Resolves a parameter's schema, honoring a $ref into a component's property so the client
        // agrees with the model generator's name for that property instead of minting a fresh one.
        fun fromParameterSchema(
            schema: OpenApiSchema,
            oasKey: String,
            direction: ModelDirection? = null,
        ): KotlinTypeInfo {
            val component =
                COMPONENT_PROPERTY_PATH.find(schema.jsonPathFromRoot)?.groupValues?.get(1)
                    ?: return from(schema, oasKey, direction = direction)
            if (schema.isInlinedEnumDefinition()) {
                return Enum(schema.getEnumValues(), ModelNameRegistry.getOrRegisterPropertyRef(schema, component, direction = direction))
            }
            if (schema.isInlinedObjectDefinition()) {
                return Object(ModelNameRegistry.getOrRegisterPropertyRef(schema, component, direction = direction))
            }
            val items = schema.itemsSchema
            if (schema.type == OasType.Array.type && !items.isSchemaAbsent()) {
                val itemType =
                    when {
                        items.isInlinedEnumDefinition() ->
                            Enum(items.getEnumValues(), ModelNameRegistry.getOrRegisterPropertyRef(items, component, direction = direction))
                        items.isInlinedObjectDefinition() ->
                            Object(ModelNameRegistry.getOrRegisterPropertyRef(items, component, direction = direction))
                        else -> return from(schema, oasKey, direction = direction)
                    }
                return Array(itemType, items.isNullable, schema.isUniqueItems)
            }
            return from(schema, oasKey, direction = direction)
        }

        private fun getParameterizedTypeForArray(
            arraySchema: OpenApiSchema,
            enclosingSchema: OpenApiSchema?,
            oasKey: String,
            direction: ModelDirection? = null,
            seenArraySchemas: Set<String> = emptySet(),
        ): KotlinTypeInfo {
            val arraySchemaName = arraySchema.name
            val nextSeenArraySchemas = arraySchemaName?.let { seenArraySchemas + it } ?: seenArraySchemas
            val itemsSchema = arraySchema.itemsSchema
            return when {
                (
                    itemsSchema.isInlinedObjectDefinition() ||
                        itemsSchema.isInlinedDiscriminatedOneOfSuperInterface() ||
                        (
                            itemsSchema.isInlinedOneOfSuperInterface() &&
                                itemsSchema.isSubTypeDeductionEnabled()
                        )
                ) &&
                    !itemsSchema.isUnsupportedComplexInlinedDefinition() ->
                    Object(ModelNameRegistry.getOrRegister(arraySchema, enclosingSchema, direction = direction))
                arraySchema.hasInlinedItemsSchemaWithOneOf() || arraySchema.hasInlinedItemsSchemaOfTypeObject() ->
                    Object(ModelNameRegistry.getOrRegister(arraySchema, direction = direction))
                arraySchema.itemsSchema.isSchemaAbsent() -> getOverridableAnyType()
                itemsSchema.name != null && itemsSchema.name in nextSeenArraySchemas -> {
                    logger.warning(
                        "Schema ${itemsSchema.name} is an array whose items lead back to itself; " +
                            "generating ${getOverridableAnyType().modelKClass.simpleName}. Use a named item schema for a recursive list.",
                    )
                    getOverridableAnyType()
                }
                else -> from(itemsSchema, oasKey, enclosingSchema, direction = direction, seenArraySchemas = nextSeenArraySchemas)
            }
        }

        private fun getOverridableAnyType(): KotlinTypeInfo = if (isAnyAsJsonElementActive()) JsonElement else AnyType

        /**
         * Untyped values use [JsonElement] under KOTLINX_SERIALIZATION, because kotlinx has no
         * serializer for `Any`. [CodeGenTypeOverride.ANY_AS_ANY] restores the `Any` default.
         * Returns null when `Any` is active, so callers keep their `Any`-based type.
         */
        fun anyAsJsonElementMapValueOverride(): KotlinTypeInfo? = if (isAnyAsJsonElementActive()) JsonElement else null

        private fun isAnyAsJsonElementActive(): kotlin.Boolean =
            when {
                CodeGenTypeOverride.ANY_AS_ANY in MutableSettings.typeOverrides -> false
                MutableSettings.serializationLibrary == KOTLINX_SERIALIZATION -> true
                CodeGenTypeOverride.ANY_AS_JSONELEMENT in MutableSettings.typeOverrides -> {
                    logger.log(
                        Level.WARNING,
                        """
                        The override flag 'ANY_AS_JSONELEMENT' requires the KOTLINX_SERIALIZATION serialization
                        library and is ignored. Defaulting to `Any`...
                        """.trimIndent(),
                    )
                    false
                }
                else -> false
            }

        private fun getOverridableByteArray(): KotlinTypeInfo {
            val types: Set<CodeGenerationType> = MutableSettings.generationTypes
            val typeOverrides = MutableSettings.typeOverrides
            return when {
                CodeGenerationType.CLIENT in types && CodeGenTypeOverride.BYTEARRAY_AS_INPUTSTREAM in typeOverrides -> {
                    logger.log(
                        Level.WARNING,
                        """
                        Client code generation does not support streaming, yet. The override flag 
                        'BYTEARRAY_AS_INPUTSTREAM' is ignored. If generating server side code, please consider 
                        splitting the client & server in different fabrikt executions. Defaulting to `ByteArray`...
                        """.trimIndent(),
                    )
                    ByteArray
                }

                CodeGenTypeOverride.BYTEARRAY_AS_INPUTSTREAM in typeOverrides -> InputStream
                else -> ByteArray
            }
        }
    }
}
