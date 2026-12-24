package com.cjbooms.fabrikt.generators

import com.cjbooms.fabrikt.cli.ControllerCodeGenOptionType
import com.cjbooms.fabrikt.generators.model.ModelGenerator.Companion.toModelType
import com.cjbooms.fabrikt.model.BodyParameter
import com.cjbooms.fabrikt.model.CookieParam
import com.cjbooms.fabrikt.model.DeprecationAnnotations
import com.cjbooms.fabrikt.model.HeaderParam
import com.cjbooms.fabrikt.model.IncomingParameter
import com.cjbooms.fabrikt.model.KotlinTypeInfo
import com.cjbooms.fabrikt.model.MultipartParameter
import com.cjbooms.fabrikt.model.OpenApiSchema
import com.cjbooms.fabrikt.model.PathParam
import com.cjbooms.fabrikt.model.PropertyInfo
import com.cjbooms.fabrikt.model.QueryParam
import com.cjbooms.fabrikt.model.RequestParameter
import com.cjbooms.fabrikt.util.GroupingStrategy
import com.cjbooms.fabrikt.util.NormalisedString.camelCase
import com.cjbooms.fabrikt.util.NormalisedString.toKotlinParameterName
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isSimpleType
import com.cjbooms.fabrikt.util.SchemaParserExtensions.safeName
import com.cjbooms.fabrikt.util.capitalized
import com.cjbooms.fabrikt.util.decapitalized
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.asTypeName
import java.util.function.Predicate
import com.cjbooms.fabrikt.model.OpenApiMediaType as MediaType
import com.cjbooms.fabrikt.model.OpenApiOperation as Operation
import com.cjbooms.fabrikt.model.OpenApiParameter as Parameter
import com.cjbooms.fabrikt.model.OpenApiRequestBody as RequestBody
import com.cjbooms.fabrikt.model.OpenApiResponse as Response

object GeneratorUtils {
    private val logger =
        java.util.logging.Logger
            .getGlobal()

    fun FunSpec.Builder.addDeprecation(operation: Operation): FunSpec.Builder =
        apply {
            if (operation.isDeprecated) addAnnotation(DeprecationAnnotations.operation())
        }

    fun TypeSpec.Builder.addDeprecation(schema: OpenApiSchema): TypeSpec.Builder =
        apply {
            if (schema.isDeprecated) addAnnotation(DeprecationAnnotations.schema())
        }

    fun PropertySpec.Builder.addDeprecation(schema: OpenApiSchema): PropertySpec.Builder =
        apply {
            if (schema.isDeprecated) addAnnotation(DeprecationAnnotations.property())
        }

    /**
     * It resolves the API operation body request to its body type. If multiple content medias are found, then it will
     * resolve to the schema reference of the first media type, otherwise it assumes no request body defined for
     * the given operation.
     */
    fun RequestBody.toBodyParameterSpec(basePackage: String): List<ParameterSpec> =
        this.toBodyRequestSchema().map {
            val modelType =
                toModelType(
                    basePackage = basePackage,
                    typeInfo = KotlinTypeInfo.fromRequest(it),
                    isNullable = !this.isRequired,
                )
            ParameterSpec
                .builder(
                    it.toVarName(),
                    modelType,
                ).build()
        }

    /**
     * It resolves the given either `query` of `form` parameter to its corresponding function param specification.
     */
    fun Parameter.toParameterSpec(basePackage: String): ParameterSpec =
        ParameterSpec
            .builder(
                this.name.toKCodeName(),
                toModelType(
                    basePackage = basePackage,
                    typeInfo = KotlinTypeInfo.fromRequest(this.schema),
                    isNullable = !this.isRequired && this.schema.default == null,
                ),
            ).build()

