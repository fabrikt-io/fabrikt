package com.cjbooms.fabrikt.generators

import com.cjbooms.fabrikt.generators.MutableSettings
import com.cjbooms.fabrikt.generators.TypeFactory.maybeMakeMapValueNullable
import com.cjbooms.fabrikt.generators.model.KotlinxAdditionalProperties
import com.cjbooms.fabrikt.model.KotlinTypeInfo
import com.cjbooms.fabrikt.model.PropertyInfo.AdditionalProperties
import com.cjbooms.fabrikt.model.SerializationAnnotations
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
import com.squareup.kotlinpoet.asTypeName

internal object AdditionalPropertiesUtils {
    private val jsonCreator = ClassName("com.fasterxml.jackson.annotation", "JsonCreator")
    private val jsonAutoDetect = ClassName("com.fasterxml.jackson.annotation", "JsonAutoDetect")

    // A closed subtype gets no map, only a setter that rejects extra properties.
    fun AdditionalProperties.addAdditionalPropertiesToClass(
        property: PropertySpec.Builder,
        mapType: TypeName,
        parameterizedType: TypeName,
        classSettings: ClassSettings,
        classBuilder: TypeSpec.Builder,
        constructorBuilder: FunSpec.Builder,
        serializationAnnotations: SerializationAnnotations,
    ) {
        if (!MutableSettings.serializationLibrary.isJackson) {
            addJsonElementMap(classSettings, classBuilder, constructorBuilder, serializationAnnotations)
            return
        }
        val valueType = valueType(parameterizedType)
        if (closed) {
            classBuilder.addFunction(disabledParentSetter(valueType, serializationAnnotations))
            return
        }
        property.initializer(name)
        constructorBuilder.addParameter(ParameterSpec.builder(name, mapType).defaultValue("mutableMapOf()").build())
        if (sharesParentMap(classSettings)) {
            forwardToParent(property, classBuilder)
        } else {
            val modifiers = if (classSettings.polymorphyType == ClassSettings.PolymorphyType.SUPER) listOf(KModifier.OPEN) else emptyList()
            property.addModifiers(modifiers)
            classBuilder.addFunction(getter(valueType, modifiers, serializationAnnotations))
            classBuilder.addFunction(setter(valueType, modifiers, serializationAnnotations))
        }
        classBuilder.addProperty(property.build())
    }

    fun TypeSpec.Builder.addAdditionalPropertiesJsonCreator(
        primary: FunSpec,
        mapName: String,
    ) {
        if (primary.parameters.none { it.name == mapName }) return

        // The public map accessor must not become a setterless Jackson property.
        addAnnotation(
            AnnotationSpec
                .builder(jsonAutoDetect)
                .addMember("getterVisibility = %T.Visibility.NONE", jsonAutoDetect)
                .addMember("fieldVisibility = %T.Visibility.NONE", jsonAutoDetect)
                .build(),
        )
        if (KModifier.SEALED in modifiers) return

        val propertiesByName = propertySpecs.associateBy { it.name }
        val creator =
            FunSpec
                .constructorBuilder()
                .addModifiers(KModifier.PRIVATE)
                .addAnnotation(AnnotationSpec.builder(jsonCreator).addMember("mode = %T.Mode.PROPERTIES", jsonCreator).build())
                .callThisConstructor(
                    primary.parameters.map { parameter ->
                        if (parameter.name == mapName) CodeBlock.of("mutableMapOf()") else CodeBlock.of("%N", parameter.name)
                    },
                )
        primary.parameters.filterNot { it.name == mapName }.forEach { parameter ->
            val annotations =
                propertiesByName[parameter.name]
                    ?.annotations
                    .orEmpty()
                    .filter { it.useSiteTarget == AnnotationSpec.UseSiteTarget.PARAM }
                    .map { it.toBuilder().useSiteTarget(null).build() }
            creator.addParameter(parameter.toBuilder().addAnnotations(annotations).build())
        }
        addFunction(creator.build())
    }

    private fun AdditionalProperties.valueType(parameterizedType: TypeName): TypeName =
        when (val typeInfo = typeInfo) {
            is KotlinTypeInfo.MapTypeAdditionalProperties ->
                Map::class
                    .asTypeName()
                    .parameterizedBy(String::class.asTypeName(), parameterizedType.maybeMakeMapValueNullable())
            is KotlinTypeInfo.SimpleTypedAdditionalProperties ->
                typeInfo.parameterizedType.modelKClass
                    .asTypeName()
                    .maybeMakeMapValueNullable()
            else -> parameterizedType
        }.maybeMakeMapValueNullable()

    private fun AdditionalProperties.sharesParentMap(classSettings: ClassSettings) =
        classSettings.polymorphyType == ClassSettings.PolymorphyType.SUB && isInherited

    private fun AdditionalProperties.addJsonElementMap(
        classSettings: ClassSettings,
        classBuilder: TypeSpec.Builder,
        constructorBuilder: FunSpec.Builder,
        serializationAnnotations: SerializationAnnotations,
    ) {
        val mapType = KotlinxAdditionalProperties.mutableMapOfJsonElement
        val map = PropertySpec.builder(name, mapType)
        if (classSettings.polymorphyType == ClassSettings.PolymorphyType.SUPER) {
            classBuilder.addProperty(map.addModifiers(KModifier.ABSTRACT).build())
            return
        }
        serializationAnnotations.addIgnore(map)
        map.initializer(name)
        if (sharesParentMap(classSettings)) map.addModifiers(KModifier.OVERRIDE)
        constructorBuilder.addParameter(ParameterSpec.builder(name, mapType).defaultValue("mutableMapOf()").build())
        classBuilder.addProperty(map.build())
    }

    private fun AdditionalProperties.forwardToParent(
        property: PropertySpec.Builder,
        classBuilder: TypeSpec.Builder,
    ) {
        property.addModifiers(KModifier.OVERRIDE)
        classBuilder.addSuperclassConstructorParameter("%N = %N", name, name)
    }

    private fun AdditionalProperties.getter(
        valueType: TypeName,
        modifiers: List<KModifier>,
        serializationAnnotations: SerializationAnnotations,
    ): FunSpec =
        FunSpec
            .builder("get")
            .addModifiers(modifiers)
            .returns(Map::class.asTypeName().parameterizedBy(String::class.asTypeName(), valueType))
            .addStatement("return %N", name)
            .also { serializationAnnotations.addGetter(it) }
            .build()

    private fun AdditionalProperties.setter(
        valueType: TypeName,
        modifiers: List<KModifier>,
        serializationAnnotations: SerializationAnnotations,
    ): FunSpec =
        FunSpec
            .builder("set")
            .addModifiers(modifiers)
            .addParameter("name", String::class)
            .addParameter("value", valueType)
            .addStatement("%N[name] = value", name)
            .also { serializationAnnotations.addSetter(it) }
            .build()

    private fun disabledParentSetter(
        valueType: TypeName,
        serializationAnnotations: SerializationAnnotations,
    ): FunSpec =
        FunSpec
            .builder("set")
            .addModifiers(KModifier.OVERRIDE)
            .addParameter("name", String::class)
            .addParameter("value", valueType)
            .addStatement("super.set(name, value)")
            .also { serializationAnnotations.addDisabledSetter(it) }
            .build()
}
