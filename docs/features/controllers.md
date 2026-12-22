# Controller Features and Runtime Versioning

## OpenAPI 3.2 QUERY Operations

OpenAPI 3.2 `query` operations are supported by all client and controller targets, including JSON request bodies. OpenFeign requires 13.14 or later and a transport that supports `QUERY`, such as `feign-okhttp`; its default `HttpURLConnection` transport does not. Spring HTTP Interface clients likewise require a suitable transport, such as `JdkClientHttpRequestFactory`. Generated Spring controllers for `QUERY` operations require Spring Framework 7.1 or later. See [`queryOperation`](../../src/test/resources/examples/queryOperation/).

## Spring Controller API Versioning

Spring controllers read the operation extension `x-spring-api-version` and add its value as the `version` attribute of `@RequestMapping`. A string or a number gives the attribute, and a number is emitted as its text. An empty string, any other value, or no extension gives no attribute. Quote the value in YAML so that `1.10` stays `1.10`. See [`githubApi`](../../src/test/resources/examples/githubApi/) for specification examples using `x-spring-api-version`.

Spring controllers can also split one operation into one abstract method per API version through `--http-controller-opts RESPONSE_MEDIA_TYPE_VERSIONS`. That option follows the [Zalando guideline for media type versioning](https://opensource.zalando.com/restful-api-guidelines/#114): when every success response media type of an operation is a `version` variant of one base type, e.g. `application/x.example.contributor+json;version=1` and `;version=2`, fabrikt emits one method per version instead of the aggregate method. A mix with an unversioned media type, a second base type, or a single version falls back to the aggregate method with a warning. Both forms need Spring Framework 7, and routing additionally needs API versioning configured. Micronaut and Ktor controllers ignore the option. See [`springControllerMultipleConsumes`](../../src/test/resources/examples/springControllerMultipleConsumes/).

## Ktor Operation Metadata and Route Wrapping

Ktor controllers can emit per-operation OpenAPI metadata and a per-route wrapper hook through opt-in controller options:

* `--http-controller-opts KTOR_OPERATION_METADATA_ON` emits `OperationMetadata`, `OperationMetadataKey`, and `ApplicationCall.operationMetadata`, and attaches each operation's metadata to its Ktor `Route.attributes`.
* `--http-controller-opts KTOR_WRAP_ROUTE_ON` implies `KTOR_OPERATION_METADATA_ON` and adds a `wrapRoute` parameter to each generated `*Routes` function so callers can wrap individual routes with builders such as `authenticate` or a `RouteScopedPlugin`.

`AUTHENTICATION` and `KTOR_WRAP_ROUTE_ON` are alternatives. If both are set, Fabrikt logs a warning and keeps `AUTHENTICATION`, omitting `wrapRoute`. Remove `AUTHENTICATION` to manage authentication inside `wrapRoute`.

The `wrapRoute` parameter defaults to a no-op, so forgetting to pass `wrapRoute` when relying on it for authentication fails open. To prevent unprotected routes, install a root `RouteScopedPlugin` that reads `call.operationMetadata` and rejects unauthenticated calls on routes whose `security` requires authentication:

```kotlin
val enforceSecurityPlugin = createRouteScopedPlugin("EnforceSecurity") {
    on(AuthenticationChecked) { call ->
        val metadata = call.operationMetadata ?: return@on
        val authRequired = metadata.security.isNotEmpty() && metadata.security.none { it.isEmpty() }
        if (authRequired && call.authentication.principal<Any>() == null) {
            call.respond(HttpStatusCode.Unauthorized)
        }
    }
}
```

See [`ktorOperationMetadata`](../../src/test/resources/examples/ktorOperationMetadata/) and [`authentication`](../../src/test/resources/examples/authentication/).

## See Also

* [Client Authentication](client-authentication.md)
* [Multipart Clients](multipart-clients.md)
* [Polymorphism & Composition](polymorphism-and-composition.md)
* [Living Examples Index](../examples.md)
* [Main README](../../README.md)
