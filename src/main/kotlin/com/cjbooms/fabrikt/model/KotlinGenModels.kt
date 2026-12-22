package com.cjbooms.fabrikt.model

import com.cjbooms.fabrikt.model.Destinations.clientPackage
import com.cjbooms.fabrikt.model.Destinations.controllersPackage
import com.cjbooms.fabrikt.model.Destinations.modelsPackage
import com.cjbooms.fabrikt.util.FileUtils.addFileDisclaimer
import com.cjbooms.fabrikt.util.GeneratedAnnotations.addGeneratedAnnotation
import com.cjbooms.fabrikt.util.GeneratedVisibilityModifiers.withVisibility
import com.cjbooms.fabrikt.util.NormalisedString.toKotlinParameterName
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.asTypeName

sealed class GeneratedType(
    spec: TypeSpec,
    val destinationPackage: String,
) {
    val spec: TypeSpec = spec.addGeneratedAnnotation().withVisibility()
    val className = ClassName(destinationPackage, spec.name!!)
}

abstract class KotlinTypes(
    types: Collection<GeneratedType>,
) {
    open val files: Collection<FileSpec> =
        types
            .map {
                FileSpec
                    .builder(types.first().destinationPackage, it.className.simpleName)
                    .addType(it.spec)
                    .build()
            }.toSet()
}

class ModelType(
    spec: TypeSpec,
    basePackage: String,
    destinationPackage: String = modelsPackage(basePackage),
) : GeneratedType(spec, destinationPackage)

class ClientType(
    spec: TypeSpec,
    basePackage: String,
    val imports: Set<Pair<String, String>> = emptySet(),
    destinationPackage: String = clientPackage(basePackage),
) : GeneratedType(spec, destinationPackage) {
    companion object {
        const val SIMPLE_CLIENT_SUFFIX = "Client"
    }
}

class ControllerType(
    spec: TypeSpec,
    basePackage: String,
) : GeneratedType(spec, controllersPackage(basePackage)) {
    companion object {
        const val SUFFIX = "Controller"
    }
}

class ControllerLibraryType(
    spec: TypeSpec,
    basePackage: String,
    properties: List<PropertySpec> = emptyList(),
) : GeneratedType(spec, controllersPackage(basePackage)) {
    val properties: List<PropertySpec> = properties.map { it.withVisibility() }
}

data class Models(
    val models: Collection<ModelType>,
) : KotlinTypes(models) {
    override val files: Collection<FileSpec> = models.toFileSpec()
}

data class Clients(
    val clients: Collection<ClientType>,
) : KotlinTypes(clients) {
    override val files: Collection<FileSpec> =
        clients
            .map {
                val builder =
                    FileSpec
                        .builder(it.destinationPackage, it.className.simpleName)
                        .addType(it.spec)
                        .addFileDisclaimer()
                it.imports.forEach { (pkg, name) ->
                    builder.addImport(pkg, name)
                }
                builder.build()
            }.toSet()
}

fun <T : GeneratedType> Collection<T>.toFileSpec(): Collection<FileSpec> =
    this
        .map {
            FileSpec
                .builder(it.destinationPackage, it.className.simpleName)
                .addFileDisclaimer()
                .addType(it.spec)
                .apply {
                    if (it is ControllerLibraryType) {
                        it.properties.forEach(::addProperty)
                    }
                }.build()
        }

/**
 * The IncomingParameter class is intended to represent a given name and type
 * of an incoming request, be it either a header, url param, path param, or body
 */
sealed class IncomingParameter(
    val oasName: String,
    val description: String?,
    val type: TypeName,
    val isRequired: Boolean,
) {
    val name: String = oasName.toKotlinParameterName()

    abstract val typeInfo: KotlinTypeInfo

    /**
     * Whether the generated Kotlin type should be nullable. Optional parameters are nullable unless they
     * supply a default value, in which case the value is always populated (e.g. Spring's
     * `@RequestParam(defaultValue = ...)`) and the type stays non-nullable.
     */
    open val isNullable: Boolean get() = !isRequired

    open fun toParameterSpecBuilder(treatAnyTypeHeadersAsStrings: Boolean = false): ParameterSpec.Builder =
        ParameterSpec.builder(
            name = name,
            type = if (isNullable) type.copy(nullable = true) else type,
        )
}

