package examples.multipleRequestMediaTypes.controllers

import examples.multipleRequestMediaTypes.models.ArrayDetailsRequestItem
import examples.multipleRequestMediaTypes.models.CountRequest
import examples.multipleRequestMediaTypes.models.DifferentInlineRequestApplicationJson
import examples.multipleRequestMediaTypes.models.DifferentInlineRequestTextJson
import examples.multipleRequestMediaTypes.models.InlineDetailsRequest
import examples.multipleRequestMediaTypes.models.RequestsDetailsRequest
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.call
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.MissingRequestParameterException
import io.ktor.server.plugins.ParameterConversionException
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.contentType
import io.ktor.server.routing.post
import io.ktor.util.AttributeKey
import io.ktor.util.converters.ConversionService
import io.ktor.util.converters.DefaultConversionService
import io.ktor.util.reflect.typeInfo
import kotlin.Any
import kotlin.String
import kotlin.Suppress
import kotlin.Unit
import kotlin.collections.List
import kotlin.collections.Map

public interface AliasController {
    /**
     * Route is expected to respond with status 204.
     * Use [respond] to send the response.
     *
     * @param requestsDetailsRequest
     * @param call The Ktor application call
     */
    public suspend fun post(
        requestsDetailsRequest: RequestsDetailsRequest?,
        call: ApplicationCall,
    )

    public companion object {
        private val postMeta: OperationMetadata =
            OperationMetadata(
                operationId = null,
                path = "/alias",
                method = HttpMethod.Post,
                security = emptyList(),
                extensions = emptyMap(),
            )

        /**
         * Mounts all routes for the Alias resource
         *
         * - POST /alias
         */
        public fun Route.aliasRoutes(
            controller: AliasController,
            wrapRoute: Route.(OperationMetadata, Route.() -> Unit) -> Unit = { _, build -> build() },
        ) {
            wrapRoute(postMeta) {
                post("/alias") {
                    val requestsDetailsRequest = call.receive<RequestsDetailsRequest>()
                    controller.post(requestsDetailsRequest, call)
                }.attributes.put(OperationMetadataKey, postMeta)
            }
        }

        /**
         * Gets parameter value associated with this name or null if the name is not present.
         * Converting to type R using ConversionService.
         *
         * Throws:
         *   ParameterConversionException - when conversion from String to R fails
         */
        private inline fun <reified R : Any> Parameters.getTyped(
            name: String,
            conversionService: ConversionService = DefaultConversionService,
        ): R? {
            val values = getAll(name) ?: return null
            val typeInfo = typeInfo<R>()
            return try {
                @Suppress("UNCHECKED_CAST")
                conversionService.fromValues(values, typeInfo) as R
            } catch (cause: Exception) {
                throw ParameterConversionException(name, typeInfo.type.simpleName ?: typeInfo.type.toString(), cause)
            }
        }

        /**
         * Gets parameter value associated with this name or throws if the name is not present.
         * Converting to type R using ConversionService.
         *
         * Throws:
         *   MissingRequestParameterException - when parameter is missing
         *   ParameterConversionException - when conversion from String to R fails
         */
        private inline fun <reified R : Any> Parameters.getTypedOrFail(
            name: String,
            conversionService: ConversionService = DefaultConversionService,
        ): R {
            val values = getAll(name) ?: throw MissingRequestParameterException(name)
            val typeInfo = typeInfo<R>()
            return try {
                @Suppress("UNCHECKED_CAST")
                conversionService.fromValues(values, typeInfo) as R
            } catch (cause: Exception) {
                throw ParameterConversionException(name, typeInfo.type.simpleName ?: typeInfo.type.toString(), cause)
            }
        }

        /**
         * Gets first value from the list of values associated with a name.
         *
         * Throws:
         *   BadRequestException - when the name is not present
         */
        private fun Headers.getOrFail(name: String): String = this[name] ?: throw BadRequestException("Header " + name + " is required")
    }
}

public interface DistinctController {
    /**
     * Route is expected to respond with status 204.
     * Use [respond] to send the response.
     *
     * @param requestsDetailsRequest
     * @param session
     * @param call The Ktor application call
     */
    public suspend fun createDetails(
        session: String?,
        requestsDetailsRequest: RequestsDetailsRequest,
        call: ApplicationCall,
    )

