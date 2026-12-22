package com.cjbooms.fabrikt.generators

import com.cjbooms.fabrikt.cli.JacksonNullabilityMode
import com.cjbooms.fabrikt.generators.AdditionalPropertiesUtils.addAdditionalPropertiesToClass
import com.cjbooms.fabrikt.generators.GeneratorUtils.addDeprecation
import com.cjbooms.fabrikt.generators.GeneratorUtils.toKDoc
import com.cjbooms.fabrikt.generators.model.JacksonMetadata
import com.cjbooms.fabrikt.model.JacksonAnnotations
import com.cjbooms.fabrikt.model.KotlinTypeInfo
import com.cjbooms.fabrikt.model.PropertyInfo
import com.cjbooms.fabrikt.model.SerializationAnnotations
import com.cjbooms.fabrikt.util.NormalisedString.toEnumName
import com.squareup.kotlinpoet.AnnotationSpec
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.TypeSpec

data class ClassSettings(
    val polymorphyType: PolymorphyType,
    val extensions: Map<String, Any> = emptyMap(),
    val isOpenSuperType: Boolean = false,
    val hasOpenSuperType: Boolean = false,
    val parentDiscriminatorValue: String? = null,
    val keepDiscriminatorProperties: Boolean = false,
    val discriminatorDefaults: Map<String, String> = emptyMap(),
) {
    val isMergePatchPattern = extensions["x-json-merge-patch"] as? Boolean ?: false
    val addJsonIncludeNonNullAnnotation = extensions["x-jackson-include-non-null"] as? Boolean ?: false
    val nullableObjectRefs: Set<String> =
        (extensions["x-FABRIKT-INTERNAL-nullable"] as? List<*>)?.map { it.toString() }?.toSet()
            ?: emptySet()

    fun inheritsCascadedValidation(property: PropertyInfo): Boolean = hasOpenSuperType && property.isInherited

    enum class PolymorphyType {
        NONE,
        SUPER,
        SUB,
        ONE_OF,
    }
}

