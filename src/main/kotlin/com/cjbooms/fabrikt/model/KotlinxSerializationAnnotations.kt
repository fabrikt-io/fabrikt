package com.cjbooms.fabrikt.model

import com.squareup.kotlinpoet.AnnotationSpec
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.MemberName
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.asClassName
import kotlinx.serialization.Contextual
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonClassDiscriminator
import kotlinx.serialization.json.JsonContentPolymorphicSerializer
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement

object KotlinxSerializationAnnotations : SerializationAnnotations {
    private const val DEFAULT_JSON_CLASS_DISCRIMINATOR = "type"
    private const val FAULT_TOLERANT_ENUM_SERIALIZER_NAME = "Serializer"
    private const val CONTENT_POLYMORPHIC_SERIALIZER_NAME = "Serializer"

    override val supportsContentPolymorphicSerializer = true

    /**
     * Polymorphic class discriminators are added as annotations in kotlinx serialization.
     * Including them in the class definition causes compilation errors since the property name
     * will conflict with the class discriminator name.
     */
    override val supportsBackingPropertyForDiscriminator = false

    /**
     * kotlinx serialization includes superclass backing fields in the subclass serial state,
     * so a subtype overriding a supertype property with its own backing field would produce a
     * duplicate serial name. Super type properties must be abstract instead.
     */
    override val supportsInheritedBackingProperties = false

    override val supportsAdditionalProperties = false

    override fun addIgnore(propertySpecBuilder: PropertySpec.Builder) =
        propertySpecBuilder.addAnnotation(ClassName("kotlinx.serialization", "Transient"))

    override fun addGetter(funSpecBuilder: FunSpec.Builder) = funSpecBuilder // not applicable

    override fun addSetter(funSpecBuilder: FunSpec.Builder) = funSpecBuilder // not applicable

    override fun addDisabledSetter(funSpecBuilder: FunSpec.Builder) = funSpecBuilder // not applicable

    override fun addProperty(
        propertySpecBuilder: PropertySpec.Builder,
        oasKey: String,
        kotlinTypeInfo: KotlinTypeInfo,
    ): PropertySpec.Builder {
        if (kotlinTypeInfo is KotlinTypeInfo.Custom && kotlinTypeInfo.kotlinxSerializer != null) {
            propertySpecBuilder.addAnnotation(serializerAnnotation(kotlinTypeInfo.kotlinxSerializer))
        } else if (needsContextualAnnotation(kotlinTypeInfo)) {
            propertySpecBuilder.addAnnotation(AnnotationSpec.builder(Contextual::class).build())
        }
        return propertySpecBuilder.addAnnotation(
            AnnotationSpec.builder(SerialName::class).addMember("%S", oasKey).build(),
        )
    }

    override fun annotateArrayElementType(
        elementType: TypeName,
        elementTypeInfo: KotlinTypeInfo,
    ): TypeName = annotateType(elementType, elementTypeInfo)

    override fun annotateMapValueType(
        valueType: TypeName,
        valueTypeInfo: KotlinTypeInfo,
    ): TypeName = annotateType(valueType, valueTypeInfo)

    private fun annotateType(
        type: TypeName,
        typeInfo: KotlinTypeInfo,
    ): TypeName =
        if (typeInfo is KotlinTypeInfo.Custom && typeInfo.kotlinxSerializer != null) {
            type.copy(annotations = listOf(serializerAnnotation(typeInfo.kotlinxSerializer)))
        } else if (needsContextualAnnotation(typeInfo)) {
            val contextualAnnotation = AnnotationSpec.builder(Contextual::class).build()
            type.copy(annotations = listOf(contextualAnnotation))
        } else {
            type
        }

    private fun serializerAnnotation(serializer: ClassName): AnnotationSpec =
        AnnotationSpec.builder(Serializable::class).addMember("with = %T::class", serializer).build()