    /**
     * Route is expected to respond with status 204.
     * Use [respond] to send the response.
     *
     * @param countRequest
     * @param session
     * @param call The Ktor application call
     */
    public suspend fun createDetailsTextJson(
        session: String?,
        countRequest: CountRequest,
        call: ApplicationCall,
    )

    public companion object {
        private val createDetailsMeta: OperationMetadata =
            OperationMetadata(
                operationId = "createDetails",
                path = "/distinct",
                method = HttpMethod.Post,
                security = emptyList(),
                extensions = emptyMap(),
            )

        private val createDetailsTextJsonMeta: OperationMetadata =
            OperationMetadata(
                operationId = "createDetails",
                path = "/distinct",
                method = HttpMethod.Post,
                security = emptyList(),
                extensions = emptyMap(),
            )

        /**
         * Mounts all routes for the Distinct resource
         *
         * - POST /distinct
         * - POST /distinct
         */
        public fun Route.distinctRoutes(
            controller: DistinctController,
            wrapRoute: Route.(OperationMetadata, Route.() -> Unit) -> Unit = { _, build -> build() },
        ) {
            wrapRoute(createDetailsMeta) {
                contentType(ContentType.parse("application/json")) {
                    post("/distinct") {
                        val session = call.request.cookies["session"]
                        val requestsDetailsRequest = call.receive<RequestsDetailsRequest>()
                        controller.createDetails(session, requestsDetailsRequest, call)
                    }.attributes.put(OperationMetadataKey, createDetailsMeta)
                }
            }
            wrapRoute(createDetailsTextJsonMeta) {
                contentType(ContentType.parse("text/json")) {
                    post("/distinct") {
                        val session = call.request.cookies["session"]
                        val countRequest = call.receive<CountRequest>()
                        controller.createDetailsTextJson(session, countRequest, call)
                    }.attributes.put(OperationMetadataKey, createDetailsTextJsonMeta)
                }
            }
        }

        /**
         * Gets parameter value associated with this name or null if the name is not present.
         * Converting to type R using ConversionService.
         *
         * Throws:
         *   ParameterConversionException - when conversion from String to R fails
         */
        private inline fun <reified R : Any> Parameters.getTyped(
            name: String,
            conversionService: ConversionService = DefaultConversionService,
        ): R? {
            val values = getAll(name) ?: return null
            val typeInfo = typeInfo<R>()
            return try {
                @Suppress("UNCHECKED_CAST")
                conversionService.fromValues(values, typeInfo) as R
            } catch (cause: Exception) {
                throw ParameterConversionException(name, typeInfo.type.simpleName ?: typeInfo.type.toString(), cause)
            }
        }

        /**
         * Gets parameter value associated with this name or throws if the name is not present.
         * Converting to type R using ConversionService.
         *
         * Throws:
         *   MissingRequestParameterException - when parameter is missing
         *   ParameterConversionException - when conversion from String to R fails
         */
        private inline fun <reified R : Any> Parameters.getTypedOrFail(
            name: String,
            conversionService: ConversionService = DefaultConversionService,
        ): R {
            val values = getAll(name) ?: throw MissingRequestParameterException(name)
            val typeInfo = typeInfo<R>()
            return try {
                @Suppress("UNCHECKED_CAST")
                conversionService.fromValues(values, typeInfo) as R
            } catch (cause: Exception) {
                throw ParameterConversionException(name, typeInfo.type.simpleName ?: typeInfo.type.toString(), cause)
            }
        }

        /**
         * Gets first value from the list of values associated with a name.
         *
         * Throws:
         *   BadRequestException - when the name is not present
         */
        private fun Headers.getOrFail(name: String): String = this[name] ?: throw BadRequestException("Header " + name + " is required")
    }
}

public interface InlineController {
    /**
     * Route is expected to respond with status 204.
     * Use [respond] to send the response.
     *
     * @param body
     * @param call The Ktor application call
     */
    public suspend fun inlineDetails(
        body: InlineDetailsRequest,
        call: ApplicationCall,
    )