object PropertyUtils {
    fun PropertyInfo.addToClass(
        schemaName: String,
        type: TypeName,
        parameterizedType: TypeName,
        classBuilder: TypeSpec.Builder,
        constructorBuilder: FunSpec.Builder,
        classSettings: ClassSettings = ClassSettings(ClassSettings.PolymorphyType.NONE),
        validationAnnotations: ValidationAnnotations = JavaxValidationAnnotations,
        serializationAnnotations: SerializationAnnotations = JacksonAnnotations,
        jacksonNullabilityMode: JacksonNullabilityMode = JacksonNullabilityMode.NONE,
    ) {
        if (this.typeInfo is KotlinTypeInfo.UntypedObject && !serializationAnnotations.supportsAdditionalProperties) {
            throw UnsupportedOperationException(
                "Untyped objects not supported by selected serialization library (${this.oasKey}: ${this.schema})",
            )
        }

        val wrappedType =
            if (classSettings.isMergePatchPattern && !this.isRequired) {
                ClassName(
                    "org.openapitools.jackson.nullable",
                    "JsonNullable",
                ).parameterizedBy(type.copy(nullable = isSchemaNullable(classSettings)))
            } else {
                type
            }
        val property =
            PropertySpec
                .builder(name, wrappedType)
                .addDeprecation(schema)
                .apply {
                    if (this@addToClass is PropertyInfo.UninhabitableField) {
                        addKdoc(
                            "The OpenAPI schema for this required property cannot accept any value; " +
                                "generated as a nullable fallback.\n",
                        )
                    } else {
                        schema.toKDoc()?.let { addKdoc(it) }
                    }
                }

        if (this is PropertyInfo.AdditionalProperties) {
            addAdditionalPropertiesToClass(
                property,
                wrappedType,
                parameterizedType,
                classSettings,
                classBuilder,
                constructorBuilder,
                serializationAnnotations,
            )
        } else {
            when (classSettings.polymorphyType) {
                ClassSettings.PolymorphyType.SUPER -> {
                    if (classSettings.isOpenSuperType) {
                        property.addModifiers(KModifier.OPEN)
                        serializationAnnotations.addParameter(property, oasKey, isRequired, typeInfo)
                        serializationAnnotations.addProperty(property, oasKey, typeInfo)
                        property.addValidationAnnotations(this, validationAnnotations, classSettings)
                    } else if (this is PropertyInfo.Field && isPolymorphicDiscriminator) {
                        if (!serializationAnnotations.supportsBackingPropertyForDiscriminator) {
                            return // the serializer emits the discriminator, so it must not be a class property
                        }
                        property.addModifiers(KModifier.ABSTRACT)
                    } else if (!serializationAnnotations.supportsInheritedBackingProperties) {
                        property.addModifiers(KModifier.ABSTRACT)
                    } else {
                        property.addModifiers(KModifier.OPEN)
                    }
                }

                ClassSettings.PolymorphyType.SUB -> {
                    if (this is PropertyInfo.Field && isPolymorphicDiscriminator) {
                        if (!serializationAnnotations.supportsBackingPropertyForDiscriminator) {
                            return // the serializer emits the discriminator, so it must not be a class property
                        }
                        property.addModifiers(KModifier.OVERRIDE)
                        if (classSettings.hasOpenSuperType) {
                            classBuilder.addSuperclassConstructorParameter("%N = %N", name, name)
                        }
                    } else {
                        if (isInherited) {
                            property.addModifiers(KModifier.OVERRIDE)
                            if (serializationAnnotations.supportsInheritedBackingProperties) {
                                if (classSettings.hasOpenSuperType) {
                                    classBuilder.addSuperclassConstructorParameter("%N = %N", name, name)
                                } else {
                                    classBuilder.addSuperclassConstructorParameter(name)
                                }
                            }
                        }
                        serializationAnnotations.addParameter(property, oasKey, isRequired, typeInfo)
                    }
                    serializationAnnotations.addProperty(property, oasKey, typeInfo)
                    property.addValidationAnnotations(this, validationAnnotations, classSettings)
                }

                ClassSettings.PolymorphyType.NONE -> {
                    serializationAnnotations.addParameter(property, oasKey, isRequired, typeInfo)
                    serializationAnnotations.addProperty(property, oasKey, typeInfo)
                    property.addValidationAnnotations(this, validationAnnotations, classSettings)
                }

                ClassSettings.PolymorphyType.ONE_OF -> {
                    if (!isDiscriminatorFieldWithSingleKnownValue(classSettings, schemaName)) {
                        serializationAnnotations.addParameter(property, oasKey, isRequired, typeInfo)
                    }
                    serializationAnnotations.addProperty(property, oasKey, typeInfo)
                    property.addValidationAnnotations(this, validationAnnotations, classSettings)
                }
            }

            if (isDiscriminatorFieldWithSingleKnownValue(classSettings, schemaName)) {
                this as PropertyInfo.Field
                if (classSettings.polymorphyType in listOf(ClassSettings.PolymorphyType.SUB, ClassSettings.PolymorphyType.ONE_OF)) {
                    if (!serializationAnnotations.supportsBackingPropertyForDiscriminator && !classSettings.keepDiscriminatorProperties) {
                        return // Skip adding the property to the class
                    } else {
                        property.initializer(name)
                        serializationAnnotations.addParameter(property, oasKey, isRequired, typeInfo)
                        val constructorParameter: ParameterSpec.Builder = ParameterSpec.builder(name, wrappedType)
                        val discriminators = maybeDiscriminator.getDiscriminatorMappings(schemaName)
                        when (val discriminator = discriminators.single()) {
                            is PropertyInfo.DiscriminatorKey.EnumKey ->
                                constructorParameter.defaultValue("%T.%L", wrappedType, discriminator.enumKey)

                            is PropertyInfo.DiscriminatorKey.StringKey ->
                                constructorParameter.defaultValue("%S", discriminator.stringValue)
                        }
                        if (classSettings.keepDiscriminatorProperties) {
                            serializationAnnotations.addRequiredDefault(property)
                        }
                        constructorBuilder.addParameter(constructorParameter.build())
                    }
                }
            } else if (!property.modifiers.contains(KModifier.ABSTRACT)) {
                property.initializer(name)
                val constructorParameter: ParameterSpec.Builder = ParameterSpec.builder(name, wrappedType)
                val oasDefault = getDefaultValue(this, parameterizedType)

                val enforceNonNull =
                    jacksonNullabilityMode in
                        setOf(
                            JacksonNullabilityMode.ENFORCE_OPTIONAL_NON_NULL,
                            JacksonNullabilityMode.STRICT,
                        )

                val enforceRequiredNullable =
                    jacksonNullabilityMode in
                        setOf(
                            JacksonNullabilityMode.ENFORCE_REQUIRED_NULLABLE,
                            JacksonNullabilityMode.STRICT,
                        )

                val isSchemaNullable = isSchemaNullable(classSettings)

                if (enforceRequiredNullable && isRequired && isSchemaNullable) {
                    property.addAnnotation(JacksonMetadata.JSON_INCLUDE_ALWAYS)
                }

                if (classSettings.isOpenSuperType && this is PropertyInfo.Field && isPolymorphicDiscriminator) {
                    classSettings.parentDiscriminatorValue?.let { value ->
                        when (typeInfo) {
                            is KotlinTypeInfo.Enum ->
                                constructorParameter.defaultValue(
                                    "%T.%L",
                                    wrappedType.copy(nullable = false),
                                    value.toEnumName(),
                                )
                            else -> constructorParameter.defaultValue("%S", value)
                        }
                    }
                } else if (!isRequired) {
                    if (classSettings.addJsonIncludeNonNullAnnotation || (enforceNonNull && !isSchemaNullable)) {
                        property.addAnnotation(JacksonMetadata.JSON_INCLUDE_NON_NULL)
                    }
                    if (oasDefault != null) {
                        val wrappedDefault =
                            if (classSettings.isMergePatchPattern) {
                                OasDefault.JsonNullableValue(oasDefault)
                            } else {
                                oasDefault
                            }
                        constructorParameter.defaultValue(wrappedDefault.getDefault())
                        if (classSettings.keepDiscriminatorProperties && oasKey in classSettings.discriminatorDefaults) {
                            serializationAnnotations.addRequiredDefault(property)
                        }
                    } else if (this is PropertyInfo.Field && classSettings.keepDiscriminatorProperties) {
                        val discDefault =
                            memberDiscriminatorDefault(wrappedType.copy(nullable = false), classSettings, serializationAnnotations)
                        if (discDefault != null) {
                            constructorParameter.defaultValue(discDefault)
                            serializationAnnotations.addRequiredDefault(property)
                        } else {
                            val undefinedDefault =
                                if (classSettings.isMergePatchPattern) {
                                    "JsonNullable.undefined()"
                                } else {
                                    "null"
                                }
                            constructorParameter.defaultValue(undefinedDefault)
                        }
                    } else {
                        val undefinedDefault =
                            if (classSettings.isMergePatchPattern) {
                                "JsonNullable.undefined()"
                            } else {
                                "null"
                            }
                        constructorParameter.defaultValue(undefinedDefault)
                    }
                } else if (this is PropertyInfo.Field && compositionDefault != null) {
                    oasDefault?.let {
                        constructorParameter.defaultValue(it.getDefault())
                        serializationAnnotations.addRequiredDefault(property)
                    }
                } else if (this is PropertyInfo.Field) {
                    memberDiscriminatorDefault(wrappedType.copy(nullable = false), classSettings, serializationAnnotations)
                        ?.let {
                            constructorParameter.defaultValue(it)
                            if (classSettings.keepDiscriminatorProperties) {
                                serializationAnnotations.addRequiredDefault(property)
                            }
                        }
                }
                constructorBuilder.addParameter(constructorParameter.build())
            }

            classBuilder.addProperty(property.build())
        }
    }

