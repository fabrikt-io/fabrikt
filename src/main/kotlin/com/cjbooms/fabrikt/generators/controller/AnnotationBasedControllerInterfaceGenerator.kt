package com.cjbooms.fabrikt.generators.controller

import com.cjbooms.fabrikt.configurations.Packages
import com.cjbooms.fabrikt.generators.ValidationAnnotations
import com.cjbooms.fabrikt.model.ControllerType
import com.cjbooms.fabrikt.model.IncomingParameter
import com.cjbooms.fabrikt.model.KotlinTypeInfo
import com.cjbooms.fabrikt.model.OpenApiOperation
import com.cjbooms.fabrikt.model.OpenApiPath
import com.cjbooms.fabrikt.model.RequestParameter
import com.cjbooms.fabrikt.model.SourceApi
import com.cjbooms.fabrikt.util.SchemaParserExtensions.basePath
import com.cjbooms.fabrikt.util.requestOperations
import com.cjbooms.fabrikt.util.toUpperCase
import com.squareup.kotlinpoet.AnnotationSpec
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.TypeSpec

abstract class AnnotationBasedControllerInterfaceGenerator(
    private val packages: Packages,
    private val api: SourceApi,
    private val validationAnnotations: ValidationAnnotations,
) {
    abstract fun buildFunction(
        path: OpenApiPath,
        op: OpenApiOperation,
        verb: String,
    ): FunSpec

    /**
     * Builds the controller functions for a single operation. Targets that can route one operation to several
     * methods (e.g. per API version) override this; the default emits the single aggregate method.
     */
    protected open fun buildFunctions(
        path: OpenApiPath,
        op: OpenApiOperation,
        verb: String,
    ): List<FunSpec> = listOf(buildFunction(path, op, verb))

    abstract fun controllerBuilder(
        className: String,
        basePath: String,
    ): TypeSpec.Builder

    protected open fun supportsOperation(
        verb: String,
        path: String,
    ): Boolean = true

    fun buildController(
        resourceName: String,
        paths: Collection<OpenApiPath>,
    ): ControllerType {
        val typeBuilder: TypeSpec.Builder =
            controllerBuilder(
                className = ControllerGeneratorUtils.controllerName(resourceName),
                basePath = api.openApi3.basePath(),
            )

        paths
            .flatMap { path ->
                api
                    .requestOperations(path)
                    .filter { it.first.toUpperCase() != "HEAD" }
                    .filter { supportsOperation(it.first, path.pathString) }
                    .flatMap { op ->
                        buildFunctions(
                            path,
                            op.second,
                            op.first,
                        )
                    }
            }.forEach { typeBuilder.addFunction(it) }

        return ControllerType(
            typeBuilder.build(),
            packages.base,
        )
    }

    fun ParameterSpec.Builder.addValidationAnnotations(parameter: RequestParameter): ParameterSpec.Builder {
        if (parameter.typeInfo.supportsConstraintAnnotations) {
            if (parameter.minimum != null) this.maybeAddAnnotation(validationAnnotations.min(parameter.minimum.toLong()))
            if (parameter.maximum != null) this.maybeAddAnnotation(validationAnnotations.max(parameter.maximum.toLong()))
        }
        if (parameter.typeInfo == KotlinTypeInfo.Text && parameter.format == "email") {
            this.maybeAddAnnotation(validationAnnotations.email())
        }
        val hasLengthBounds = parameter.minLength != null || parameter.maxLength != null
        if (parameter.typeInfo == KotlinTypeInfo.Text && hasLengthBounds) {
            this.maybeAddAnnotation(
                (validationAnnotations.size(parameter.minLength?.toInt(), parameter.maxLength?.toInt())),
            )
        }
        if (parameter.typeInfo == KotlinTypeInfo.Text && parameter.pattern != null) {
            this.maybeAddAnnotation(validationAnnotations.pattern(parameter.pattern))
        }
        if (parameter.typeInfo is KotlinTypeInfo.Array && (parameter.minItems != null || parameter.maxItems != null)) {
            this.maybeAddAnnotation(validationAnnotations.size(parameter.minItems, parameter.maxItems))
        }
        if (parameter.typeInfo.isComplexType && !parameter.typeInfo.isContainer) {
            this.maybeAddAnnotation(validationAnnotations.parameterValid())
        }
        return this
    }

    /**
     * Adds a declaration-level `@Valid` for a body or multipart part, unless the parameter is a
     * container — those carry `@Valid` on the container's type argument instead (see ModelGenerator).
     */
    fun ParameterSpec.Builder.maybeAddValidAnnotation(parameter: IncomingParameter): ParameterSpec.Builder =
        maybeAddAnnotation(if (!parameter.typeInfo.isContainer) validationAnnotations.parameterValid() else null)

    fun ParameterSpec.Builder.maybeAddAnnotation(annotation: AnnotationSpec?) =
        if (annotation != null) this.addAnnotation(annotation) else this
}