    /**
     * It converts any string to a variable or function name by removing all non-letter-or-digit characters and transforms
     * the in-between resulting words into `camel case`.
     * e.g. `GET /my-resource/path/{param}` -> getMyResourcePathParam
     */
    fun String.toKCodeName(): String {
        val delimiters =
            this
                .partition(Char::isLetterOrDigit)
                .second
                .toCharArray()
                .map(Char::toString)
                .toTypedArray()
        return this
            .splitToSequence(*delimiters)
            .mapNotNull(String::capitalized)
            .joinToString("")
            .decapitalized()
    }

    /**
     * It resolves the schema for the given API operation. If multiple content medias are found, then it will
     * resolve to the schema reference of the first media type.
     */
    fun RequestBody.toBodyRequestSchema(): List<OpenApiSchema> = listOfNotNull(this.getPrimaryContentMediaType()?.value?.schema)

    fun mergeParameters(
        path: List<Parameter>,
        operation: List<Parameter>,
    ): List<Parameter> = path.filter { pp -> !operation.any { op -> pp.name == op.name && pp.`in` == op.`in` } } + operation

    fun Operation.toKdoc(parameters: List<IncomingParameter>): CodeBlock {
        val kdoc = CodeBlock.builder().add("%L", "${this.summary.orEmpty()}\n${this.description.orEmpty()}\n")

        parameters.forEach {
            kdoc.add("@param %L %L\n", it.name.toKCodeName(), it.kdocDescription())
        }

        return kdoc.build()
    }

    fun IncomingParameter.kdocDescription(trimIndent: Boolean = false): String {
        val description = if (trimIndent) description?.trimIndent().orEmpty() else description.orEmpty()
        return if (this is RequestParameter && isDeprecated) "Deprecated. $description".trimEnd() else description
    }

    fun OpenApiSchema.toKDoc(): CodeBlock? =
        this.description
            ?.takeIf(String::isNotEmpty)
            ?.let { description ->
                CodeBlock.builder().add("%L", "$description\n")
            }?.build()

    fun TypeSpec.Builder.primaryPropertiesConstructor(vararg properties: PropertySpec): TypeSpec.Builder {
        val propertySpecs = properties.map { it.toBuilder().initializer(it.name).build() }
        val parameters = propertySpecs.map { ParameterSpec.builder(it.name, it.type).build() }
        val constructor = FunSpec.constructorBuilder().addParameters(parameters).build()
        return this.primaryConstructor(constructor).addProperties(propertySpecs)
    }

    fun <T> FunSpec.Builder.addOptionalParameter(
        parameterSpec: ParameterSpec,
        input: T,
        predicate: Predicate<T>,
    ) = apply {
        if (predicate.test(input)) {
            this.addParameter(parameterSpec)
        }
    }

    /**
     * Resolves the function name for [op]'s operationId, applying the global
     * `--operation-id-transform` regex replacement when configured.
     * Returns null when the operation has no operationId.
     */
    fun functionNameFromOperation(op: Operation): String? {
        val operationId = op.operationId ?: return null
        val transformed =
            MutableSettings.operationIdTransform?.let { (regex, replacement) ->
                operationId.replace(regex, replacement)
            } ?: operationId
        return transformed.camelCase() + op.requestFunctionSuffix
    }

    fun functionName(
        op: Operation,
        resource: String,
        verb: String,
    ) = functionNameFromOperation(op) ?: ("$verb $resource".toKCodeName() + op.requestFunctionSuffix)

    fun OpenApiSchema.toVarName() = this.name?.toKCodeName() ?: this.toClassName().simpleName.toKCodeName()

    private fun OpenApiSchema.toClassName() = KotlinTypeInfo.from(this).modelKClass.asTypeName()

    fun String.toClassName(basePackage: String) = ClassName(packageName = basePackage, this)

    fun RequestBody.getPrimaryContentMediaType(): Map.Entry<String, MediaType>? = this.contentMediaTypes.entries.firstOrNull()

    fun Response.getPrimaryContentMediaType(): Map.Entry<String, MediaType>? = this.contentMediaTypes.entries.firstOrNull()

