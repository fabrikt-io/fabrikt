package examples.directionalEndpoints.controllers

import examples.directionalEndpoints.models.PetResponse
import io.ktor.http.Headers
import io.ktor.http.HttpMethod
import io.ktor.http.Parameters
import io.ktor.server.application.call
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.MissingRequestParameterException
import io.ktor.server.plugins.ParameterConversionException
import io.ktor.server.routing.Route
import io.ktor.server.routing.`get`
import io.ktor.util.converters.ConversionService
import io.ktor.util.converters.DefaultConversionService
import io.ktor.util.reflect.typeInfo
import kotlin.Any
import kotlin.String
import kotlin.Unit
import kotlin.collections.Map

public interface PetsIndexController {
    /**
     * Route is expected to respond with [kotlin.collections.Map<kotlin.String, examples.directionalEndpoints.models.PetResponse?>].
     * Use [examples.directionalEndpoints.controllers.TypedApplicationCall.respondTyped] to send the response.
     *
     * @param call Decorated ApplicationCall with additional typed respond methods
     */
    public suspend fun getPetIndex(call: TypedApplicationCall<Map<String, PetResponse?>>)

    public companion object {
        private val getPetIndexMeta: OperationMetadata =
            OperationMetadata(
                operationId = "getPetIndex",
                path = "/pets/index",
                method = HttpMethod.Get,
                security = emptyList(),
                extensions = emptyMap(),
            )

        /**
         * Mounts all routes for the PetsIndex resource
         *
         * - GET /pets/index
         */
        public fun Route.petsIndexRoutes(
            controller: PetsIndexController,
            wrapRoute: Route.(OperationMetadata, Route.() -> Unit) -> Unit = { _, build -> build() },
        ) {
            wrapRoute(getPetIndexMeta) {
                `get`("/pets/index") {
                    controller.getPetIndex(TypedApplicationCall(call))
                }.attributes.put(OperationMetadataKey, getPetIndexMeta)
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
