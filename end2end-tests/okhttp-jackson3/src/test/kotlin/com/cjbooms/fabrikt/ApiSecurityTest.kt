package com.cjbooms.fabrikt

import com.example.apisecurity.client.ApiSecurity
import com.example.apisecurity.client.Credential
import com.example.apisecurity.client.CredentialProvider
import com.example.apisecurity.client.Flow
import com.example.apisecurity.client.Location
import com.example.apisecurity.client.OAuth2Flow
import com.example.apisecurity.client.SecurityRequirement
import com.example.apisecurity.client.SecurityScheme
import com.example.apisecurity.client.resolve
import com.example.apisecurity.client.resolveOrThrow
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.util.Base64

class ApiSecurityTest {
    private val noCredentials = CredentialProvider { _, _ -> null }

    @Test
    fun `scheme dictionary mirrors the specification`() {
        assertThat(ApiSecurity.schemes.keys)
            .containsExactlyInAnyOrder(
                "ApiKeyAuth", "BasicAuth", "BearerAuth", "CaseKey", "OAuth", "OpenId", "QueryKey", "SecondKey", "TenantKey",
            )

        val apiKey = ApiSecurity.schemes.getValue("ApiKeyAuth") as SecurityScheme.ApiKey
        assertThat(apiKey.location).isEqualTo(Location.HEADER)
        assertThat(apiKey.name).isEqualTo("X-API-Key")

        val queryKey = ApiSecurity.schemes.getValue("QueryKey") as SecurityScheme.ApiKey
        assertThat(queryKey.location).isEqualTo(Location.QUERY)

        val bearer = ApiSecurity.schemes.getValue("BearerAuth") as SecurityScheme.Http
        assertThat(bearer.scheme).isEqualTo("bearer")
        assertThat(bearer.bearerFormat).isEqualTo("JWT")
        assertThat((ApiSecurity.schemes.getValue("BasicAuth") as SecurityScheme.Http).bearerFormat).isNull()

        val oidc = ApiSecurity.schemes.getValue("OpenId") as SecurityScheme.OpenIdConnect
        assertThat(oidc.openIdConnectUrl).isEqualTo("https://example.com/.well-known/openid-configuration")
    }

    @Test
    fun `oauth2 flows expose only declared flows with their urls and scopes`() {
        val oauth = ApiSecurity.schemes.getValue("OAuth") as SecurityScheme.OAuth2

        assertThat(oauth.flows.keys).containsExactlyInAnyOrder(Flow.CLIENT_CREDENTIALS, Flow.AUTHORIZATION_CODE)
        val clientCredentials: OAuth2Flow = oauth.flows.getValue(Flow.CLIENT_CREDENTIALS)
        assertThat(clientCredentials.authorizationUrl).isNull()
        assertThat(clientCredentials.tokenUrl).isEqualTo("https://example.com/oauth/token")
        assertThat(clientCredentials.refreshUrl).isNull()
        assertThat(clientCredentials.scopes)
            .containsEntry("read:documents", "Read documents")
            .containsEntry("write:documents", "Write documents")

        val authorizationCode: OAuth2Flow = oauth.flows.getValue(Flow.AUTHORIZATION_CODE)
        assertThat(authorizationCode.authorizationUrl).isEqualTo("https://example.com/oauth/authorize")
        assertThat(authorizationCode.refreshUrl).isEqualTo("https://example.com/oauth/refresh")
        assertThat(authorizationCode.scopes).containsOnlyKeys("read:documents")
    }