    fun Response.hasMultipleContentMediaTypes(): Boolean = this.contentMediaTypes.entries.size > 1

    fun Operation.firstResponse(): Response? = this.getBodyResponses().firstOrNull()

    fun Operation.getPrimaryContentMediaType(): Map.Entry<String, MediaType>? {
        val responses = getBodySuccessResponses().ifEmpty { getBodyResponses() }
        return responses.map { response -> response.getPrimaryContentMediaType() }.firstOrNull()
    }

    fun Operation.getPrimaryContentMediaTypeKey(): String? = this.firstResponse()?.getPrimaryContentMediaType()?.key

    fun Operation.hasMultipleContentMediaTypes(): Boolean? = this.firstResponse()?.hasMultipleContentMediaTypes()

    fun Operation.hasAnySuccessResponseSchemas(): Boolean = getBodySuccessResponses().isNotEmpty()

    fun Operation.hasOptionalSuccessResponseBody(): Boolean =
        hasAnySuccessResponseSchemas() && this.responses["204"]?.hasContentMediaTypes() == false

    fun Operation.hasMultipleSuccessResponseSchemas(): Boolean =
        getBodySuccessResponses()
            .flatMap { it.contentMediaTypes.values }
            .map { it.schema.name }
            .distinct()
            .size > 1

    fun Operation.hasOnlyJsonSuccessResponses(): Boolean =
        getBodySuccessResponses()
            .flatMap { it.contentMediaTypes.keys }
            .all { it.contains("json", ignoreCase = true) }

    fun Operation.getSuccessResponseSchemasByMediaType(): Map<String, OpenApiSchema> =
        getBodySuccessResponses()
            .flatMap { it.contentMediaTypes.entries }
            .groupBy({ it.key }, { it.value.schema })
            .mapNotNull { (mediaType, schemas) ->
                if (schemas.distinct().size == 1) {
                    mediaType to schemas.first()
                } else {
                    logger.warning(
                        "Media type $mediaType maps to different schemas across this operation's success responses " +
                            "(first seen at ${schemas.first().jsonPathFromRoot}); skipping its typed response function.",
                    )
                    null
                }
            }.toMap()

    fun Operation.getPathParams(): List<Parameter> = this.filterParams("path")

    fun Operation.getQueryParams(): List<Parameter> = this.filterParams("query")

    fun Operation.getHeaderParams(): List<Parameter> = this.filterParams("header")

    fun Operation.getCookieParams(): List<Parameter> = this.filterParams("cookie")

    private fun Operation.getBodyResponses(): List<Response> =
        this.responses
            .filter { it.key != "default" }
            .values
            .filter(Response::hasContentMediaTypes)

    fun Operation.getBodySuccessResponses(): List<Response> =
        getSuccessResponses()
            .values
            .filter(Response::hasContentMediaTypes)

    private fun Operation.getSuccessResponses(): Map<String, Response> =
        this.responses.filter { it.key.toIntOrNull()?.let { status -> status in 200..399 } ?: false }

    private fun Operation.filterParams(paramType: String): List<Parameter> = this.parameters.filter { it.`in` == paramType }