    private fun PropertyInfo.Field.memberDiscriminatorDefault(
        type: TypeName,
        classSettings: ClassSettings,
        serializationAnnotations: SerializationAnnotations,
    ): CodeBlock? {
        val value =
            if (classSettings.keepDiscriminatorProperties) {
                classSettings.discriminatorDefaults[oasKey] ?: memberDiscriminatorValues.singleOrNull()
            } else {
                memberDiscriminatorValues.singleOrNull()
            } ?: return null
        if (classSettings.polymorphyType != ClassSettings.PolymorphyType.ONE_OF ||
            (!serializationAnnotations.supportsBackingPropertyForDiscriminator && !classSettings.keepDiscriminatorProperties)
        ) {
            return null
        }
        return when (val info = typeInfo) {
            is KotlinTypeInfo.Enum ->
                info.entries.firstOrNull { it == value }?.let { CodeBlock.of("%T.%L", type, it.toEnumName()) }
            KotlinTypeInfo.Text -> CodeBlock.of("%S", value)
            else -> null
        }
    }

    private fun PropertyInfo.isDiscriminatorFieldWithSingleKnownValue(
        classSettings: ClassSettings,
        schemaName: String,
    ) = this is PropertyInfo.Field &&
        isPolymorphicDiscriminator &&
        !classSettings.isOpenSuperType &&
        classSettings.polymorphyType != ClassSettings.PolymorphyType.NONE &&
        maybeDiscriminator.getDiscriminatorMappings(schemaName).size == 1

    private fun Map<String, PropertyInfo.DiscriminatorKey>?.getDiscriminatorMappings(
        schemaName: String,
    ): List<PropertyInfo.DiscriminatorKey> =
        this
            ?.filter {
                it.value.stringValue == schemaName || it.value.modelName == schemaName
            }?.map { it.value }
            .orEmpty()