    @Test
    fun `requirements are keyed by operation id and record effective alternatives`() {
        assertThat(ApiSecurity.requirements.keys)
            .containsExactlyInAnyOrder(
                "getDocuments",
                "createDocument",
                "get_document_by_id",
                "deleteDocument",
                "getSession",
                "getReports",
                "getStatus",
                "getHeaderConflict",
                "getSubDocument",
                "getTeam",
                "listMembers",
                "getTenantDocument",
                "GET /anonymous",
            )

        // Global inheritance.
        assertThat(ApiSecurity.requirements.getValue("getDocuments").alternatives)
            .containsExactly(mapOf("ApiKeyAuth" to emptySet<String>()))

        // Operation override with an AND requirement.
        assertThat(ApiSecurity.requirements.getValue("createDocument").alternatives)
            .containsExactly(mapOf("ApiKeyAuth" to emptySet(), "OAuth" to setOf("read:documents", "write:documents")))

        // OR requirement.
        assertThat(ApiSecurity.requirements.getValue("get_document_by_id").alternatives)
            .containsExactly(mapOf("BearerAuth" to emptySet()), mapOf("BasicAuth" to emptySet()))

        // Explicit `security: []`.
        assertThat(ApiSecurity.requirements.getValue("deleteDocument").alternatives).isEmpty()

        // Anonymous alternative stays an empty map.
        assertThat(ApiSecurity.requirements.getValue("getStatus").alternatives)
            .containsExactly(emptyMap(), mapOf("OAuth" to setOf("read:documents")))
    }

    @Test
    fun `requirements by path use the uppercase verb and the path template`() {
        assertThat(ApiSecurity.requirementsByPath.keys)
            .contains(
                "GET /documents",
                "POST /documents",
                "GET /documents/{id}",
                "DELETE /documents/{id}",
                "GET /sub/documents/{id}",
                "GET /teams/{id}",
                "GET /{name}/members",
                "GET /conflict",
                "GET /{tenant}/documents/{id}",
            )
        assertThat(ApiSecurity.requirementsByPath.getValue("GET /documents/{id}").alternatives)
            .containsExactly(mapOf("BearerAuth" to emptySet()), mapOf("BasicAuth" to emptySet()))
    }

    @Test
    fun `header credentials resolve to request headers`() {
        val requirement: SecurityRequirement = ApiSecurity.requirements.getValue("getDocuments")

        assertThat(requirement.resolve(ApiSecurity.schemes, noCredentials)).isEmpty()
        assertThat(requirement.resolve(ApiSecurity.schemes) { _, _ -> Credential.ApiKey("secret") })
            .containsExactlyEntriesOf(mapOf("X-API-Key" to "secret"))
    }

    @Test
    fun `alternatives are tried in specification order and require every credential`() {
        val requirement: SecurityRequirement = ApiSecurity.requirements.getValue("get_document_by_id")

        assertThat(requirement.resolve(ApiSecurity.schemes) { _, _ -> Credential.Token("t") })
            .containsExactlyEntriesOf(mapOf("Authorization" to "Bearer t"))
        assertThat(requirement.resolve(ApiSecurity.schemes) { _, _ -> Credential.Basic("user", "pass") })
            .containsExactlyEntriesOf(mapOf("Authorization" to "Basic dXNlcjpwYXNz"))
    }

    @Test
    fun `basic credentials retain JVM Latin-1 encoding`() {
        val requirement = ApiSecurity.requirements.getValue("get_document_by_id")
        val username = "François"
        val password = "päss-€-😀-\uD800-\uDC00"
        val legacyEncoding = Base64.getEncoder().encodeToString("$username:$password".toByteArray(Charsets.ISO_8859_1))

        assertThat(requirement.resolve(ApiSecurity.schemes) { _, _ -> Credential.Basic(username, password) })
            .containsExactlyEntriesOf(mapOf("Authorization" to "Basic $legacyEncoding"))
    }

    @Test
    fun `an incomplete alternative is skipped before a complete one`() {
        val requirement: SecurityRequirement = ApiSecurity.requirements.getValue("getReports")
        val requested = mutableListOf<Pair<String, Set<String>>>()

        val headers =
            requirement.resolve(ApiSecurity.schemes) { scheme, scopes ->
                requested.add(scheme to scopes)
                if (scheme == "ApiKeyAuth") Credential.ApiKey("secret") else Credential.Token("query-token")
            }

        assertThat(requested).containsExactly("QueryKey" to emptySet(), "ApiKeyAuth" to emptySet())
        assertThat(headers).containsExactlyEntriesOf(mapOf("X-API-Key" to "secret"))
    }