    private fun needsContextualAnnotation(typeInfo: KotlinTypeInfo): Boolean =
        when (typeInfo) {
            is KotlinTypeInfo.Numeric,
            is KotlinTypeInfo.Uri,
            is KotlinTypeInfo.Uuid,
            is KotlinTypeInfo.ByteArray,
            is KotlinTypeInfo.Instant,
            is KotlinTypeInfo.Date,
            is KotlinTypeInfo.DateTime,
            is KotlinTypeInfo.LocalDateTime,
            is KotlinTypeInfo.OffsetTime,
            is KotlinTypeInfo.LocalTime,
            -> true
            else -> false
        }

    override fun addParameter(
        propertySpecBuilder: PropertySpec.Builder,
        oasKey: String,
        isRequired: Boolean,
        typeInfo: KotlinTypeInfo,
    ) = propertySpecBuilder // not applicable

    override fun addClassAnnotation(typeSpecBuilder: TypeSpec.Builder) =
        typeSpecBuilder.addAnnotation(AnnotationSpec.builder(Serializable::class).build())

    override fun addRequiredDefault(propertySpecBuilder: PropertySpec.Builder): PropertySpec.Builder =
        propertySpecBuilder
            .addAnnotation(ClassName("kotlinx.serialization", "EncodeDefault"))
            .addAnnotation(
                AnnotationSpec
                    .builder(ClassName("kotlin", "OptIn"))
                    .addMember("%T::class", ClassName("kotlinx.serialization", "ExperimentalSerializationApi"))
                    .build(),
            )

    @OptIn(ExperimentalSerializationApi::class)
    override fun addBasePolymorphicTypeAnnotation(
        typeSpecBuilder: TypeSpec.Builder,
        propertyName: String,
    ) = if (propertyName != DEFAULT_JSON_CLASS_DISCRIMINATOR) {
        typeSpecBuilder.addAnnotation(
            AnnotationSpec.builder(JsonClassDiscriminator::class).addMember("%S", propertyName).build(),
        )
        val experimentalSerializationApiAnnotation =
            AnnotationSpec
                .builder(
                    // necessary because ExperimentalSerializationApi "can only be used as an annotation or as an argument to @OptIn"
                    ClassName("kotlinx.serialization", "ExperimentalSerializationApi"),
                ).build()
        typeSpecBuilder.addAnnotation(experimentalSerializationApiAnnotation)
    } else {
        typeSpecBuilder
    }

    override fun addPolymorphicSubTypesAnnotation(
        typeSpecBuilder: TypeSpec.Builder,
        mappings: Map<String, TypeName>,
        enumDiscriminator: KotlinTypeInfo.Enum?,
    ) = typeSpecBuilder // not applicable — subtypes carry a @SerialName mapping instead

    override fun addPolymorphicSubTypeDeductionAnnotation(
        typeSpecBuilder: TypeSpec.Builder,
        subTypes: List<TypeName>,
    ) = typeSpecBuilder // not applicable — kotlinx requires a class discriminator field

    override fun addContentPolymorphicSerializer(
        typeSpecBuilder: TypeSpec.Builder,
        modelType: ClassName,
        discriminatorPropertyName: String,
        mappings: Map<String, TypeName>,
    ): TypeSpec.Builder {
        val serializerType = modelType.nestedClass(CONTENT_POLYMORPHIC_SERIALIZER_NAME)
        val jsonObjectMember = MemberName("kotlinx.serialization.json", "jsonObject")
        val jsonPrimitiveMember = MemberName("kotlinx.serialization.json", "jsonPrimitive")
        val contentOrNullMember = MemberName("kotlinx.serialization.json", "contentOrNull")

        val groupedMappings = linkedMapOf<TypeName, MutableList<String>>()
        mappings.forEach { (key, type) ->
            groupedMappings.getOrPut(type) { mutableListOf() }.add(key)
        }

        val selectDeserializer =
            FunSpec
                .builder("selectDeserializer")
                .addModifiers(KModifier.OVERRIDE)
                .addParameter("element", JsonElement::class)
                .returns(DeserializationStrategy::class.asClassName().parameterizedBy(modelType))
                .beginControlFlow(
                    "return when (val discriminator = element.%M[%S]?.%M?.%M)",
                    jsonObjectMember,
                    discriminatorPropertyName,
                    jsonPrimitiveMember,
                    contentOrNullMember,
                ).apply {
                    groupedMappings.forEach { (targetType, keys) ->
                        val keyFormat = keys.joinToString(", ") { "%S" }
                        addStatement("$keyFormat -> %T.serializer()", *(keys + targetType).toTypedArray())
                    }
                    addStatement(
                        "else -> throw %T(%S + discriminator)",
                        SerializationException::class,
                        "Unknown $discriminatorPropertyName: ",
                    )
                }.endControlFlow()
                .build()

        val serializer =
            TypeSpec
                .objectBuilder(serializerType)
                .superclass(JsonContentPolymorphicSerializer::class.asClassName().parameterizedBy(modelType))
                .addSuperclassConstructorParameter("%T::class", modelType)
                .addFunction(selectDeserializer)
                .build()

        return typeSpecBuilder
            .addAnnotation(serializerAnnotation(serializerType))
            .addType(serializer)
    }