    private fun getDefaultValue(
        propTypeInfo: PropertyInfo,
        parameterizedType: TypeName,
    ): OasDefault? =
        when (propTypeInfo) {
            is PropertyInfo.Field ->
                (propTypeInfo.compositionDefault ?: propTypeInfo.schema.default)?.let {
                    val className = parameterizedType as? ClassName
                    OasDefault.from(propTypeInfo.typeInfo, className, it)
                }

            else -> null
        }

    fun PropertyInfo.isSchemaNullable(classSettings: ClassSettings): Boolean =
        this is PropertyInfo.UninhabitableField || schema.isNullable || classSettings.nullableObjectRefs.contains(oasKey)

    fun PropertyInfo.isNullable(classSettings: ClassSettings): Boolean {
        if (classSettings.isMergePatchPattern && !isRequired) return isSchemaNullable(classSettings)
        return when (this) {
            is PropertyInfo.Field -> {
                val default = compositionDefault ?: schema.default
                (!isRequired && (default == null || !OasDefault.isCompatible(typeInfo, default))) || isSchemaNullable(classSettings)
            }
            is PropertyInfo.ListField, is PropertyInfo.MapField,
            is PropertyInfo.ObjectRefField, is PropertyInfo.ObjectInlinedField,
            is PropertyInfo.OneOfInlinedField,
            ->
                !isRequired || isSchemaNullable(classSettings)
            is PropertyInfo.UninhabitableField -> true
            else -> !isRequired
        }
    }

    /**
     * Current Open API v3 Spec validation keys:
     *
     *   multipleOf             - Not Supported. No equivalent javax validation. We could add our own as a
     *   maximum                - Supported
     *   minimum                - Supported
     *   exclusiveMaximum       - Support - Used to mark the above as exclusive checks
     *   exclusiveMinimum       - Support - Used to mark the above as exclusive checks
     *   maxLength              - Supported
     *   minLength              - Supported
     *   pattern                - Supported
     *   maxItems               - Supported
     *   minItems               - Supported
     *   uniqueItems            - Not Supported. No equivalent javax validation. We could add our own as a
     *   maxProperties          - Supported
     *   minProperties          - Supported
     *   enum                   - Not currently supported. Possible to do as a regex maybe.
     */
    private fun PropertySpec.Builder.addValidationAnnotations(
        info: PropertyInfo,
        validationAnnotations: ValidationAnnotations,
        classSettings: ClassSettings,
    ) {
        if (!info.isNullable(classSettings)) maybeAddAnnotation(validationAnnotations.nonNullAnnotation)
        if (info.typeInfo.supportsConstraintAnnotations) addConstraintAnnotations(info, validationAnnotations)

        when (val typeInfo = info.typeInfo) {
            // Container element @Valid is emitted as a type-argument annotation in
            // ModelGenerator.toModelType, not as a @get:Valid on the container.
            is KotlinTypeInfo.Map, is KotlinTypeInfo.Array -> Unit

            else -> {
                if (typeInfo.isComplexType && !classSettings.inheritsCascadedValidation(info)) {
                    maybeAddAnnotation(validationAnnotations.fieldValid())
                }
            }
        }
    }

    private fun PropertySpec.Builder.addConstraintAnnotations(
        info: PropertyInfo,
        validationAnnotations: ValidationAnnotations,
    ) {
        when (info) {
            is PropertyInfo.Field -> {
                if (info.typeInfo == KotlinTypeInfo.Text) {
                    validationAnnotations.stringConstraints(info.stringConstraints).forEach {
                        addAnnotation(it.toBuilder().useSiteTarget(AnnotationSpec.UseSiteTarget.GET).build())
                    }
                }

                // Numeric value validation
                info.minimum?.let {
                    maybeAddAnnotation(
                        validationAnnotations.minRestriction(it, info.exclusiveMinimum ?: false),
                    )
                }
                info.maximum?.let {
                    maybeAddAnnotation(
                        validationAnnotations.maxRestriction(it, info.exclusiveMaximum ?: false),
                    )
                }
            }

            is PropertyInfo.CollectionValidation ->
                maybeAddSizeRestriction(validationAnnotations, info.minItems, info.maxItems)

            is PropertyInfo.MapField ->
                maybeAddSizeRestriction(validationAnnotations, info.schema.minProperties, info.schema.maxProperties)

            else -> {}
        }
    }

    private fun PropertySpec.Builder.maybeAddSizeRestriction(
        validationAnnotations: ValidationAnnotations,
        min: Int?,
        max: Int?,
    ) {
        if (min != null || max != null) maybeAddAnnotation(validationAnnotations.lengthRestriction(min, max))
    }

    private fun PropertySpec.Builder.maybeAddAnnotation(annotationSpec: AnnotationSpec?) =
        if (annotationSpec != null) addAnnotation(annotationSpec) else this
}
