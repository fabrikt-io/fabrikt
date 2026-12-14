package com.cjbooms.fabrikt.servers.ktor

import com.example.controllers.DefaultController
import com.example.controllers.DefaultController.Companion.defaultRoutes
import com.example.controllers.NoneController
import com.example.controllers.NoneController.Companion.noneRoutes
import com.example.controllers.OperationMetadata
import com.example.controllers.OperationMetadataKey
import com.example.controllers.OptionalController
import com.example.controllers.OptionalController.Companion.optionalRoutes
import com.example.controllers.ProhibitedController
import com.example.controllers.ProhibitedController.Companion.prohibitedRoutes
import com.example.controllers.RequiredController
import com.example.controllers.RequiredController.Companion.requiredRoutes
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.createRouteScopedPlugin
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.UserIdPrincipal
import io.ktor.server.auth.basic
import io.ktor.server.response.respond
import io.ktor.server.routing.RoutingPipelineCall
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class KtorOperationMetadataTest {
    private fun ApplicationTestBuilder.configureAuth() {
        install(Authentication) {
            basic("BasicAuth") { validate { UserIdPrincipal("routeAuth") } }
            basic("BearerAuth") { validate { UserIdPrincipal("routeAuth") } }
            basic("basicAuth") { validate { UserIdPrincipal("globalAuth") } }
        }
    }

    @Test
    fun `exposes resolved OperationMetadata on call route attributes for every route`() {
        val captured = mutableListOf<OperationMetadata>()

        val capturePlugin =
            createRouteScopedPlugin("CaptureMetadata") {
                onCall { call ->
                    val routingCall = call as RoutingPipelineCall
                    captured += routingCall.route.attributes[OperationMetadataKey]
                }
            }

        testApplication {
            configureAuth()
            routing {
                install(capturePlugin)
                requiredRoutes(
                    object : RequiredController {
                        override suspend fun testPath(
                            testString: String,
                            call: ApplicationCall,
                        ) = call.respond(HttpStatusCode.OK)
                    },
                )
                prohibitedRoutes(
                    object : ProhibitedController {
                        override suspend fun testPath(
                            testString: String,
                            call: ApplicationCall,
                        ) = call.respond(HttpStatusCode.OK)
                    },
                )
                optionalRoutes(
                    object : OptionalController {
                        override suspend fun testPath(
                            testString: String,
                            call: ApplicationCall,
                        ) = call.respond(HttpStatusCode.OK)
                    },
                )
                noneRoutes(
                    object : NoneController {
                        override suspend fun testPath(
                            testString: String,
                            call: ApplicationCall,
                        ) = call.respond(HttpStatusCode.OK)
                    },
                )
                defaultRoutes(
                    object : DefaultController {
                        override suspend fun testPath(
                            testString: String,
                            call: ApplicationCall,
                        ) = call.respond(HttpStatusCode.OK)
                    },
                )
            }

            assertEquals(
                HttpStatusCode.OK,
                client.get("/required?testString=a") { header("Authorization", "Basic dGVzdDp0ZXN0") }.status,
            )
            assertEquals(HttpStatusCode.OK, client.get("/prohibited?testString=a").status)
            assertEquals(HttpStatusCode.OK, client.get("/optional?testString=a").status)
            assertEquals(HttpStatusCode.OK, client.get("/none?testString=a").status)
            assertEquals(
                HttpStatusCode.OK,
                client.get("/default?testString=a") { header("Authorization", "Basic dGVzdDp0ZXN0") }.status,
            )
        }

        assertEquals(
            listOf(
                OperationMetadata(
                    operationId = "testPath",
                    path = "/required",
                    method = HttpMethod.Get,
                    security = listOf(mapOf("BasicAuth" to emptyList()), mapOf("BearerAuth" to emptyList())),
                    extensions = emptyMap(),
                ),
                OperationMetadata(
                    operationId = "testPath",
                    path = "/prohibited",
                    method = HttpMethod.Get,
                    security = listOf(emptyMap()),
                    extensions = emptyMap(),
                ),
                OperationMetadata(
                    operationId = "testPath",
                    path = "/optional",
                    method = HttpMethod.Get,
                    security = listOf(mapOf("BasicAuth" to emptyList()), emptyMap()),
                    extensions = emptyMap(),
                ),
                OperationMetadata(
                    operationId = "testPath",
                    path = "/none",
                    method = HttpMethod.Get,
                    security = emptyList(),
                    extensions = emptyMap(),
                ),
                OperationMetadata(
                    operationId = "testPath",
                    path = "/default",
                    method = HttpMethod.Get,
                    security = listOf(mapOf("basicAuth" to emptyList())),
                    extensions = emptyMap(),
                ),
            ),
            captured,
        )
    }

    @Test
    fun `route-scoped plugin can reject calls using OperationMetadata before controller executes`() {
        var controllerCalled = false

        val denyBasicAuthPlugin =
            createRouteScopedPlugin("DenyBasicAuth") {
                onCall { call ->
                    val metadata = (call as RoutingPipelineCall).route.attributes[OperationMetadataKey]
                    if (metadata.security.any { "basicAuth" in it }) {
                        call.respond(HttpStatusCode.Forbidden)
                    }
                }
            }

        testApplication {
            configureAuth()
            routing {
                install(denyBasicAuthPlugin)
                defaultRoutes(
                    object : DefaultController {
                        override suspend fun testPath(
                            testString: String,
                            call: ApplicationCall,
                        ) {
                            controllerCalled = true
                            call.respond(HttpStatusCode.OK)
                        }
                    },
                )
            }

            val response =
                client.get("/default?testString=a") {
                    header("Authorization", "Basic dGVzdDp0ZXN0")
                }

            assertEquals(HttpStatusCode.Forbidden, response.status)
            assertFalse(controllerCalled)
        }
    }
}