    @Test
    fun `oauth2 requirements pass their scopes to the provider`() {
        val requirement: SecurityRequirement = ApiSecurity.requirements.getValue("createDocument")
        val requested = mutableListOf<Pair<String, Set<String>>>()

        val headers =
            requirement.resolve(ApiSecurity.schemes) { scheme, scopes ->
                requested.add(scheme to scopes)
                if (scheme == "OAuth") Credential.Token("oauth-token") else Credential.ApiKey("secret")
            }

        assertThat(requested)
            .containsExactly(
                "ApiKeyAuth" to emptySet(),
                "OAuth" to setOf("read:documents", "write:documents"),
            )
        assertThat(headers).containsExactlyEntriesOf(mapOf("X-API-Key" to "secret", "Authorization" to "Bearer oauth-token"))
    }

    @Test
    fun `anonymous and empty requirements resolve to no headers`() {
        assertThat(ApiSecurity.requirements.getValue("deleteDocument").resolve(ApiSecurity.schemes, noCredentials)).isEmpty()
        assertThat(
            ApiSecurity.requirements
                .getValue("getStatus")
                .resolve(ApiSecurity.schemes) { _, _ -> Credential.Token("t") },
        ).containsExactlyEntriesOf(mapOf("Authorization" to "Bearer t"))
    }

    @Test
    fun `resolveFor matches an exact route and normalizes the method`() {
        assertThat(ApiSecurity.resolveFor("GET", "/documents") { _, _ -> Credential.ApiKey("secret") })
            .containsExactlyEntriesOf(mapOf("X-API-Key" to "secret"))
        assertThat(ApiSecurity.resolveFor("get", "/documents") { _, _ -> Credential.ApiKey("secret") })
            .containsExactlyEntriesOf(mapOf("X-API-Key" to "secret"))
    }

    @Test
    fun `resolveFor aligns templates against trailing segments regardless of a base path prefix`() {
        assertThat(ApiSecurity.resolveFor("GET", "/v2/api/documents/42") { _, _ -> Credential.Token("t") })
            .containsExactlyEntriesOf(mapOf("Authorization" to "Bearer t"))
        assertThat(ApiSecurity.resolveFor("GET", "/v2/api/documents") { _, _ -> Credential.ApiKey("secret") })
            .containsExactlyEntriesOf(mapOf("X-API-Key" to "secret"))
        assertThat(ApiSecurity.resolveFor("GET", "/v2/api/status") { _, _ -> Credential.Token("t") })
            .containsExactlyEntriesOf(mapOf("Authorization" to "Bearer t"))
    }

    @Test
    fun `resolveFor prefers the longest matching route when templates overlap`() {
        val headers = ApiSecurity.resolveFor("GET", "/sub/documents/42") { _, _ -> Credential.ApiKey("k") }

        assertThat(headers).containsExactlyEntriesOf(mapOf("X-API-Key" to "k"))
        assertThat(ApiSecurity.resolveFor("GET", "/documents/42") { _, _ -> Credential.Token("t") })
            .containsExactlyEntriesOf(mapOf("Authorization" to "Bearer t"))
    }

    @Test
    fun `resolveFor returns no headers when two routes match with equal specificity`() {
        val key = ApiSecurity.resolveFor("GET", "/teams/members") { _, _ -> Credential.ApiKey("k") }
        val token = ApiSecurity.resolveFor("GET", "/teams/members") { _, _ -> Credential.Token("t") }

        assertThat(key).isEmpty()
        assertThat(token).isEmpty()
    }

    @Test
    fun `resolveFor matches a path template exactly`() {
        val headers = ApiSecurity.resolveFor("GET", "/documents/{id}") { _, _ -> Credential.Token("t") }

        assertThat(headers).containsExactlyEntriesOf(mapOf("Authorization" to "Bearer t"))
    }

    @Test
    fun `an exact same-header conflict makes an AND alternative incomplete`() {
        val requirement =
            SecurityRequirement(listOf(mapOf("ApiKeyAuth" to emptySet(), "SecondKey" to emptySet())))

        val headers = requirement.resolve(ApiSecurity.schemes) { scheme, _ ->
            when (scheme) {
                "ApiKeyAuth" -> Credential.ApiKey("a")
                "SecondKey" -> Credential.ApiKey("b")
                else -> null
            }
        }

        assertThat(headers).isEmpty()
    }

