package com.cjbooms.fabrikt.servers.ktor

import com.example.metadata.controllers.DefaultController
import com.example.metadata.controllers.DefaultController.Companion.defaultRoutes
import com.example.metadata.controllers.NoneController
import com.example.metadata.controllers.NoneController.Companion.noneRoutes
import com.example.metadata.controllers.OperationMetadata
import com.example.metadata.controllers.OptionalController
import com.example.metadata.controllers.OptionalController.Companion.optionalRoutes
import com.example.metadata.controllers.ProhibitedController
import com.example.metadata.controllers.ProhibitedController.Companion.prohibitedRoutes
import com.example.metadata.controllers.RequiredController
import com.example.metadata.controllers.RequiredController.Companion.requiredRoutes
import com.example.metadata.controllers.operationMetadata
import com.example.overloaded.controllers.PetsController
import com.example.overloaded.controllers.PetsController.Companion.petsRoutes
import com.example.wraproute.controllers.ContributorsController
import com.example.wraproute.controllers.ContributorsController.Companion.contributorsRoutes
import com.example.wraproute.controllers.TypedApplicationCall
import com.example.wraproute.models.Contributor
import com.example.wraproute.models.ContributorQueryResult
import com.example.wraproute.models.StatusQueryParam
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.createRouteScopedPlugin
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.AuthenticationChecked
import io.ktor.server.auth.UserIdPrincipal
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.authentication
import io.ktor.server.auth.basic
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.RouteSelector
import io.ktor.server.routing.RouteSelectorEvaluation
import io.ktor.server.routing.RoutingResolveContext
import io.ktor.server.routing.get
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import com.example.overloaded.controllers.operationMetadata as overloadedOperationMetadata
import com.example.wraproute.controllers.OperationMetadata as WrapRouteOperationMetadata
import com.example.wraproute.controllers.operationMetadata as wrapRouteOperationMetadata

class KtorOperationMetadataTest {
    private fun ApplicationTestBuilder.configureAuth() {
        install(Authentication) {
            basic("BasicAuth") { validate { UserIdPrincipal("routeAuth") } }
            basic("BearerAuth") { validate { UserIdPrincipal("routeAuth") } }
            basic("basicAuth") { validate { UserIdPrincipal("globalAuth") } }
        }
    }

