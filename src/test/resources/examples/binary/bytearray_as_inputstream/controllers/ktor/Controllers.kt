package ie.zalando.controllers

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
import io.ktor.server.routing.post
import io.ktor.util.AttributeKey
import io.ktor.util.converters.ConversionService
import io.ktor.util.converters.DefaultConversionService
import io.ktor.util.reflect.typeInfo
import java.io.InputStream
import kotlin.Any
import kotlin.String
import kotlin.Suppress
import kotlin.Unit
import kotlin.collections.List
import kotlin.collections.Map

public interface BinaryDataController {
    /**
     * Route is expected to respond with [java.io.InputStream].
     * Use [ie.zalando.controllers.TypedApplicationCall.respondTyped] to send the response.
     *
     * @param applicationOctetStream
     * @param call Decorated ApplicationCall with additional typed respond methods
     */
    public suspend fun postBinaryData(
        applicationOctetStream: InputStream,
        call: TypedApplicationCall<InputStream>,
    )

    public companion object {
        private val postBinaryDataMeta: OperationMetadata =
            OperationMetadata(
                operationId = "postBinaryData",
                path = "/binary-data",
                method = HttpMethod.Post,
                security = emptyList(),
                extensions = emptyMap(),
            )

        /**
         * Mounts all routes for the BinaryData resource
         *
         * - POST /binary-data
         */
        public fun Route.binaryDataRoutes(
            controller: BinaryDataController,
            wrapRoute: Route.(OperationMetadata, Route.() -> Unit) -> Unit = { _, build -> build() },
        ) {
            wrapRoute(postBinaryDataMeta) {
                post("/binary-data") {
                    val applicationOctetStream = call.receive<InputStream>()
                    controller.postBinaryData(applicationOctetStream, TypedApplicationCall(call))
                }.attributes.put(OperationMetadataKey, postBinaryDataMeta)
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