    @Test
    fun `a case-only same-header conflict makes an AND alternative incomplete`() {
        val requirement =
            SecurityRequirement(listOf(mapOf("ApiKeyAuth" to emptySet(), "CaseKey" to emptySet())))

        val headers = requirement.resolve(ApiSecurity.schemes) { scheme, _ ->
            when (scheme) {
                "ApiKeyAuth" -> Credential.ApiKey("a")
                "CaseKey" -> Credential.ApiKey("c")
                else -> null
            }
        }

        assertThat(headers).isEmpty()
    }

    @Test
    fun `a conflicting alternative falls through to the next complete one`() {
        // getHeaderConflict: [ApiKeyAuth + SecondKey] (exact), [ApiKeyAuth + CaseKey] (case),
        // then [BearerAuth]. The first two conflict, so the bearer alternative completes.
        val headers =
            ApiSecurity.requirements
                .getValue("getHeaderConflict")
                .resolve(ApiSecurity.schemes) { scheme, _ ->
                    when (scheme) {
                        "ApiKeyAuth" -> Credential.ApiKey("a")
                        "SecondKey" -> Credential.ApiKey("b")
                        "CaseKey" -> Credential.ApiKey("c")
                        "BearerAuth" -> Credential.Token("t")
                        else -> null
                    }
                }

        assertThat(headers).containsExactlyEntriesOf(mapOf("Authorization" to "Bearer t"))
    }

    @Test
    fun `resolveFor does not let a leading path parameter swallow a base path prefix`() {
        // /documents/{id} (bearer) and /{tenant}/documents/{id} (tenant key) both match
        // /v1/documents/42. The leading parameter could be the base path, so the anchored
        // /documents/{id} route wins rather than attaching the tenant credential.
        val headers =
            ApiSecurity.resolveFor("GET", "/v1/documents/42") { scheme, _ ->
                when (scheme) {
                    "BearerAuth" -> Credential.Token("t")
                    "TenantKey" -> Credential.ApiKey("tenant-key")
                    else -> null
                }
            }

        assertThat(headers).containsExactlyEntriesOf(mapOf("Authorization" to "Bearer t"))
    }

    @Test
    fun `blank tokens and control-character values are incomplete`() {
        val apiKeyed = ApiSecurity.requirements.getValue("getDocuments")
        assertThat(apiKeyed.resolve(ApiSecurity.schemes) { _, _ -> Credential.ApiKey("") }).isEmpty()
        assertThat(apiKeyed.resolve(ApiSecurity.schemes) { _, _ -> Credential.ApiKey("a\nb") }).isEmpty()

        val bearer = ApiSecurity.requirements.getValue("get_document_by_id")
        assertThat(bearer.resolve(ApiSecurity.schemes) { _, _ -> Credential.Token("") }).isEmpty()
        assertThat(bearer.resolve(ApiSecurity.schemes) { _, _ -> Credential.Token("token\u0001") }).isEmpty()
    }

    @Test
    fun `resolveOrThrow throws only when a required alternative fails`() {
        val required = ApiSecurity.requirements.getValue("getDocuments")
        assertThrows<IllegalStateException> { required.resolveOrThrow(ApiSecurity.schemes, noCredentials) }
        assertThat(required.resolveOrThrow(ApiSecurity.schemes) { _, _ -> Credential.ApiKey("secret") })
            .containsExactlyEntriesOf(mapOf("X-API-Key" to "secret"))

        val anonymous = ApiSecurity.requirements.getValue("deleteDocument")
        assertThat(anonymous.resolveOrThrow(ApiSecurity.schemes, noCredentials)).isEmpty()

        val optional = ApiSecurity.requirements.getValue("getStatus")
        assertThat(optional.resolveOrThrow(ApiSecurity.schemes, noCredentials)).isEmpty()
    }

    @Test
    fun `resolveFor returns no headers for an unknown route`() {
        assertThat(ApiSecurity.resolveFor("GET", "/unknown") { _, _ -> Credential.ApiKey("secret") }).isEmpty()
        assertThat(ApiSecurity.resolveFor("GET", "/documents/42/extra") { _, _ -> Credential.ApiKey("secret") }).isEmpty()
        assertThat(ApiSecurity.resolveFor("PATCH", "/documents") { _, _ -> Credential.ApiKey("secret") }).isEmpty()
    }
}
