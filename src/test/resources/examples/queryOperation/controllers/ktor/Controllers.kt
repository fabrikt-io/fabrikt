package examples.queryOperation.controllers

import examples.queryOperation.models.SearchRequest
import examples.queryOperation.models.SearchResult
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
import io.ktor.server.routing.`get`
import io.ktor.server.routing.route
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

public interface SearchController {
    /**
     * Route is expected to respond with [examples.queryOperation.models.SearchResult].
     * Use [examples.queryOperation.controllers.TypedApplicationCall.respondTyped] to send the response.
     *
     * @param call Decorated ApplicationCall with additional typed respond methods
     */
    public suspend fun getSearch(call: TypedApplicationCall<SearchResult>)

    /**
     * Route is expected to respond with [examples.queryOperation.models.SearchResult].
     * Use [examples.queryOperation.controllers.TypedApplicationCall.respondTyped] to send the response.
     *
     * @param searchRequest
     * @param call Decorated ApplicationCall with additional typed respond methods
     */
    public suspend fun search(
        searchRequest: SearchRequest,
        call: TypedApplicationCall<SearchResult>,
    )

    public companion object {
        private val getSearchMeta: OperationMetadata =
            OperationMetadata(
                operationId = "getSearch",
                path = "/search",
                method = HttpMethod.Get,
                security = emptyList(),
                extensions = emptyMap(),
            )

        private val searchMeta: OperationMetadata =
            OperationMetadata(
                operationId = "search",
                path = "/search",
                method = HttpMethod("QUERY"),
                security = emptyList(),
                extensions = emptyMap(),
            )

        /**
         * Mounts all routes for the Search resource
         *
         * - GET /search
         * - QUERY /search
         */
        public fun Route.searchRoutes(
            controller: SearchController,
            wrapRoute: Route.(OperationMetadata, Route.() -> Unit) -> Unit = { _, build -> build() },
        ) {
            wrapRoute(getSearchMeta) {
                `get`("/search") {
                    controller.getSearch(TypedApplicationCall(call))
                }.attributes.put(OperationMetadataKey, getSearchMeta)
            }
            wrapRoute(searchMeta) {
                route("/search", HttpMethod("QUERY")) {
                    handle {
                        val searchRequest = call.receive<SearchRequest>()
                        controller.search(searchRequest, TypedApplicationCall(call))
                    }
                }.attributes.put(OperationMetadataKey, searchMeta)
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