    public companion object {
        private val inlineDetailsMeta: OperationMetadata =
            OperationMetadata(
                operationId = "inlineDetails",
                path = "/inline",
                method = HttpMethod.Post,
                security = emptyList(),
                extensions = emptyMap(),
            )

        /**
         * Mounts all routes for the Inline resource
         *
         * - POST /inline
         */
        public fun Route.inlineRoutes(
            controller: InlineController,
            wrapRoute: Route.(OperationMetadata, Route.() -> Unit) -> Unit = { _, build -> build() },
        ) {
            wrapRoute(inlineDetailsMeta) {
                post("/inline") {
                    val body = call.receive<InlineDetailsRequest>()
                    controller.inlineDetails(body, call)
                }.attributes.put(OperationMetadataKey, inlineDetailsMeta)
            }
        }

        /**
         * Gets parameter value associated with this name or null if the name is not present.
         * Converting to type R using ConversionService.
         *
         * Throws:
         *   ParameterConversionException - when conversion from String to R fails
         */
        private inline fun <reified R : Any> Parameters.getTyped(
            name: String,
            conversionService: ConversionService = DefaultConversionService,
        ): R? {
            val values = getAll(name) ?: return null
            val typeInfo = typeInfo<R>()
            return try {
                @Suppress("UNCHECKED_CAST")
                conversionService.fromValues(values, typeInfo) as R
            } catch (cause: Exception) {
                throw ParameterConversionException(name, typeInfo.type.simpleName ?: typeInfo.type.toString(), cause)
            }
        }

        /**
         * Gets parameter value associated with this name or throws if the name is not present.
         * Converting to type R using ConversionService.
         *
         * Throws:
         *   MissingRequestParameterException - when parameter is missing
         *   ParameterConversionException - when conversion from String to R fails
         */
        private inline fun <reified R : Any> Parameters.getTypedOrFail(
            name: String,
            conversionService: ConversionService = DefaultConversionService,
        ): R {
            val values = getAll(name) ?: throw MissingRequestParameterException(name)
            val typeInfo = typeInfo<R>()
            return try {
                @Suppress("UNCHECKED_CAST")
                conversionService.fromValues(values, typeInfo) as R
            } catch (cause: Exception) {
                throw ParameterConversionException(name, typeInfo.type.simpleName ?: typeInfo.type.toString(), cause)
            }
        }

        /**
         * Gets first value from the list of values associated with a name.
         *
         * Throws:
         *   BadRequestException - when the name is not present
         */
        private fun Headers.getOrFail(name: String): String = this[name] ?: throw BadRequestException("Header " + name + " is required")
    }
}

public interface DifferentInlineController {
    /**
     * Route is expected to respond with status 204.
     * Use [respond] to send the response.
     *
     * @param requestBody
     * @param call The Ktor application call
     */
    public suspend fun differentInline(
        requestBody: DifferentInlineRequestApplicationJson,
        call: ApplicationCall,
    )

    /**
     * Route is expected to respond with status 204.
     * Use [respond] to send the response.
     *
     * @param textJson
     * @param call The Ktor application call
     */
    public suspend fun differentInlineTextJson(
        textJson: DifferentInlineRequestTextJson,
        call: ApplicationCall,
    )