    /**
     * Returns a list of IncomingParameters, ordering logic should be
     * encapsulated here to ensure the order of parameters align between
     * services and controllers
     */
    fun Operation.toIncomingParameters(
        basePackage: String,
        pathParameters: List<Parameter>,
        extraParameters: List<IncomingParameter>,
        validationAnnotations: ValidationAnnotations? = null,
    ): List<IncomingParameter> {
        val requestSettings = PropertyInfo.httpSettings(KotlinTypeInfo.requestDirection())
        val bodies =
            if (hasMultipartRequestBody()) {
                // For multipart requests, create individual parameters for each part
                requestBody.getMultipartSchema()?.let { multipartSchema ->
                    multipartSchema.properties.filterNot { (_, schema) -> requestSettings.excludes(schema) }.map { (partName, partSchema) ->
                        val isBinaryFile =
                            (partSchema.format == "binary" && partSchema.type == "string") ||
                                (
                                    partSchema.type == "array" &&
                                        partSchema.itemsSchema.format == "binary" &&
                                        partSchema.itemsSchema.type == "string"
                                )
                        val partTypeInfo = KotlinTypeInfo.fromRequest(partSchema)
                        val type =
                            toModelType(
                                basePackage,
                                partTypeInfo,
                                !multipartSchema.requiredFields.contains(partName),
                                validationAnnotations,
                                partSchema,
                            )
                        val contentType =
                            when {
                                isBinaryFile -> "application/octet-stream"
                                partSchema.isSimpleType() -> "text/plain"
                                else -> "application/json"
                            }

                        MultipartParameter(
                            oasName = partName,
                            description = partSchema.description,
                            type = type,
                            typeInfo = partTypeInfo,
                            schema = partSchema,
                            partName = partName,
                            isBinaryFile = isBinaryFile,
                            contentType = contentType,
                            isRequired = !type.isNullable,
                        )
                    } ?: emptyList()
                } ?: emptyList()
            } else {
                // Regular body parameters (non-multipart)
                requestBody.contentMediaTypes.values
                    .map {
                        val bodyTypeInfo = KotlinTypeInfo.fromRequest(it.schema)
                        BodyParameter(
                            oasName =
                                it.schema
                                    .safeName()
                                    .toKotlinParameterName()
                                    .ifEmpty { it.schema.toVarName() },
                            description = requestBody.description,
                            type =
                                toModelType(
                                    basePackage,
                                    bodyTypeInfo,
                                    validationAnnotations = validationAnnotations,
                                    schema = it.schema,
                                ),
                            typeInfo = bodyTypeInfo,
                            schema = it.schema,
                            isRequired = requestBody.isRequired,
                        )
                    }.distinctBy {
                        it.schema
                            .safeName()
                            .toKotlinParameterName()
                            .ifEmpty { it.schema.toVarName() }
                    }.reduceOrNull { acc, bodyParam ->
                        BodyParameter(
                            oasName = "body",
                            description = acc.description,
                            type = acc.type,
                            typeInfo = acc.typeInfo,
                            schema = acc.schema,
                            isRequired = acc.isRequired && bodyParam.isRequired,
                        )
                    }?.let { listOf(it) } ?: emptyList()
            }

        val parameters =
            mergeParameters(pathParameters, parameters)
                .map {
                    RequestParameter(
                        it.name,
                        it.description,
                        toModelType(
                            basePackage,
                            KotlinTypeInfo.fromRequestParameterSchema(it.schema, ""),
                            isNullable(it),
                            validationAnnotations,
                            it.schema,
                        ),
                        it,
                    )
                }.sortedBy { it.type.isNullable }

        return detectAndAvoidNameClashes(bodies + parameters + extraParameters)
    }

    private fun List<IncomingParameter>.hasNameClashes(): Boolean = map { it.name }.toSet().size != size