open class BodyParameter(
    oasName: String,
    description: String?,
    type: TypeName,
    override val typeInfo: KotlinTypeInfo,
    isRequired: Boolean = false,
    open val schema: OpenApiSchema,
) : IncomingParameter(oasName, description, type, isRequired)

class MultipartParameter(
    oasName: String,
    description: String?,
    type: TypeName,
    override val typeInfo: KotlinTypeInfo,
    isRequired: Boolean = false,
    val schema: OpenApiSchema,
    val partName: String,
    val isBinaryFile: Boolean = false,
    val contentType: String? = null,
) : IncomingParameter(oasName, description, type, isRequired)

class RequestParameter(
    oasName: String,
    description: String?,
    type: TypeName,
    isRequired: Boolean = false,
    var originalName: String,
    val parameterLocation: RequestParameterLocation,
    override val typeInfo: KotlinTypeInfo,
    val minimum: Number? = null,
    val maximum: Number? = null,
    val minLength: Number? = null,
    val maxLength: Number? = null,
    val pattern: String? = null,
    val format: String? = null,
    val minItems: Int? = null,
    val maxItems: Int? = null,
    val explode: Boolean? = null,
    val defaultValue: Any? = null,
    val isDeprecated: Boolean = false,
) : IncomingParameter(oasName, description, type, isRequired) {
    init {
        require(parameterLocation !is CookieParam || typeInfo.supportsCookieSerialization()) {
            "Cookie parameter '$originalName' has an unsupported type. " +
                "Cookie parameters support scalar values, enums, and arrays of those types."
        }
    }

    constructor(oasName: String, description: String?, type: TypeName, parameter: OpenApiParameter) : this(
        oasName = oasName,
        description = description,
        type = type,
        isRequired = parameter.isRequired,
        originalName = parameter.name,
        parameterLocation = RequestParameterLocation(parameter.`in`),
        typeInfo = KotlinTypeInfo.fromRequestParameterSchema(parameter.schema, oasName),
        minimum = parameter.schema.minimum,
        maximum = parameter.schema.maximum,
        minLength = parameter.schema.minLength,
        maxLength = parameter.schema.maxLength,
        pattern = parameter.schema.pattern,
        format = parameter.schema.format,
        minItems = parameter.schema.minItems,
        maxItems = parameter.schema.maxItems,
        explode = parameter.explode,
        defaultValue = parameter.schema.default,
        isDeprecated = parameter.isDeprecated,
    )

    override val isNullable: Boolean get() = !isRequired && defaultValue == null

    override fun toParameterSpecBuilder(treatAnyTypeHeadersAsStrings: Boolean): ParameterSpec.Builder {
        val builder =
            if (treatAnyTypeHeadersAsStrings &&
                parameterLocation == HeaderParam &&
                (typeInfo == KotlinTypeInfo.AnyType || typeInfo == KotlinTypeInfo.JsonElement)
            ) {
                ParameterSpec.builder(
                    name = name,
                    type = if (isNullable) String::class.asTypeName().copy(nullable = true) else String::class.asTypeName(),
                )
            } else {
                super.toParameterSpecBuilder(treatAnyTypeHeadersAsStrings)
            }
        return builder
    }
}

private fun KotlinTypeInfo.supportsCookieSerialization(): Boolean =
    when (this) {
        KotlinTypeInfo.AnyType,
        KotlinTypeInfo.ByteArray,
        KotlinTypeInfo.InputStream,
        KotlinTypeInfo.JsonElement,
        KotlinTypeInfo.JsonObject,
        KotlinTypeInfo.UnknownAdditionalProperties,
        KotlinTypeInfo.UntypedObject,
        KotlinTypeInfo.UntypedObjectAdditionalProperties,
        is KotlinTypeInfo.GeneratedTypedAdditionalProperties,
        is KotlinTypeInfo.Map,
        is KotlinTypeInfo.MapTypeAdditionalProperties,
        is KotlinTypeInfo.Object,
        is KotlinTypeInfo.SimpleTypedAdditionalProperties,
        -> false

        is KotlinTypeInfo.Array -> parameterizedType.supportsCookieSerialization() && parameterizedType !is KotlinTypeInfo.Array
        else -> true
    }