    public companion object {
        private val differentInlineMeta: OperationMetadata =
            OperationMetadata(
                operationId = "differentInline",
                path = "/different-inline",
                method = HttpMethod.Post,
                security = emptyList(),
                extensions = emptyMap(),
            )

        private val differentInlineTextJsonMeta: OperationMetadata =
            OperationMetadata(
                operationId = "differentInline",
                path = "/different-inline",
                method = HttpMethod.Post,
                security = emptyList(),
                extensions = emptyMap(),
            )

        /**
         * Mounts all routes for the DifferentInline resource
         *
         * - POST /different-inline
         * - POST /different-inline
         */
        public fun Route.differentInlineRoutes(
            controller: DifferentInlineController,
            wrapRoute: Route.(OperationMetadata, Route.() -> Unit) -> Unit = { _, build -> build() },
        ) {
            wrapRoute(differentInlineMeta) {
                contentType(ContentType.parse("application/json")) {
                    post("/different-inline") {
                        val requestBody = call.receive<DifferentInlineRequestApplicationJson>()
                        controller.differentInline(requestBody, call)
                    }.attributes.put(OperationMetadataKey, differentInlineMeta)
                }
            }
            wrapRoute(differentInlineTextJsonMeta) {
                contentType(ContentType.parse("text/json")) {
                    post("/different-inline") {
                        val textJson = call.receive<DifferentInlineRequestTextJson>()
                        controller.differentInlineTextJson(textJson, call)
                    }.attributes.put(OperationMetadataKey, differentInlineTextJsonMeta)
                }
            }
        }

        /**
         * Gets parameter value associated with this name or null if the name is not present.
         * Converting to type R using ConversionService.
         *
         * Throws:
         *   ParameterConversionException - when conversion from String to R fails
         */
        private inline fun <reified R : Any> Parameters.getTyped(
            name: String,
            conversionService: ConversionService = DefaultConversionService,
        ): R? {
            val values = getAll(name) ?: return null
            val typeInfo = typeInfo<R>()
            return try {
                @Suppress("UNCHECKED_CAST")
                conversionService.fromValues(values, typeInfo) as R
            } catch (cause: Exception) {
                throw ParameterConversionException(name, typeInfo.type.simpleName ?: typeInfo.type.toString(), cause)
            }
        }

        /**
         * Gets parameter value associated with this name or throws if the name is not present.
         * Converting to type R using ConversionService.
         *
         * Throws:
         *   MissingRequestParameterException - when parameter is missing
         *   ParameterConversionException - when conversion from String to R fails
         */
        private inline fun <reified R : Any> Parameters.getTypedOrFail(
            name: String,
            conversionService: ConversionService = DefaultConversionService,
        ): R {
            val values = getAll(name) ?: throw MissingRequestParameterException(name)
            val typeInfo = typeInfo<R>()
            return try {
                @Suppress("UNCHECKED_CAST")
                conversionService.fromValues(values, typeInfo) as R
            } catch (cause: Exception) {
                throw ParameterConversionException(name, typeInfo.type.simpleName ?: typeInfo.type.toString(), cause)
            }
        }

        /**
         * Gets first value from the list of values associated with a name.
         *
         * Throws:
         *   BadRequestException - when the name is not present
         */
        private fun Headers.getOrFail(name: String): String = this[name] ?: throw BadRequestException("Header " + name + " is required")
    }
}

public interface ArraysController {
    /**
     * Route is expected to respond with status 204.
     * Use [respond] to send the response.
     *
     * @param body
     * @param call The Ktor application call
     */
    public suspend fun arrayDetails(
        body: List<ArrayDetailsRequestItem>,
        call: ApplicationCall,
    )

    public companion object {
        private val arrayDetailsMeta: OperationMetadata =
            OperationMetadata(
                operationId = "arrayDetails",
                path = "/arrays",
                method = HttpMethod.Post,
                security = emptyList(),
                extensions = emptyMap(),
            )

        /**
         * Mounts all routes for the Arrays resource
         *
         * - POST /arrays
         */
        public fun Route.arraysRoutes(
            controller: ArraysController,
            wrapRoute: Route.(OperationMetadata, Route.() -> Unit) -> Unit = { _, build -> build() },
        ) {
            wrapRoute(arrayDetailsMeta) {
                post("/arrays") {
                    val body = call.receive<List<ArrayDetailsRequestItem>>()
                    controller.arrayDetails(body, call)
                }.attributes.put(OperationMetadataKey, arrayDetailsMeta)
            }
        }

        /**
         * Gets parameter value associated with this name or null if the name is not present.
         * Converting to type R using ConversionService.
         *
         * Throws:
         *   ParameterConversionException - when conversion from String to R fails
         */
        private inline fun <reified R : Any> Parameters.getTyped(
            name: String,
            conversionService: ConversionService = DefaultConversionService,
        ): R? {
            val values = getAll(name) ?: return null
            val typeInfo = typeInfo<R>()
            return try {
                @Suppress("UNCHECKED_CAST")
                conversionService.fromValues(values, typeInfo) as R
            } catch (cause: Exception) {
                throw ParameterConversionException(name, typeInfo.type.simpleName ?: typeInfo.type.toString(), cause)
            }
        }

        /**
         * Gets parameter value associated with this name or throws if the name is not present.
         * Converting to type R using ConversionService.
         *
         * Throws:
         *   MissingRequestParameterException - when parameter is missing
         *   ParameterConversionException - when conversion from String to R fails
         */
        private inline fun <reified R : Any> Parameters.getTypedOrFail(
            name: String,
            conversionService: ConversionService = DefaultConversionService,
        ): R {
            val values = getAll(name) ?: throw MissingRequestParameterException(name)
            val typeInfo = typeInfo<R>()
            return try {
                @Suppress("UNCHECKED_CAST")
                conversionService.fromValues(values, typeInfo) as R
            } catch (cause: Exception) {
                throw ParameterConversionException(name, typeInfo.type.simpleName ?: typeInfo.type.toString(), cause)
            }
        }

        /**
         * Gets first value from the list of values associated with a name.
         *
         * Throws:
         *   BadRequestException - when the name is not present
         */
        private fun Headers.getOrFail(name: String): String = this[name] ?: throw BadRequestException("Header " + name + " is required")
    }
}

