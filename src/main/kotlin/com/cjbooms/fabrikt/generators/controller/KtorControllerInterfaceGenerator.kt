package com.cjbooms.fabrikt.generators.controller

import com.cjbooms.fabrikt.cli.ControllerCodeGenOptionType
import com.cjbooms.fabrikt.configurations.Packages
import com.cjbooms.fabrikt.generators.GeneratorUtils.addDeprecation
import com.cjbooms.fabrikt.generators.GeneratorUtils.groupingStrategyFrom
import com.cjbooms.fabrikt.generators.GeneratorUtils.isUnit
import com.cjbooms.fabrikt.generators.GeneratorUtils.kdocDescription
import com.cjbooms.fabrikt.generators.GeneratorUtils.splitByType
import com.cjbooms.fabrikt.generators.GeneratorUtils.toIncomingParameters
import com.cjbooms.fabrikt.generators.GeneratorUtils.toKCodeName
import com.cjbooms.fabrikt.generators.controller.ControllerGeneratorUtils.SecuritySupport
import com.cjbooms.fabrikt.generators.controller.ControllerGeneratorUtils.securitySupport
import com.cjbooms.fabrikt.generators.controller.ControllerGeneratorUtils.toSuccessResponseType
import com.cjbooms.fabrikt.model.ControllerLibraryType
import com.cjbooms.fabrikt.model.ControllerType
import com.cjbooms.fabrikt.model.IncomingParameter
import com.cjbooms.fabrikt.model.KotlinTypeInfo
import com.cjbooms.fabrikt.model.KotlinTypes
import com.cjbooms.fabrikt.model.OpenApiOperation
import com.cjbooms.fabrikt.model.OpenApiPath
import com.cjbooms.fabrikt.model.RequestParameter
import com.cjbooms.fabrikt.model.SourceApi
import com.cjbooms.fabrikt.util.FileUtils.addFileDisclaimer
import com.cjbooms.fabrikt.util.GroupingStrategy
import com.cjbooms.fabrikt.util.NormalisedString.camelCase
import com.cjbooms.fabrikt.util.SchemaParserExtensions.groupedPaths
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isSingleResource
import com.cjbooms.fabrikt.util.requestOperations
import com.cjbooms.fabrikt.util.toUpperCase
import com.squareup.kotlinpoet.ANY
import com.squareup.kotlinpoet.AnnotationSpec
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.LIST
import com.squareup.kotlinpoet.LambdaTypeName
import com.squareup.kotlinpoet.MAP
import com.squareup.kotlinpoet.MemberName
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.STAR
import com.squareup.kotlinpoet.STRING
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.TypeVariableName
import com.squareup.kotlinpoet.UNIT
import com.squareup.kotlinpoet.asTypeName
import java.util.logging.Logger
import kotlin.reflect.KClass

private const val TYPED_APPLICATION_CALL_CLASS_NAME = "TypedApplicationCall"
private const val OPERATION_METADATA_CLASS_NAME = "OperationMetadata"
private const val OPERATION_METADATA_KEY_NAME = "OperationMetadataKey"
private const val OPERATION_METADATA_PROPERTY_NAME = "operationMetadata"

/**
 * Generates controller interface and routing functions for Ktor.
 *
 * Ktor in its nature is very flexible and imposes very few constraints on how you structure your application. In order
 * to be able to generate code we however have to add structure.
 *
 * This generator creates a routing function (as an extension function on Ktor's Route class) which you use to mount
 * the route on your Ktor server. The route function handles basic parsing of parameters and delegates the actual
 * handling of the request to a controller interface which you implement.
 */
