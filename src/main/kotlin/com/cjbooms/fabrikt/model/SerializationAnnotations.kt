package com.cjbooms.fabrikt.model

import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.TypeSpec

sealed interface SerializationAnnotations {
    /**
     * Whether to include backing property for a polymorphic discriminator
     */
    val supportsBackingPropertyForDiscriminator: Boolean

    /**
     * Whether properties of a polymorphic super type may have backing fields that subtypes
     * override and pass through the superclass constructor
     */
    val supportsInheritedBackingProperties: Boolean

    /**
     * Whether the annotation supports OpenAPI's additional properties
     * https://spec.openapis.org/oas/v3.0.0.html#model-with-map-dictionary-properties
     */
    val supportsAdditionalProperties: Boolean

    fun addIgnore(propertySpecBuilder: PropertySpec.Builder): PropertySpec.Builder

    fun addGetter(funSpecBuilder: FunSpec.Builder): FunSpec.Builder

    fun addSetter(funSpecBuilder: FunSpec.Builder): FunSpec.Builder

    /** Stops an inherited additional-properties setter from capturing unknown properties. */
    fun addDisabledSetter(funSpecBuilder: FunSpec.Builder): FunSpec.Builder

    fun addProperty(
        propertySpecBuilder: PropertySpec.Builder,
        oasKey: String,
        kotlinTypeInfo: KotlinTypeInfo,
    ): PropertySpec.Builder

    fun addParameter(
        propertySpecBuilder: PropertySpec.Builder,
        oasKey: String,
        isRequired: Boolean,
        typeInfo: KotlinTypeInfo,
    ): PropertySpec.Builder

    fun addClassAnnotation(typeSpecBuilder: TypeSpec.Builder): TypeSpec.Builder

    fun addRequiredDefault(propertySpecBuilder: PropertySpec.Builder): PropertySpec.Builder = propertySpecBuilder

    fun addBasePolymorphicTypeAnnotation(
        typeSpecBuilder: TypeSpec.Builder,
        propertyName: String,
    ): TypeSpec.Builder

    fun addPolymorphicSubTypesAnnotation(
        typeSpecBuilder: TypeSpec.Builder,
        mappings: Map<String, TypeName>,
        enumDiscriminator: KotlinTypeInfo.Enum? = null,
    ): TypeSpec.Builder

    /** Discriminator-less polymorphism for the sealed super-interface. No-op for libraries
     *  without a deduction equivalent (e.g. kotlinx). */
    fun addPolymorphicSubTypeDeductionAnnotation(
        typeSpecBuilder: TypeSpec.Builder,
        subTypes: List<TypeName>,
    ): TypeSpec.Builder

    /**
     * Whether nested multi-discriminator `oneOf` sealed interfaces should emit a custom
     * content-based polymorphic serializer instead of class-discriminator annotations.
     */
    val supportsContentPolymorphicSerializer: Boolean
        get() = false

    fun addContentPolymorphicSerializer(
        typeSpecBuilder: TypeSpec.Builder,
        modelType: ClassName,
        discriminatorPropertyName: String,
        mappings: Map<String, TypeName>,
    ): TypeSpec.Builder = typeSpecBuilder

    fun addSubtypeMappingAnnotation(
        typeSpecBuilder: TypeSpec.Builder,
        mapping: String,
    ): TypeSpec.Builder

    fun addEnumPropertyAnnotation(propSpecBuilder: PropertySpec.Builder): PropertySpec.Builder

    fun addEnumConstantAnnotation(
        enumSpecBuilder: TypeSpec.Builder,
        enumValue: String,
    ): TypeSpec.Builder

    fun addEnumDefaultAnnotation(
        enumSpecBuilder: TypeSpec.Builder,
        enumValue: String,
    ): TypeSpec.Builder

    /** Routes deserialization of a fault-tolerant enum through its `fromValue` fallback. No-op for libraries
     *  where [addEnumDefaultAnnotation] already handles unknown values (e.g. Jackson). */
    fun addFaultTolerantEnumSerializer(
        enumSpecBuilder: TypeSpec.Builder,
        enumType: ClassName,
    ): TypeSpec.Builder

    fun annotateArrayElementType(
        elementType: TypeName,
        elementTypeInfo: KotlinTypeInfo,
    ): TypeName

    fun annotateMapValueType(
        valueType: TypeName,
        valueTypeInfo: KotlinTypeInfo,
    ): TypeName
}