public interface ComponentController {
    /**
     * Route is expected to respond with status 204.
     * Use [respond] to send the response.
     *
     * @param requestsDetailsRequest
     * @param call The Ktor application call
     */
    public suspend fun componentDetails(
        requestsDetailsRequest: RequestsDetailsRequest,
        call: ApplicationCall,
    )

    public companion object {
        private val componentDetailsMeta: OperationMetadata =
            OperationMetadata(
                operationId = "componentDetails",
                path = "/component",
                method = HttpMethod.Post,
                security = emptyList(),
                extensions = emptyMap(),
            )

        /**
         * Mounts all routes for the Component resource
         *
         * - POST /component
         */
        public fun Route.componentRoutes(
            controller: ComponentController,
            wrapRoute: Route.(OperationMetadata, Route.() -> Unit) -> Unit = { _, build -> build() },
        ) {
            wrapRoute(componentDetailsMeta) {
                post("/component") {
                    val requestsDetailsRequest = call.receive<RequestsDetailsRequest>()
                    controller.componentDetails(requestsDetailsRequest, call)
                }.attributes.put(OperationMetadataKey, componentDetailsMeta)
            }
        }

        /**
         * Gets parameter value associated with this name or null if the name is not present.
         * Converting to type R using ConversionService.
         *
         * Throws:
         *   ParameterConversionException - when conversion from String to R fails
         */
        private inline fun <reified R : Any> Parameters.getTyped(
            name: String,
            conversionService: ConversionService = DefaultConversionService,
        ): R? {
            val values = getAll(name) ?: return null
            val typeInfo = typeInfo<R>()
            return try {
                @Suppress("UNCHECKED_CAST")
                conversionService.fromValues(values, typeInfo) as R
            } catch (cause: Exception) {
                throw ParameterConversionException(name, typeInfo.type.simpleName ?: typeInfo.type.toString(), cause)
            }
        }

        /**
         * Gets parameter value associated with this name or throws if the name is not present.
         * Converting to type R using ConversionService.
         *
         * Throws:
         *   MissingRequestParameterException - when parameter is missing
         *   ParameterConversionException - when conversion from String to R fails
         */
        private inline fun <reified R : Any> Parameters.getTypedOrFail(
            name: String,
            conversionService: ConversionService = DefaultConversionService,
        ): R {
            val values = getAll(name) ?: throw MissingRequestParameterException(name)
            val typeInfo = typeInfo<R>()
            return try {
                @Suppress("UNCHECKED_CAST")
                conversionService.fromValues(values, typeInfo) as R
            } catch (cause: Exception) {
                throw ParameterConversionException(name, typeInfo.type.simpleName ?: typeInfo.type.toString(), cause)
            }
        }

        /**
         * Gets first value from the list of values associated with a name.
         *
         * Throws:
         *   BadRequestException - when the name is not present
         */
        private fun Headers.getOrFail(name: String): String = this[name] ?: throw BadRequestException("Header " + name + " is required")
    }
}

/**
 * Decorator for Ktor's ApplicationCall that provides type safe variants of the [respond] functions.
 *
 * It can be used as a drop-in replacement for [io.ktor.server.application.ApplicationCall].
 *
 * @param R The type of the response body
 */
public class TypedApplicationCall<R : Any>(
    private val applicationCall: ApplicationCall,
) : ApplicationCall by applicationCall {
    @Suppress("unused")
    public suspend inline fun <reified T : R> respondTyped(message: T) {
        respond(message)
    }

    @Suppress("unused")
    public suspend inline fun <reified T : R> respondTyped(
        status: HttpStatusCode,
        message: T,
    ) {
        respond(status, message)
    }
}

public data class OperationMetadata(
    public val operationId: String?,
    public val path: String,
    public val method: HttpMethod,
    public val security: List<Map<String, List<String>>>,
    public val extensions: Map<String, Any?>,
)

public val OperationMetadataKey: AttributeKey<OperationMetadata> =
    AttributeKey("OperationMetadata")