    @Test
    fun `exposes resolved OperationMetadata via ApplicationCall_operationMetadata and returns null for non-generated routes`() {
        val captured = mutableListOf<OperationMetadata?>()

        val capturePlugin =
            createRouteScopedPlugin("CaptureMetadata") {
                onCall { call ->
                    captured += call.operationMetadata
                }
            }

        testApplication {
            routing {
                install(capturePlugin)
                get("/health") {
                    call.respond(HttpStatusCode.OK)
                }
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

            assertEquals(HttpStatusCode.OK, client.get("/health").status)
            assertEquals(HttpStatusCode.OK, client.get("/required?testString=a").status)
            assertEquals(HttpStatusCode.OK, client.get("/prohibited?testString=a").status)
            assertEquals(HttpStatusCode.OK, client.get("/optional?testString=a").status)
            assertEquals(HttpStatusCode.OK, client.get("/none?testString=a").status)
            assertEquals(HttpStatusCode.OK, client.get("/default?testString=a").status)
        }

        assertEquals(
            listOf(
                null,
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
    fun `root guard plugin from the docs rejects anonymous calls and allows authenticated ones`() {
        val enforceSecurityPlugin =
            createRouteScopedPlugin("EnforceSecurity") {
                on(AuthenticationChecked) { call ->
                    val metadata = call.operationMetadata ?: return@on
                    val authRequired = metadata.security.isNotEmpty() && metadata.security.none { it.isEmpty() }
                    if (authRequired && call.authentication.principal<Any>() == null) {
                        call.respond(HttpStatusCode.Unauthorized)
                    }
                }
            }

        testApplication {
            configureAuth()
            routing {
                install(enforceSecurityPlugin)
                authenticate("basicAuth", optional = true) {
                    defaultRoutes(
                        object : DefaultController {
                            override suspend fun testPath(
                                testString: String,
                                call: ApplicationCall,
                            ) = call.respond(HttpStatusCode.OK)
                        },
                    )
                }
            }

            assertEquals(HttpStatusCode.Unauthorized, client.get("/default?testString=a").status)
            assertEquals(
                HttpStatusCode.OK,
                client.get("/default?testString=a") { header("Authorization", "Basic dGVzdDp0ZXN0") }.status,
            )
        }
    }

    @Test
    fun `route-scoped plugin can reject calls using OperationMetadata before controller executes`() {
        var controllerCalled = false

        val denyBasicAuthPlugin =
            createRouteScopedPlugin("DenyBasicAuth") {
                onCall { call ->
                    val metadata = call.operationMetadata ?: return@onCall
                    if (metadata.security.any { "basicAuth" in it }) {
                        call.respond(HttpStatusCode.Forbidden)
                    }
                }
            }

        testApplication {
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

            val response = client.get("/default?testString=a")

            assertEquals(HttpStatusCode.Forbidden, response.status)
            assertFalse(controllerCalled)
        }
    }

    @Test
    fun `overloaded controller operations attach distinct OperationMetadata`() {
        val capturedPaths = mutableListOf<String?>()

        val capturePlugin =
            createRouteScopedPlugin("CaptureOverloadedMetadata") {
                onCall { call ->
                    capturedPaths += call.overloadedOperationMetadata?.path
                }
            }

        testApplication {
            routing {
                install(capturePlugin)
                petsRoutes(
                    object : PetsController {
                        override suspend fun get(call: ApplicationCall) = call.respond(HttpStatusCode.OK)

                        override suspend fun get(
                            q: String,
                            call: ApplicationCall,
                        ) = call.respond(HttpStatusCode.OK)
                    },
                )
            }

            assertEquals(HttpStatusCode.OK, client.get("/pets").status)
            assertEquals(HttpStatusCode.OK, client.get("/pets/search?q=cat").status)
        }

        assertEquals(listOf<String?>("/pets", "/pets/search"), capturedPaths)
    }

    private fun stubContributorsController(): ContributorsController =
        object : ContributorsController {
            override suspend fun searchContributors(
                xFlowId: String?,
                limit: Int?,
                includeInactive: Boolean?,
                cursor: String?,
                call: TypedApplicationCall<ContributorQueryResult>,
            ) = call.respond(HttpStatusCode.OK)

            override suspend fun createContributor(
                xFlowId: String?,
                idempotencyKey: String?,
                contributor: Contributor,
                call: ApplicationCall,
            ) = call.respond(HttpStatusCode.Created)

            override suspend fun getContributor(
                xFlowId: String?,
                ifNoneMatch: String?,
                id: String,
                status: StatusQueryParam?,
                call: TypedApplicationCall<Contributor>,
            ) = call.respond(HttpStatusCode.OK)

            override suspend fun putById(
                ifMatch: String,
                xFlowId: String?,
                idempotencyKey: String?,
                id: String,
                contributor: Contributor,
                call: ApplicationCall,
            ) = call.respond(HttpStatusCode.NoContent)
        }

    @Test
    fun `wrapRoute can apply Ktor authenticate selectively per operation`() {
        testApplication {
            configureAuth()
            routing {
                contributorsRoutes(stubContributorsController()) { metadata, build ->
                    if (metadata.operationId == "getContributor") {
                        authenticate("BasicAuth") {
                            build()
                        }
                    } else {
                        build()
                    }
                }
            }

            assertEquals(HttpStatusCode.OK, client.get("/contributors").status)
            assertEquals(HttpStatusCode.Unauthorized, client.get("/contributors/123").status)
            assertEquals(
                HttpStatusCode.OK,
                client.get("/contributors/123") { header("Authorization", "Basic dGVzdDp0ZXN0") }.status,
            )
        }
    }

    @Test
    fun `wrapRoute can install RouteScopedPlugin selectively using extensions while preserving OperationMetadata`() {
        val capturedIds = mutableListOf<String?>()

        val apiVersionHeaderPlugin =
            createRouteScopedPlugin("ApiVersionHeader") {
                onCall { call ->
                    val metadata = call.wrapRouteOperationMetadata ?: return@onCall
                    capturedIds += metadata.operationId
                    call.response.header("X-Matched-Version", metadata.extensions["x-spring-api-version"].toString())
                }
            }

        val wrapWithApiVersionHeader: Route.(WrapRouteOperationMetadata, Route.() -> Unit) -> Unit = { metadata, build ->
            if (metadata.extensions["x-spring-api-version"] == "2") {
                val scopedRoute =
                    createChild(
                        object : RouteSelector() {
                            override suspend fun evaluate(
                                context: RoutingResolveContext,
                                segmentIndex: Int,
                            ): RouteSelectorEvaluation = RouteSelectorEvaluation.Transparent
                        },
                    )
                scopedRoute.install(apiVersionHeaderPlugin)
                scopedRoute.build()
            } else {
                build()
            }
        }

        testApplication {
            routing {
                contributorsRoutes(
                    controller = stubContributorsController(),
                    wrapRoute = wrapWithApiVersionHeader,
                )
            }

            val v2Response = client.get("/contributors")
            assertEquals(HttpStatusCode.OK, v2Response.status)
            assertEquals("2", v2Response.headers["X-Matched-Version"])

            val otherResponse = client.get("/contributors/123")
            assertEquals(HttpStatusCode.OK, otherResponse.status)
            assertNull(otherResponse.headers["X-Matched-Version"])
        }

        assertEquals(listOf<String?>("searchContributors"), capturedIds)
    }

    @Test
    fun `exposes OperationMetadata inside controller methods receiving TypedApplicationCall`() {
        val capturedFromTypedCall = mutableListOf<String?>()
        val capturedFromUpcastCall = mutableListOf<String?>()

        fun readAsApplicationCall(call: ApplicationCall): String? = call.wrapRouteOperationMetadata?.operationId

        testApplication {
            routing {
                contributorsRoutes(
                    object : ContributorsController {
                        override suspend fun searchContributors(
                            xFlowId: String?,
                            limit: Int?,
                            includeInactive: Boolean?,
                            cursor: String?,
                            call: TypedApplicationCall<ContributorQueryResult>,
                        ) {
                            capturedFromTypedCall += call.wrapRouteOperationMetadata?.operationId
                            capturedFromUpcastCall += readAsApplicationCall(call)
                            call.respond(HttpStatusCode.OK)
                        }

                        override suspend fun createContributor(
                            xFlowId: String?,
                            idempotencyKey: String?,
                            contributor: Contributor,
                            call: ApplicationCall,
                        ) = call.respond(HttpStatusCode.Created)

                        override suspend fun getContributor(
                            xFlowId: String?,
                            ifNoneMatch: String?,
                            id: String,
                            status: StatusQueryParam?,
                            call: TypedApplicationCall<Contributor>,
                        ) {
                            capturedFromTypedCall += call.wrapRouteOperationMetadata?.operationId
                            capturedFromUpcastCall += readAsApplicationCall(call)
                            call.respond(HttpStatusCode.OK)
                        }

                        override suspend fun putById(
                            ifMatch: String,
                            xFlowId: String?,
                            idempotencyKey: String?,
                            id: String,
                            contributor: Contributor,
                            call: ApplicationCall,
                        ) = call.respond(HttpStatusCode.NoContent)
                    },
                )
            }

            assertEquals(HttpStatusCode.OK, client.get("/contributors").status)
            assertEquals(HttpStatusCode.OK, client.get("/contributors/123").status)
        }

        assertEquals(listOf<String?>("searchContributors", "getContributor"), capturedFromTypedCall)
        assertEquals(listOf<String?>("searchContributors", "getContributor"), capturedFromUpcastCall)
    }
}