class KtorControllerInterfaceGenerator(
    private val packages: Packages,
    private val api: SourceApi,
    private val options: Set<ControllerCodeGenOptionType> = emptySet(),
) : ControllerInterfaceGenerator {
    private val groupingStrategy: GroupingStrategy
        get() = groupingStrategyFrom(options)

    private val includeWrapRoute: Boolean =
        run {
            val requested = ControllerCodeGenOptionType.KTOR_WRAP_ROUTE_ON in options
            when {
                requested && ControllerCodeGenOptionType.KTOR_WRAP_ROUTE_OFF in options -> {
                    logger.warning(
                        "Both Ktor wrapRoute options are set; using KTOR_WRAP_ROUTE_OFF. Remove it to select KTOR_WRAP_ROUTE_ON.",
                    )
                    false
                }
                requested && ControllerCodeGenOptionType.AUTHENTICATION in options -> {
                    logger.warning(
                        "Both AUTHENTICATION and KTOR_WRAP_ROUTE_ON are set; using AUTHENTICATION. Remove AUTHENTICATION to select KTOR_WRAP_ROUTE_ON.",
                    )
                    false
                }
                else -> requested
            }
        }

    private val includeOperationMetadata: Boolean =
        run {
            val requested = ControllerCodeGenOptionType.KTOR_OPERATION_METADATA_ON in options
            when {
                includeWrapRoute -> {
                    if (ControllerCodeGenOptionType.KTOR_OPERATION_METADATA_OFF in options) {
                        logger.warning(
                            "KTOR_WRAP_ROUTE_ON requires operation metadata; ignoring KTOR_OPERATION_METADATA_OFF. Remove KTOR_WRAP_ROUTE_ON to disable metadata.",
                        )
                    }
                    true
                }
                requested && ControllerCodeGenOptionType.KTOR_OPERATION_METADATA_OFF in options -> {
                    logger.warning(
                        "Both Ktor operation metadata options are set; using KTOR_OPERATION_METADATA_OFF. Remove it to select KTOR_OPERATION_METADATA_ON.",
                    )
                    false
                }
                else -> requested
            }
        }

    override fun generate(): KtorControllers {
        val routeClass = ClassName("io.ktor.server.routing", "Route")
        val metadataClassName = ClassName(packages.controllers, OPERATION_METADATA_CLASS_NAME)
        val wrapRouteType =
            LambdaTypeName.get(
                receiver = routeClass,
                parameters =
                    listOf(
                        ParameterSpec.unnamed(metadataClassName),
                        ParameterSpec.unnamed(
                            LambdaTypeName.get(
                                receiver = routeClass,
                                returnType = UNIT,
                            ),
                        ),
                    ),
                returnType = UNIT,
            )

        val controllerInterfaces =
            api.openApi3.groupedPaths(groupingStrategy).map { (resourceName, paths) ->
                val controllerBuilder = TypeSpec.interfaceBuilder(ControllerGeneratorUtils.controllerName(resourceName))

                val routeFunBuilder =
                    FunSpec
                        .builder("${resourceName.camelCase()}Routes")
                        .receiver(routeClass)
                        .addParameter(
                            "controller",
                            ClassName(packages.controllers, ControllerGeneratorUtils.controllerName(resourceName)),
                        ).apply {
                            if (includeWrapRoute) {
                                addParameter(
                                    ParameterSpec
                                        .builder("wrapRoute", wrapRouteType)
                                        .defaultValue("{ _, build -> build() }")
                                        .build(),
                                )
                            }
                        }.addKdoc("Mounts all routes for the $resourceName resource\n\n")

                val metadataProperties = mutableListOf<PropertySpec>()
                val usedMetadataNames = mutableSetOf<String>()

                paths.forEach { path ->
                    api
                        .requestOperations(path.value)
                        .filter { (verb, _) -> verb.toUpperCase() != "HEAD" }
                        .forEach { (verb, operation) ->
                            val methodName = getMethodName(operation, verb, path)
                            val metadataPropName =
                                if (includeOperationMetadata) {
                                    uniqueMetadataPropertyName(methodName, usedMetadataNames).also { propName ->
                                        metadataProperties += buildOperationMetadataProperty(propName, operation, verb, path)
                                    }
                                } else {
                                    null
                                }

                            // add route handler
                            val routeCode = buildRouteCode(operation, verb, path, metadataPropName)
                            if (includeWrapRoute) {
                                routeFunBuilder.beginControlFlow("wrapRoute(%L)", metadataPropName!!)
                            }
                            if (operation.hasDistinctRequestRepresentations) {
                                operation.requestBody.contentMediaTypes.keys.forEach { mediaType ->
                                    routeFunBuilder
                                        .beginControlFlow(
                                            "%M(%T.parse(%S))",
                                            MemberName("io.ktor.server.routing", "contentType"),
                                            ClassName("io.ktor.http", "ContentType"),
                                            mediaType,
                                        ).addCode(routeCode)
                                        .endControlFlow()
                                }
                            } else {
                                routeFunBuilder.addCode(routeCode)
                            }
                            if (includeWrapRoute) {
                                routeFunBuilder.endControlFlow()
                            }
                            val description = (operation.summary ?: operation.description).orEmpty().trimEnd()
                            routeFunBuilder.addKdoc(
                                "- %L %L%L\n",
                                verb.toUpperCase(),
                                path.key,
                                if (description.isEmpty()) "" else " $description",
                            )

                            // generate controller interface function
                            val controllerFun = buildControllerFun(operation, verb, path)

                            controllerBuilder.addFunction(controllerFun)
                        }
                }

                // add the companion object with the route functions
                controllerBuilder.addType(
                    TypeSpec
                        .companionObjectBuilder()
                        .addProperties(metadataProperties)
                        .addFunction(routeFunBuilder.build())
                        .addFunction(getTypedFun)
                        .addFunction(getTypedOrFailFun)
                        .addFunction(getOrFailFun)
                        .build(),
                )

                controllerBuilder.build()
            }

        return KtorControllers(
            controllerInterfaces.map { ControllerType(it, packages.base) }.toSet(),
        )
    }

    private fun uniqueMetadataPropertyName(
        methodName: String,
        usedNames: MutableSet<String>,
    ): String {
        val baseName = "${methodName}Meta"
        var candidate = baseName
        var suffix = 2
        while (!usedNames.add(candidate)) {
            candidate = "$baseName${suffix++}"
        }
        return candidate
    }

    /**
     * Builds the base controller function that takes in all parameters.
     */
    private fun buildControllerFun(
        operation: OpenApiOperation,
        verb: String,
        path: Map.Entry<String, OpenApiPath>,
    ): FunSpec {
        val methodName = getMethodName(operation, verb, path)
        val builder =
            FunSpec
                .builder(methodName)
                .addDeprecation(operation)
                .addModifiers(setOf(KModifier.SUSPEND, KModifier.ABSTRACT))

        val params = operation.toIncomingParameters(packages.base, path.value.parameters, emptyList())
        val (pathParams, queryParams, headerParams, cookieParams, bodyParams) = params.splitByType()

        (headerParams + cookieParams).forEach { param ->
            // TODO: Consider handling header parameter types. Currently everything is a string.
            if (param.isRequired) {
                builder.addParameter(ParameterSpec.builder(param.name, String::class).build())
            } else {
                builder.addParameter(
                    ParameterSpec.builder(param.name, String::class.asTypeName().copy(nullable = true)).build(),
                )
            }
        }

        (pathParams + queryParams).forEach { param ->
            if (param.isRequired) {
                builder.addParameter(param.toParameterSpecBuilder().build())
            } else {
                builder.addParameter(
                    ParameterSpec.builder(param.name, param.type.copy(nullable = true)).build(),
                )
            }
        }

        bodyParams.forEach { param ->
            builder.addParameter(param.toParameterSpecBuilder().build())
        }

        builder.addKdoc(buildControllerFunKdoc(operation, params))

        if (operation.toSuccessResponseType(packages.base).isUnit()) {
            builder.addParameter("call", ClassName("io.ktor.server.application", "ApplicationCall"))
        } else {
            builder.addParameter(
                "call",
                ClassName(packages.controllers, TYPED_APPLICATION_CALL_CLASS_NAME)
                    .parameterizedBy(operation.toSuccessResponseType(packages.base)),
            )
        }

        return builder.build()
    }

    /**
     * Builds the code that goes into the route function.
     */
    private fun buildRouteCode(
        operation: OpenApiOperation,
        verb: String,
        path: Map.Entry<String, OpenApiPath>,
        metadataPropName: String?,
    ): CodeBlock {
        val builder = CodeBlock.builder()

        val securityOption = operation.securitySupport(globalSecurity)

        val addAuth = securityOption.allowsAuthenticated && options.contains(ControllerCodeGenOptionType.AUTHENTICATION)
        if (addAuth) {
            val authNames =
                if (operation.hasSecurityRequirements()) {
                    operation.securityRequirements
                        .filter { it.requirements.isNotEmpty() }
                        .map { it.requirements.keys.first() }
                } else {
                    // Fall back to the global security requirements
                    listOf(
                        this.api.openApi3.securityRequirements
                            .first()
                            .requirements.keys
                            .first(),
                    )
                }.joinToString(", ") { "\"$it\"" }

            builder
                .addStatement(
                    "%M($authNames, optional = %L) {",
                    MemberName("io.ktor.server.auth", "authenticate"),
                    securityOption == SecuritySupport.AUTHENTICATION_OPTIONAL,
                ).indent()
        }

        val params = operation.toIncomingParameters(packages.base, path.value.parameters, emptyList())
        val (pathParams, queryParams, headerParams, cookieParams, bodyParams) = params.splitByType()

        val methodName = getMethodName(operation, verb, path)

        if (verb == "query") {
            builder
                .addStatement(
                    "%M(%S, %T(%S)) {",
                    MemberName("io.ktor.server.routing", "route"),
                    path.key,
                    ClassName("io.ktor.http", "HttpMethod"),
                    "QUERY",
                ).indent()
                .addStatement("handle {")
                .indent()
        } else {
            builder
                .addStatement(
                    "%M(%S) {",
                    MemberName("io.ktor.server.routing", verb),
                    path.key,
                ).indent()
        }

        pathParams.forEach { param ->
            val typeName = param.type.copy(nullable = false) // not nullable because we handle that in the queryParameters.get* below
            val queryMethodName = "getTypedOrFail"
            if (param.requiresKtorDataConversionPlugin()) {
                builder.addStatement(
                    "val ${param.name} = %M.parameters.%M<$typeName>(%S, call.application.%M)",
                    MemberName("io.ktor.server.application", "call"),
                    MemberName(packages.controllers, queryMethodName),
                    param.originalName,
                    MemberName("io.ktor.server.plugins.dataconversion", "conversionService"),
                )
            } else {
                builder.addStatement(
                    "val ${param.name} = %M.parameters.%M<$typeName>(%S)",
                    MemberName("io.ktor.server.application", "call"),
                    MemberName(packages.controllers, queryMethodName),
                    param.originalName,
                )
            }
        }

        headerParams.forEach { param ->
            if (param.isRequired) {
                builder.addStatement(
                    "val ${param.name} = %M.request.headers.getOrFail(%S)",
                    MemberName("io.ktor.server.application", "call"),
                    param.originalName,
                )
            } else {
                builder.addStatement(
                    "val ${param.name} = %M.request.headers[%S]",
                    MemberName("io.ktor.server.application", "call"),
                    param.originalName,
                )
            }
        }

        cookieParams.forEach { param ->
            if (param.isRequired) {
                builder.addStatement(
                    "val ${param.name} = %M.request.cookies[%S] ?: throw %M(%S)",
                    MemberName("io.ktor.server.application", "call"),
                    param.originalName,
                    MemberName("io.ktor.server.plugins", "MissingRequestParameterException"),
                    param.originalName,
                )
            } else {
                builder.addStatement(
                    "val ${param.name} = %M.request.cookies[%S]",
                    MemberName("io.ktor.server.application", "call"),
                    param.originalName,
                )
            }
        }

        queryParams.forEach { param ->
            val typeName = param.type.copy(nullable = false) // not nullable because we handle that in the queryParameters.get* below
            val queryMethodName = if (param.isRequired) "getTypedOrFail" else "getTyped"

            if (param.requiresKtorDataConversionPlugin()) {
                builder.addStatement(
                    "val ${param.name} = %M.request.queryParameters.%M<$typeName>(%S, call.application.%M)",
                    MemberName("io.ktor.server.application", "call"),
                    MemberName(packages.controllers, queryMethodName),
                    param.originalName,
                    MemberName("io.ktor.server.plugins.dataconversion", "conversionService"),
                )
            } else {
                builder.addStatement(
                    "val ${param.name} = %M.request.queryParameters.%M<$typeName>(%S)",
                    MemberName("io.ktor.server.application", "call"),
                    MemberName(packages.controllers, queryMethodName),
                    param.originalName,
                )
            }
        }

        bodyParams.forEach { param ->
            builder.addStatement(
                "val ${param.name} = %M.%M<%T>()",
                MemberName("io.ktor.server.application", "call"),
                MemberName("io.ktor.server.request", "receive"),
                param.type,
            )
        }

        val methodParameters =
            listOf(headerParams, cookieParams, pathParams, queryParams, bodyParams)
                .asSequence()
                .flatten()
                .map { it.name }
                .joinToString(", ")

        if (operation.toSuccessResponseType(packages.base).isUnit()) {
            builder.addStatement(
                "controller.%L(%L%M)",
                methodName,
                methodParameters.let { if (it.isNotEmpty()) "$it, " else "" },
                MemberName("io.ktor.server.application", "call"),
            )
        } else {
            builder.addStatement(
                "controller.%L(%L%T(%M))", // construct TypedApplicationCall
                methodName,
                methodParameters.let { if (it.isNotEmpty()) "$it, " else "" },
                ClassName(packages.controllers, TYPED_APPLICATION_CALL_CLASS_NAME),
                MemberName("io.ktor.server.application", "call"),
            )
        }

        if (verb == "query") {
            builder
                .unindent()
                .addStatement("}")
                .unindent()
        } else {
            builder.unindent()
        }

        if (metadataPropName != null) {
            builder.addStatement(
                "}.attributes.put(%M, %L)",
                MemberName(packages.controllers, OPERATION_METADATA_KEY_NAME),
                metadataPropName,
            )
        } else {
            builder.addStatement("}")
        }

        if (addAuth) {
            builder
                .unindent()
                .addStatement("}")
        }

        return builder.build()
    }

    private fun buildControllerFunKdoc(
        operation: OpenApiOperation,
        parameters: List<IncomingParameter>,
    ): CodeBlock {
        val kDoc = CodeBlock.builder()

        // add summary and description
        val methodDesc = listOf(operation.summary.orEmpty(), operation.description.orEmpty()).filter { it.isNotEmpty() }
        if (methodDesc.isNotEmpty()) {
            methodDesc.forEach { kDoc.add("%L\n", it) }
            kDoc.add("\n")
        }

        // document the response
        val toSuccessResponseType = operation.toSuccessResponseType(packages.base)
        if (toSuccessResponseType.isUnit()) {
            kDoc.add("Route is expected to respond with status ${operation.responses.keys.first()}.\n")
            kDoc.add("Use [%M] to send the response.\n\n", MemberName("io.ktor.server.response", "respond", isExtension = true))
        } else {
            kDoc.add(
                "Route is expected to respond with [%L].\nUse [%L] to send the response.\n\n",
                toSuccessResponseType.toString(),
                "${packages.controllers}.$TYPED_APPLICATION_CALL_CLASS_NAME.respondTyped",
            )
        }

        // document parameters
        parameters.forEach {
            kDoc.add("@param %L %L\n", it.name.toKCodeName(), it.kdocDescription(trimIndent = true)).build()
        }
        if (toSuccessResponseType.isUnit()) {
            kDoc.add("@param call The Ktor application call\n")
        } else {
            kDoc.add("@param call Decorated ApplicationCall with additional typed respond methods\n")
        }

        return kDoc.build()
    }

    override fun generateLibrary(): Collection<ControllerLibraryType> =
        if (includeOperationMetadata) {
            setOf(
                buildTypedApplicationCall(),
                buildOperationMetadata(),
            )
        } else {
            setOf(buildTypedApplicationCall())
        }

    private fun buildOperationMetadata(): ControllerLibraryType {
        val httpMethodClass = ClassName("io.ktor.http", "HttpMethod")
        val securityType = LIST.parameterizedBy(MAP.parameterizedBy(STRING, LIST.parameterizedBy(STRING)))
        val extensionsType = MAP.parameterizedBy(STRING, ANY.copy(nullable = true))
        val metadataClassName = ClassName(packages.controllers, OPERATION_METADATA_CLASS_NAME)

        val spec =
            TypeSpec
                .classBuilder(OPERATION_METADATA_CLASS_NAME)
                .addModifiers(KModifier.DATA)
                .primaryConstructor(
                    FunSpec
                        .constructorBuilder()
                        .addParameter("operationId", STRING.copy(nullable = true))
                        .addParameter("path", STRING)
                        .addParameter("method", httpMethodClass)
                        .addParameter("security", securityType)
                        .addParameter("extensions", extensionsType)
                        .build(),
                ).addProperty(
                    PropertySpec
                        .builder("operationId", STRING.copy(nullable = true))
                        .initializer("operationId")
                        .build(),
                ).addProperty(
                    PropertySpec
                        .builder("path", STRING)
                        .initializer("path")
                        .build(),
                ).addProperty(
                    PropertySpec
                        .builder("method", httpMethodClass)
                        .initializer("method")
                        .build(),
                ).addProperty(
                    PropertySpec
                        .builder("security", securityType)
                        .initializer("security")
                        .build(),
                ).addProperty(
                    PropertySpec
                        .builder("extensions", extensionsType)
                        .initializer("extensions")
                        .build(),
                ).build()

        val attributeKeyClass = ClassName("io.ktor.util", "AttributeKey")
        val keyProperty =
            PropertySpec
                .builder(OPERATION_METADATA_KEY_NAME, attributeKeyClass.parameterizedBy(metadataClassName))
                .initializer("\n%T(%S)", attributeKeyClass, OPERATION_METADATA_CLASS_NAME)
                .build()

        val applicationCallClass = ClassName("io.ktor.server.application", "ApplicationCall")
        val routingCallClass = ClassName("io.ktor.server.routing", "RoutingCall")
        val routingPipelineCallClass = ClassName("io.ktor.server.routing", "RoutingPipelineCall")
        val typedApplicationCallClass = ClassName(packages.controllers, TYPED_APPLICATION_CALL_CLASS_NAME).parameterizedBy(STAR)
        val operationMetadataProperty =
            PropertySpec
                .builder(OPERATION_METADATA_PROPERTY_NAME, metadataClassName.copy(nullable = true))
                .receiver(applicationCallClass)
                .getter(
                    FunSpec
                        .getterBuilder()
                        .addCode(
                            CodeBlock
                                .builder()
                                .beginControlFlow("return when (this)")
                                .addStatement(
                                    "is %T -> route.attributes.getOrNull(%L)",
                                    routingCallClass,
                                    OPERATION_METADATA_KEY_NAME,
                                ).addStatement(
                                    "is %T -> route.attributes.getOrNull(%L)",
                                    routingPipelineCallClass,
                                    OPERATION_METADATA_KEY_NAME,
                                ).addStatement(
                                    "is %T -> applicationCall.%L",
                                    typedApplicationCallClass,
                                    OPERATION_METADATA_PROPERTY_NAME,
                                ).addStatement("else -> null")
                                .endControlFlow()
                                .build(),
                        ).build(),
                ).build()

        return ControllerLibraryType(spec, packages.base, listOf(keyProperty, operationMetadataProperty))
    }

    private fun buildOperationMetadataProperty(
        name: String,
        operation: OpenApiOperation,
        verb: String,
        path: Map.Entry<String, OpenApiPath>,
    ): PropertySpec {
        val metadataClassName = ClassName(packages.controllers, OPERATION_METADATA_CLASS_NAME)
        val operationIdCode =
            operation.operationId?.let { CodeBlock.of("%S", it) } ?: CodeBlock.of("null")

        val initializer =
            CodeBlock
                .builder()
                .add("%T(\n", metadataClassName)
                .indent()
                .add("operationId = %L,\n", operationIdCode)
                .add("path = %S,\n", path.key)
                .add("method = %L,\n", httpMethodCode(verb))
                .add("security = %L,\n", securityCode(operation))
                .add("extensions = %L,\n", extensionsCode(operation.extensions))
                .unindent()
                .add(")")
                .build()

        return PropertySpec
            .builder(name, metadataClassName)
            .addModifiers(KModifier.PRIVATE)
            .initializer(initializer)
            .build()
    }

    private fun httpMethodCode(verb: String): CodeBlock {
        val httpMethodClass = ClassName("io.ktor.http", "HttpMethod")
        return when (verb.lowercase()) {
            "get" -> CodeBlock.of("%T.Get", httpMethodClass)
            "post" -> CodeBlock.of("%T.Post", httpMethodClass)
            "put" -> CodeBlock.of("%T.Put", httpMethodClass)
            "patch" -> CodeBlock.of("%T.Patch", httpMethodClass)
            "delete" -> CodeBlock.of("%T.Delete", httpMethodClass)
            "head" -> CodeBlock.of("%T.Head", httpMethodClass)
            "options" -> CodeBlock.of("%T.Options", httpMethodClass)
            else -> CodeBlock.of("%T(%S)", httpMethodClass, verb.toUpperCase())
        }
    }

    private fun securityCode(operation: OpenApiOperation): CodeBlock {
        val effective =
            if (operation.hasSecurityRequirements()) {
                operation.securityRequirements
            } else {
                api.openApi3.securityRequirements
            }
        if (effective.isEmpty()) return CodeBlock.of("emptyList()")

        val builder = CodeBlock.builder().add("listOf(")
        effective.forEachIndexed { index, requirement ->
            if (index > 0) builder.add(", ")
            val entries = requirement.requirements
            if (entries.isEmpty()) {
                builder.add("emptyMap()")
            } else {
                builder.add("mapOf(")
                entries.entries.forEachIndexed { entryIndex, (scheme, scopes) ->
                    if (entryIndex > 0) builder.add(", ")
                    builder.add("%S to ", scheme)
                    if (scopes.isEmpty()) {
                        builder.add("emptyList()")
                    } else {
                        builder.add("listOf(")
                        scopes.forEachIndexed { scopeIndex, scope ->
                            if (scopeIndex > 0) builder.add(", ")
                            builder.add("%S", scope)
                        }
                        builder.add(")")
                    }
                }
                builder.add(")")
            }
        }
        builder.add(")")
        return builder.build()
    }

    private fun extensionsCode(extensions: Map<String, Any?>): CodeBlock {
        if (extensions.isEmpty()) return CodeBlock.of("emptyMap()")
        val builder = CodeBlock.builder().add("mapOf(")
        extensions.entries.forEachIndexed { index, (key, value) ->
            if (index > 0) builder.add(", ")
            builder.add("%S to %L", key, extensionValueCode(value))
        }
        builder.add(")")
        return builder.build()
    }

    private fun extensionValueCode(value: Any?): CodeBlock =
        when (value) {
            null -> CodeBlock.of("null")
            is String -> CodeBlock.of("%S", value)
            is Boolean, is Int, is Double, is Short, is Byte -> CodeBlock.of("%L", value)
            is Long -> CodeBlock.of("%LL", value)
            is Float -> CodeBlock.of("%LF", value)
            is List<*> -> {
                if (value.isEmpty()) {
                    CodeBlock.of("emptyList<Any?>()")
                } else {
                    val builder = CodeBlock.builder().add("listOf(")
                    value.forEachIndexed { index, item ->
                        if (index > 0) builder.add(", ")
                        builder.add("%L", extensionValueCode(item))
                    }
                    builder.add(")")
                    builder.build()
                }
            }
            is Map<*, *> -> {
                if (value.isEmpty()) {
                    CodeBlock.of("emptyMap<String, Any?>()")
                } else {
                    val builder = CodeBlock.builder().add("mapOf(")
                    value.entries.forEachIndexed { index, (k, v) ->
                        if (index > 0) builder.add(", ")
                        builder.add("%S to %L", k.toString(), extensionValueCode(v))
                    }
                    builder.add(")")
                    builder.build()
                }
            }
            else -> CodeBlock.of("%S", value.toString())
        }

    /**
     * Builds a typed ApplicationCall that provides type safe variants of the respond functions.
     *
     * Implemented as a decorator for Ktor's ApplicationCall and can be used as a drop-in replacement.
     */
    private fun buildTypedApplicationCall(): ControllerLibraryType {
        val returnType = TypeVariableName("R", Any::class)

        val messageType =
            TypeVariableName("T", returnType)
                .copy(reified = true)

        val spec =
            TypeSpec
                .classBuilder(TYPED_APPLICATION_CALL_CLASS_NAME)
                .addTypeVariable(returnType)
                .addSuperinterface(ClassName("io.ktor.server.application", "ApplicationCall"), delegate = CodeBlock.of("applicationCall"))
                .primaryConstructor(
                    FunSpec
                        .constructorBuilder()
                        .addParameter("applicationCall", ClassName("io.ktor.server.application", "ApplicationCall"))
                        .build(),
                ).addProperty(
                    PropertySpec
                        .builder("applicationCall", ClassName("io.ktor.server.application", "ApplicationCall"))
                        .addModifiers(if (includeOperationMetadata) KModifier.INTERNAL else KModifier.PRIVATE)
                        .initializer("applicationCall")
                        .build(),
                ).addKdoc(
                    CodeBlock
                        .builder()
                        .add(
                            "Decorator for Ktor's ApplicationCall that provides type safe variants of the [%M] functions.\n\n",
                            MemberName("io.ktor.server.response", "respond", isExtension = true),
                        ).add(
                            "It can be used as a drop-in replacement for [%L].\n\n",
                            "io.ktor.server.application.ApplicationCall",
                        ).add("@param R The type of the response body\n\n")
                        .build(),
                ).addFunction(
                    FunSpec
                        .builder("respondTyped")
                        .addModifiers(KModifier.INLINE, KModifier.SUSPEND)
                        .addTypeVariable(messageType)
                        .addAnnotation(
                            AnnotationSpec
                                .builder(Suppress::class)
                                .addMember("%S", "unused")
                                .build(),
                        ).addParameter("message", messageType)
                        .addCode(
                            CodeBlock
                                .builder()
                                .addStatement(
                                    "%M(message)",
                                    MemberName("io.ktor.server.response", "respond", isExtension = true),
                                ).build(),
                        ).build(),
                ).addFunction(
                    FunSpec
                        .builder("respondTyped")
                        .addModifiers(KModifier.INLINE, KModifier.SUSPEND)
                        .addTypeVariable(messageType)
                        .addAnnotation(
                            AnnotationSpec
                                .builder(Suppress::class)
                                .addMember("%S", "unused")
                                .build(),
                        ).addParameter("status", ClassName("io.ktor.http", "HttpStatusCode"))
                        .addParameter("message", messageType)
                        .addCode(
                            CodeBlock
                                .builder()
                                .addStatement(
                                    "%M(status, message)",
                                    MemberName("io.ktor.server.response", "respond", isExtension = true),
                                ).build(),
                        ).build(),
                ).build()

        return ControllerLibraryType(spec, packages.base)
    }

    /**
     * Function for getting a typed query parameter
     *
     * Similar to Ktor's getOrFail but will not fail on missing parameter
     */
    private val getTypedFun =
        run {
            val returnType =
                TypeVariableName("R", Any::class)
                    .copy(nullable = true, reified = true)

            val conversionServiceParameter =
                ParameterSpec
                    .builder("conversionService", ClassName("io.ktor.util.converters", "ConversionService"))
                    .defaultValue("%T", ClassName("io.ktor.util.converters", "DefaultConversionService"))
                    .build()

            FunSpec
                .builder("getTyped")
                .addModifiers(KModifier.INLINE, KModifier.PRIVATE)
                .receiver(ClassName("io.ktor.http", "Parameters"))
                .addParameter("name", String::class)
                .addParameter(conversionServiceParameter)
                .addTypeVariable(returnType)
                .returns(returnType)
                .addCode(
                    """
                    val values = getAll(name) ?: return null
                    val typeInfo = %M<R>()
                    return try {
                        @Suppress("UNCHECKED_CAST")
                        conversionService.fromValues(values, typeInfo) as R
                    } catch (cause: Exception) {
                        throw %M(name, typeInfo.type.simpleName ?: typeInfo.type.toString(), cause)
                    }
                    """.trimIndent(),
                    MemberName("io.ktor.util.reflect", "typeInfo"),
                    MemberName("io.ktor.server.plugins", "ParameterConversionException"),
                ).addKdoc(
                    """
                    Gets parameter value associated with this name or null if the name is not present.
                    Converting to type R using ConversionService.
                    
                    Throws:
                      ParameterConversionException - when conversion from String to R fails
                    """.trimIndent(),
                ).build()
        }

    private val getTypedOrFailFun =
        run {
            val returnType =
                TypeVariableName("R", Any::class)
                    .copy(nullable = false, reified = true)

            val conversionServiceParameter =
                ParameterSpec
                    .builder("conversionService", ClassName("io.ktor.util.converters", "ConversionService"))
                    .defaultValue("%T", ClassName("io.ktor.util.converters", "DefaultConversionService"))
                    .build()

            FunSpec
                .builder("getTypedOrFail")
                .addModifiers(KModifier.INLINE, KModifier.PRIVATE)
                .receiver(ClassName("io.ktor.http", "Parameters"))
                .addParameter("name", String::class)
                .addParameter(conversionServiceParameter)
                .addTypeVariable(returnType)
                .returns(returnType)
                .addCode(
                    """
                    val values = getAll(name) ?: throw %M(name)
                    val typeInfo = %M<R>()
                    return try {
                        @Suppress("UNCHECKED_CAST")
                        conversionService.fromValues(values, typeInfo) as R
                    } catch (cause: Exception) {
                        throw %M(name, typeInfo.type.simpleName ?: typeInfo.type.toString(), cause)
                    }
                    """.trimIndent(),
                    MemberName("io.ktor.server.plugins", "MissingRequestParameterException"),
                    MemberName("io.ktor.util.reflect", "typeInfo"),
                    MemberName("io.ktor.server.plugins", "ParameterConversionException"),
                ).addKdoc(
                    """
                    Gets parameter value associated with this name or throws if the name is not present.
                    Converting to type R using ConversionService.
                    
                    Throws:
                      MissingRequestParameterException - when parameter is missing
                      ParameterConversionException - when conversion from String to R fails
                    """.trimIndent(),
                ).build()
        }

    /**
     * Function for getting typed header parameter
     */
    private val getOrFailFun =
        FunSpec
            .builder("getOrFail")
            .addModifiers(KModifier.PRIVATE)
            .receiver(ClassName("io.ktor.http", "Headers"))
            .returns(String::class)
            .addParameter("name", String::class)
            .addCode(
                """
                return this[name] ?: throw %M("Header " + name + " is required")
                """.trimIndent(),
                MemberName("io.ktor.server.plugins", "BadRequestException"),
            ).addKdoc(
                """
                Gets first value from the list of values associated with a name.
                
                Throws:
                  BadRequestException - when the name is not present
                """.trimIndent(),
            ).build()

    private fun getMethodName(
        operation: OpenApiOperation,
        verb: String,
        path: Map.Entry<String, OpenApiPath>,
    ) = ControllerGeneratorUtils.methodName(
        operation,
        verb,
        path.value.pathString.isSingleResource(),
    )

    private val globalSecurity =
        this.api.openApi3.securityRequirements
            .securitySupport()

    data class KtorControllers(
        val controllers: Set<ControllerType>,
    ) : KotlinTypes(controllers) {
        override val files: Collection<FileSpec> =
            super.files.map { fileSpec ->
                fileSpec
                    .toBuilder()
                    .addFileDisclaimer()
                    .build()
            }
    }

    companion object {
        private val logger = Logger.getGlobal()
    }
}

private fun TypeName.isUnit(): Boolean = this == Unit::class.asTypeName()

private fun RequestParameter.requiresKtorDataConversionPlugin(): Boolean =
    when (val type = this.typeInfo) {
        is KotlinTypeInfo.Array -> {
            !isPrimitiveType(type.parameterizedType.modelKClass)
        }

        else -> {
            !isPrimitiveType(this.typeInfo.modelKClass)
        }
    }

private fun isPrimitiveType(klass: KClass<*>): Boolean =
    when (klass) {
        Int::class,
        Float::class,
        Double::class,
        Long::class,
        Short::class,
        Char::class,
        Boolean::class,
        String::class,
        -> true
        else -> false
    }
