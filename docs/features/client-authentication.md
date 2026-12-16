# Client Authentication

`--http-client-opts OPENAPI_SECURITY` emits an opt-in security declaration for APIs with multiple authentication schemes or scoped combinations. It emits one target-neutral `ApiSecurity.kt` in `<base-package>.client`, identical for every `--http-client-target`. The file contains a scheme dictionary (`schemes`), every operation's effective requirement (`requirements` keyed by raw `operationId`, and `requirementsByPath` keyed by `"<VERB> <path template>"` for interceptors), and pure `resolve` / `resolveFor` functions that take a `CredentialProvider` and return request headers. See the golden [`ApiSecurity.kt`](../../src/test/resources/examples/apiSecurity/client/ApiSecurity.kt) fixture and [`ApiSecurityTest`](../../end2end-tests/okhttp-jackson3/src/test/kotlin/com/cjbooms/fabrikt/ApiSecurityTest.kt) for resolver edge cases. This option replaces the former `OPENAPI_API_KEY_AUTHENTICATION`, `OPENAPI_BEARER_AUTHENTICATION`, and `OPENAPI_OAUTH2_AUTHENTICATION` options.

`ApiSecurity.kt` uses the stable Kotlin standard library `Base64` API from Kotlin 2.2. With Kotlin 1.8.20 through 2.1, add `-opt-in=kotlin.io.encoding.ExperimentalEncodingApi` to your compiler options. Basic authentication encodes credentials as ISO-8859-1.

When an API uses one fixed scheme, pass `additionalHeaders = mapOf("X-API-Key" to key)` directly. The declaration pays for itself when requirements vary per operation.

An operation uses its own `security` declaration when present, otherwise falling back to document-level `security`. Entries in the security array represent alternatives (OR). Schemes inside one entry represent conjunctions (AND). `{}` specifies an empty alternative. `security: []` clears all requirements.

`resolve` iterates through alternatives in order and calls the provider for each `(scheme, scopes)`. An API key maps to `<name>: <key>`. A Bearer, OAuth2, or OpenID Connect token maps to `Authorization: Bearer <token>`. Basic credentials map to `Authorization: Basic <base64>`. An alternative is incomplete when a credential is missing, mismatches its scheme, or conflicts on a header name case-insensitively with different values; a `null` credential skips that scheme to allow a subsequent alternative. The caller must return a token that grants all requested scopes. The first complete alternative wins. When no alternative succeeds, it produces an empty header map (service-side 401). For per-call usage, `resolveOrThrow` throws when a requirement has alternatives, none anonymous, and none complete, while returning an empty map for `security: []` or a `{}` alternative.

`resolveFor(method, path, provider)` resolves a concrete request for interceptors. It checks exact `"<METHOD> <path>"` matches first, then trailing-segment alignment of same-verb templates. Leading path parameters do not increase specificity, preventing false matches against transport base paths. Among comparable routes, it chooses the longest trusted match and fewest wildcards; tied routes return no headers. Strip any known literal base-path prefix before calling if it overlaps route segments.

The dictionary acts primarily as contract data and secondarily as a resolver. It preserves entries that cannot resolve to headers (query or cookie API keys, OAuth2 flow URLs, and scope descriptions) for callers needing metadata. Unsupported types such as mutual TLS emit a warning and are omitted. Generated clients gain no new parameters. Callers supply resolved headers through `additionalHeaders: Map<String, String>` (OkHttp, OpenFeign), `additionalHeaders: Map<String, Any>` (Spring HTTP Interface), or `ApiConfiguration.customHeaders` (Ktor), or by invoking `resolveFor` inside transport interceptors (OkHttp `Interceptor`, Ktor `onRequest`, Spring `ClientHttpRequestInterceptor` or `ExchangeFilterFunction`, Feign `RequestInterceptor`). See the OkHttp [`ApiSecurityClientWiringTest`](../../end2end-tests/okhttp-jackson3/src/test/kotlin/com/cjbooms/fabrikt/ApiSecurityClientWiringTest.kt) and Ktor [`ApiSecurityClientWiringTest`](../../end2end-tests/ktor-client-jackson/src/test/kotlin/com/cjbooms/fabrikt/clients/ApiSecurityClientWiringTest.kt) integration tests.

Native clients must handle HTTP Basic, query/cookie API keys, mutual TLS, and proxies directly (using OkHttp `Authenticator`, Feign `BasicAuthRequestInterceptor`, Spring `ExchangeFilterFunctions.basicAuthentication`, or Ktor `Auth`). Headers used to fetch remote specifications or references are configured separately via `--auth`. Fabrikt acquires no tokens and installs no interceptors automatically.

## See Also

* [Multipart Clients](multipart-clients.md)
* [Polymorphism & Composition](polymorphism-and-composition.md)
* [Controller Features](controllers.md)
* [Living Examples Index](../examples.md)
* [Main README](../../README.md)