    override fun addSubtypeMappingAnnotation(
        typeSpecBuilder: TypeSpec.Builder,
        mapping: String,
    ) = typeSpecBuilder.addAnnotation(AnnotationSpec.builder(SerialName::class).addMember("%S", mapping).build())

    override fun addEnumPropertyAnnotation(propSpecBuilder: PropertySpec.Builder) = propSpecBuilder // not applicable

    override fun addEnumConstantAnnotation(
        enumSpecBuilder: TypeSpec.Builder,
        enumValue: String,
    ) = enumSpecBuilder.addAnnotation(AnnotationSpec.builder(SerialName::class).addMember("%S", enumValue).build())

    override fun addEnumDefaultAnnotation(
        enumSpecBuilder: TypeSpec.Builder,
        enumValue: String,
    ) = enumSpecBuilder // not applicable — see addFaultTolerantEnumSerializer

    /**
     * kotlinx has no default enum constant, so the built-in enum serializer throws on unknown values.
     * A nested serializer maps them to the UNRECOGNIZED fallback instead.
     * It honours `Json { decodeEnumsCaseInsensitive = true }`, which only applies to enum-kind descriptors.
     */
    override fun addFaultTolerantEnumSerializer(
        enumSpecBuilder: TypeSpec.Builder,
        enumType: ClassName,
    ): TypeSpec.Builder {
        val serializerType = enumType.nestedClass(FAULT_TOLERANT_ENUM_SERIALIZER_NAME)
        val serializer =
            TypeSpec
                .objectBuilder(serializerType)
                .addSuperinterface(KSerializer::class.asClassName().parameterizedBy(enumType))
                .addProperty(
                    PropertySpec
                        .builder("descriptor", SerialDescriptor::class, KModifier.OVERRIDE)
                        .initializer(
                            "%M(%S, %T.STRING)",
                            MemberName("kotlinx.serialization.descriptors", "PrimitiveSerialDescriptor"),
                            enumType.canonicalName,
                            PrimitiveKind::class,
                        ).build(),
                ).addFunction(
                    FunSpec
                        .builder("serialize")
                        .addModifiers(KModifier.OVERRIDE)
                        .addParameter("encoder", Encoder::class)
                        .addParameter("value", enumType)
                        .addStatement("encoder.encodeString(value.value)")
                        .build(),
                ).addFunction(
                    FunSpec
                        .builder("deserialize")
                        .addModifiers(KModifier.OVERRIDE)
                        .addParameter("decoder", Decoder::class)
                        .returns(enumType)
                        .addStatement("val value = decoder.decodeString()")
                        .addStatement(
                            "val ignoreCase = (decoder as? %T)?.json?.configuration?.decodeEnumsCaseInsensitive == true",
                            JsonDecoder::class,
                        ).addStatement("return entries.firstOrNull { it.value.equals(value, ignoreCase) } ?: UNRECOGNIZED")
                        .build(),
                ).build()
        return enumSpecBuilder
            .addAnnotation(serializerAnnotation(serializerType))
            .addType(serializer)
    }
}