    private fun detectAndAvoidNameClashes(parameters: List<IncomingParameter>): List<IncomingParameter> {
        if (!parameters.hasNameClashes()) {
            return parameters
        }

        return parameters.map { p ->
            when (p) {
                is MultipartParameter ->
                    MultipartParameter(
                        oasName = "multipart_${p.oasName}".toKotlinParameterName(),
                        description = p.description,
                        type = p.type,
                        typeInfo = p.typeInfo,
                        schema = p.schema,
                        partName = p.partName,
                        isBinaryFile = p.isBinaryFile,
                        contentType = p.contentType,
                        isRequired = p.isRequired,
                    )

                is BodyParameter ->
                    BodyParameter(
                        oasName = "body_${p.oasName}".toKotlinParameterName(),
                        description = p.description,
                        type = p.type,
                        typeInfo = p.typeInfo,
                        isRequired = p.isRequired,
                        schema = p.schema,
                    )

                is RequestParameter ->
                    RequestParameter(
                        oasName = "${p.parameterLocation}_${p.oasName}".toKotlinParameterName(),
                        description = p.description,
                        type = p.type,
                        isRequired = p.isRequired,
                        originalName = p.originalName,
                        parameterLocation = p.parameterLocation,
                        typeInfo = p.typeInfo,
                        minimum = p.minimum,
                        maximum = p.maximum,
                        minLength = p.minLength,
                        maxLength = p.maxLength,
                        pattern = p.pattern,
                        format = p.format,
                        minItems = p.minItems,
                        maxItems = p.maxItems,
                        explode = p.explode,
                        defaultValue = p.defaultValue,
                        isDeprecated = p.isDeprecated,
                    )
            }
        }
    }

    data class IncomingParametersByType(
        val pathParams: List<RequestParameter>,
        val queryParams: List<RequestParameter>,
        val headerParams: List<RequestParameter>,
        val cookieParams: List<RequestParameter>,
        val bodyParams: List<BodyParameter>,
    )

    fun List<IncomingParameter>.splitByType(): IncomingParametersByType {
        val requestParams = this.filterIsInstance<RequestParameter>()

        return IncomingParametersByType(
            pathParams = requestParams.filter { it.parameterLocation is PathParam },
            queryParams = requestParams.filter { it.parameterLocation is QueryParam },
            headerParams = requestParams.filter { it.parameterLocation is HeaderParam },
            cookieParams = requestParams.filter { it.parameterLocation is CookieParam },
            bodyParams = this.filterIsInstance<BodyParameter>(),
        )
    }

    private fun isNullable(parameter: Parameter): Boolean = !parameter.isRequired && parameter.schema.default == null

    /**
     * Converts a TypeSpec to an object by copying over all properties, functions, etc.
     */
    fun TypeSpec.toObjectTypeSpec(): TypeSpec {
        require(name != null) { "Name must be set to convert to object" }

        val objectBuilder =
            TypeSpec
                .objectBuilder(name!!)
                .addAnnotations(annotations)
                .addModifiers(modifiers)
                .superclass(superclass)
                .addProperties(propertySpecs)
                .addFunctions(funSpecs)
                .addKdoc(kdoc)

        for ((typeName, _) in superinterfaces) {
            objectBuilder.addSuperinterface(typeName)
        }

        if (initializerBlock.isNotEmpty()) {
            objectBuilder.addInitializerBlock(initializerBlock)
        }

        for (nestedType in typeSpecs) {
            objectBuilder.addType(nestedType)
        }

        return objectBuilder.build()
    }

    /**
     * Checks if the given RequestBody contains multipart/form-data content type
     */
    fun RequestBody.isMultipartFormData(): Boolean = this.contentMediaTypes.keys.any { it.startsWith("multipart/form-data") }

    /**
     * Gets the multipart/form-data schema from the RequestBody if it exists
     */
    fun RequestBody.getMultipartSchema(): OpenApiSchema? =
        this.contentMediaTypes.entries
            .find { it.key.startsWith("multipart/form-data") }
            ?.value
            ?.schema

    /**
     * Checks if the given Operation has a multipart/form-data request body
     */
    fun Operation.hasMultipartRequestBody(): Boolean = this.requestBody.isMultipartFormData()

    fun TypeName.isUnit(): Boolean = this == Unit::class.asTypeName()

    fun groupingStrategyFrom(options: Set<ControllerCodeGenOptionType>): GroupingStrategy =
        if (ControllerCodeGenOptionType.GROUP_BY_TAG in options) {
            GroupingStrategy.BY_FIRST_TAG
        } else {
            GroupingStrategy.BY_FIRST_PATH_SEGMENT
        }
}
