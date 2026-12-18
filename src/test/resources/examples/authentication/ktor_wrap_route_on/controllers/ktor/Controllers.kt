package examples.authentication.controllers

import io.ktor.http.Headers
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.call
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.MissingRequestParameterException
import io.ktor.server.plugins.ParameterConversionException
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingCall
import io.ktor.server.routing.RoutingPipelineCall
import io.ktor.server.routing.`get`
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

public interface RequiredController {
    /**
     * Route is expected to respond with status 200.
     * Use [respond] to send the response.
     *
     * @param testString
     * @param call The Ktor application call
     */
    public suspend fun testPath(
        testString: String,
        call: ApplicationCall,
    )

    public companion object {
        private val testPathMeta: OperationMetadata =
            OperationMetadata(
                operationId = "testPath",
                path = "/required",
                method = HttpMethod.Get,
                security = listOf(mapOf("BasicAuth" to emptyList()), mapOf("BearerAuth" to emptyList())),
                extensions = emptyMap(),
            )

        /**
         * Mounts all routes for the Required resource
         *
         * - GET /required
         */
        public fun Route.requiredRoutes(
            controller: RequiredController,
            wrapRoute: Route.(OperationMetadata, Route.() -> Unit) -> Unit = { _, build -> build() },
        ) {
            wrapRoute(testPathMeta) {
                `get`("/required") {
                    val testString = call.request.queryParameters.getTypedOrFail<kotlin.String>("testString")
                    controller.testPath(testString, call)
                }.attributes.put(OperationMetadataKey, testPathMeta)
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

public interface ProhibitedController {
    /**
     * Route is expected to respond with status 200.
     * Use [respond] to send the response.
     *
     * @param testString
     * @param call The Ktor application call
     */
    public suspend fun testPath(
        testString: String,
        call: ApplicationCall,
    )

    public companion object {
        private val testPathMeta: OperationMetadata =
            OperationMetadata(
                operationId = "testPath",
                path = "/prohibited",
                method = HttpMethod.Get,
                security = listOf(emptyMap()),
                extensions = emptyMap(),
            )

        /**
         * Mounts all routes for the Prohibited resource
         *
         * - GET /prohibited
         */
        public fun Route.prohibitedRoutes(
            controller: ProhibitedController,
            wrapRoute: Route.(OperationMetadata, Route.() -> Unit) -> Unit = { _, build -> build() },
        ) {
            wrapRoute(testPathMeta) {
                `get`("/prohibited") {
                    val testString = call.request.queryParameters.getTypedOrFail<kotlin.String>("testString")
                    controller.testPath(testString, call)
                }.attributes.put(OperationMetadataKey, testPathMeta)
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

public interface OptionalController {
    /**
     * Route is expected to respond with status 200.
     * Use [respond] to send the response.
     *
     * @param testString
     * @param call The Ktor application call
     */
    public suspend fun testPath(
        testString: String,
        call: ApplicationCall,
    )

    public companion object {
        private val testPathMeta: OperationMetadata =
            OperationMetadata(
                operationId = "testPath",
                path = "/optional",
                method = HttpMethod.Get,
                security = listOf(mapOf("BasicAuth" to emptyList()), emptyMap()),
                extensions = emptyMap(),
            )

        /**
         * Mounts all routes for the Optional resource
         *
         * - GET /optional
         */
        public fun Route.optionalRoutes(
            controller: OptionalController,
            wrapRoute: Route.(OperationMetadata, Route.() -> Unit) -> Unit = { _, build -> build() },
        ) {
            wrapRoute(testPathMeta) {
                `get`("/optional") {
                    val testString = call.request.queryParameters.getTypedOrFail<kotlin.String>("testString")
                    controller.testPath(testString, call)
                }.attributes.put(OperationMetadataKey, testPathMeta)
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

public interface NoneController {
    /**
     * Route is expected to respond with status 200.
     * Use [respond] to send the response.
     *
     * @param testString
     * @param call The Ktor application call
     */
    public suspend fun testPath(
        testString: String,
        call: ApplicationCall,
    )

    public companion object {
        private val testPathMeta: OperationMetadata =
            OperationMetadata(
                operationId = "testPath",
                path = "/none",
                method = HttpMethod.Get,
                security = emptyList(),
                extensions = emptyMap(),
            )

        /**
         * Mounts all routes for the None resource
         *
         * - GET /none
         */
        public fun Route.noneRoutes(
            controller: NoneController,
            wrapRoute: Route.(OperationMetadata, Route.() -> Unit) -> Unit = { _, build -> build() },
        ) {
            wrapRoute(testPathMeta) {
                `get`("/none") {
                    val testString = call.request.queryParameters.getTypedOrFail<kotlin.String>("testString")
                    controller.testPath(testString, call)
                }.attributes.put(OperationMetadataKey, testPathMeta)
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

public interface DefaultController {
    /**
     * Route is expected to respond with status 200.
     * Use [respond] to send the response.
     *
     * @param testString
     * @param call The Ktor application call
     */
    public suspend fun testPath(
        testString: String,
        call: ApplicationCall,
    )

    public companion object {
        private val testPathMeta: OperationMetadata =
            OperationMetadata(
                operationId = "testPath",
                path = "/default",
                method = HttpMethod.Get,
                security = listOf(mapOf("basicAuth" to emptyList())),
                extensions = emptyMap(),
            )

        /**
         * Mounts all routes for the Default resource
         *
         * - GET /default
         */
        public fun Route.defaultRoutes(
            controller: DefaultController,
            wrapRoute: Route.(OperationMetadata, Route.() -> Unit) -> Unit = { _, build -> build() },
        ) {
            wrapRoute(testPathMeta) {
                `get`("/default") {
                    val testString = call.request.queryParameters.getTypedOrFail<kotlin.String>("testString")
                    controller.testPath(testString, call)
                }.attributes.put(OperationMetadataKey, testPathMeta)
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
    internal val applicationCall: ApplicationCall,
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

public val ApplicationCall.operationMetadata: OperationMetadata?
    get() =
        when (this) {
            is RoutingCall -> route.attributes.getOrNull(OperationMetadataKey)
            is RoutingPipelineCall -> route.attributes.getOrNull(OperationMetadataKey)
            is TypedApplicationCall<*> -> applicationCall.operationMetadata
            else -> null
        }
