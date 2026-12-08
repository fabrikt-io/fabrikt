# Living Examples Index

Fabrikt validates all code generation logic against committed test fixtures under `src/test/resources/examples/`. These examples form an authoritative living documentation of generated code across OpenAPI permutations and configuration options.

Each entry links to the fixture directory and lists its input specification, generated output folders, and functional summary. Note: Multi-target fixtures generate target-specific directories such as `client_<target>/` and `controller_<target>/`.

## Table of Contents

- [Models & Serialization](#models--serialization)
- [Composition & Inheritance](#composition--inheritance)
- [Clients (OkHttp, Feign, Ktor, Spring)](#clients-okhttp-feign-ktor-spring)
- [Controllers (Spring, Micronaut, Ktor)](#controllers-spring-micronaut-ktor)
- [Validation & Constraints](#validation--constraints)
- [OpenAPI 3.1 & Advanced](#openapi-31--advanced)

## Models & Serialization

| Directory | Spec Input | Key Generated Output | Description |
|---|---|---|---|
| [`additionalModelAnnotations`](../src/test/resources/examples/additionalModelAnnotations) | `api.yaml` | `models/` | Adds custom annotations to generated models via `--http-model-additional-annotations`. |
| [`additionalProperties`](../src/test/resources/examples/additionalProperties) | `api.yaml` | `models/` | Captures undeclared properties via `MutableMap` with Jackson any-getter/setter or kotlinx serializer. |
| [`aggregatedEnum`](../src/test/resources/examples/aggregatedEnum) | `api.yaml` | `models/` | Generates enum classes wrapped in single-element `allOf` structures with default values. |
| [`anyAsJsonElement`](../src/test/resources/examples/anyAsJsonElement) | `api.yaml` | `models/` | Maps `Any` schemas to `JsonElement` when using kotlinx.serialization. |
| [`anyOfOneOfAllOf`](../src/test/resources/examples/anyOfOneOfAllOf) | `api.yaml` | `models/` | Resolves complex combinations of `anyOf`, `oneOf`, and `allOf` composition. |
| [`companionObject`](../src/test/resources/examples/companionObject) | `api.yaml` | `models/` | Adds empty companion objects to generated data classes via `--http-model-opts INCLUDE_COMPANION_OBJECT`. |
| [`customExtensions`](../src/test/resources/examples/customExtensions) | `api.yaml` | `models/` | Generates models that preserve and process vendor specification extensions. |
| [`customObjectMapping`](../src/test/resources/examples/customObjectMapping) | `api.yaml` | `models/` | Maps custom object types to user-specified target class bindings. |
| [`customTypeMapping`](../src/test/resources/examples/customTypeMapping) | `api.yaml` | `models/` | Maps OpenAPI primitive and format types to user-defined Kotlin types. |
| [`defaultValues`](../src/test/resources/examples/defaultValues) | `api.yaml` | `models/` | Generates default property initializers for primitive, string, and enum properties. |
| [`deprecatedModels`](../src/test/resources/examples/deprecatedModels) | `api.yaml` | `models/` | Marks deprecated schemas with Kotlin `@Deprecated` annotations. |
| [`directionalModels`](../src/test/resources/examples/directionalModels) | `api.yaml` | `models/` | Generates distinct `*Request` and `*Response` models separating readOnly and writeOnly fields. |
| [`discriminatedOneOf`](../src/test/resources/examples/discriminatedOneOf) | `api.yaml` | `models/` | Generates sealed interfaces and subtype classes from `oneOf` with discriminator mapping. |
| [`discriminatorMappingSuffix`](../src/test/resources/examples/discriminatorMappingSuffix) | `api.yaml` | `models/` | Applies model suffixes while maintaining discriminator subtype mappings. |
| [`duplicatePropertyHandling`](../src/test/resources/examples/duplicatePropertyHandling) | `api.yaml` | `models/` | Deduplicates overlapping property definitions across merged schemas. |
| [`enumExamples`](../src/test/resources/examples/enumExamples) | `api.yaml` | `models/` | Generates enum classes with Jackson `@JsonValue` and companion lookup helpers. |
| [`enumPolymorphicDiscriminator`](../src/test/resources/examples/enumPolymorphicDiscriminator) | `api.yaml` | `models/` | Uses enum-based discriminator properties across polymorphic hierarchies. |
| [`externalPolymorphicDiscriminator`](../src/test/resources/examples/externalPolymorphicDiscriminator) | `api.yaml` | `models/` | Resolves polymorphic schemas referencing external discriminator definitions. |
| [`faultTolerantEnums`](../src/test/resources/examples/faultTolerantEnums) | `api.yaml` | `models/` | Emits fallback unknown constants for extensible or fault-tolerant enum schemas. |
| [`fileComment`](../src/test/resources/examples/fileComment) | `api.yaml` | `models/` | Prepends custom file header comments to all generated source files. |
| [`generatedAnnotation`](../src/test/resources/examples/generatedAnnotation) | `api.yaml` | `models/` | Emits `@Generated` annotations on classes for compiler tooling. |
| [`inLinedObject`](../src/test/resources/examples/inLinedObject) | `api.yaml` | `models/` | Generates models for inline object definitions inside parameters and responses. |
| [`inlineErrorResponses`](../src/test/resources/examples/inlineErrorResponses) | `api.yaml` | `models/` | Generates typed response model classes for inline error schema definitions. |
| [`inlineResponseObject`](../src/test/resources/examples/inlineResponseObject) | `api.yaml` | `models/` | Emits nested response data classes for unreferenced inline response bodies. |
| [`inlinedAggregatedObjects`](../src/test/resources/examples/inlinedAggregatedObjects) | `api.yaml` | `models/` | Merges and flattens multiple inline object properties into structured models. |
| [`inlinedEnumParameter`](../src/test/resources/examples/inlinedEnumParameter) | `api.yaml` | `models/` | Generates dedicated enum classes from inline parameter enum definitions. |
| [`instantDateTime`](../src/test/resources/examples/instantDateTime) | `api.yaml` | `models/` | Maps `date-time` formats to `java.time.Instant` representations. |
| [`jackson3`](../src/test/resources/examples/jackson3) | `api.yaml` | `models/` | Generates models using Jackson 3 (`tools.jackson.databind.annotation.*`) annotations. |
| [`javaSerializableModels`](../src/test/resources/examples/javaSerializableModels) | `api.yaml` | `models/` | Implements `java.io.Serializable` on all generated data classes. |
| [`kdoc`](../src/test/resources/examples/kdoc) | `api.yaml` | `models/` | Emits KDoc documentation comments from schema descriptions and summaries. |
| [`kotlinxDateTimeOverrides`](../src/test/resources/examples/kotlinxDateTimeOverrides) | `api.yaml` | `models/` | Maps date and time formats to `kotlinx-datetime` types. |
| [`leadingUnderscoreProperty`](../src/test/resources/examples/leadingUnderscoreProperty) | `api.yaml` | `models/` | Preserves and sanitizes property names starting with leading underscores. |
| [`mapExamples`](../src/test/resources/examples/mapExamples) | `api.yaml` | `models/` | Generates map collections with typed keys and values. |
| [`mapExamplesNonNullValues`](../src/test/resources/examples/mapExamplesNonNullValues) | `api.yaml` | `models/` | Generates maps enforcing non-null values for declared schemas. |
| [`micronautIntrospectedModels`](../src/test/resources/examples/micronautIntrospectedModels) | `api.yaml` | `models/` | Adds `@Introspected` annotations to generated models for Micronaut runtime reflection. |
| [`micronautReflectionModels`](../src/test/resources/examples/micronautReflectionModels) | `api.yaml` | `models/` | Generates reflection configuration metadata for Micronaut targets. |
| [`micronautSerdeModels`](../src/test/resources/examples/micronautSerdeModels) | `api.yaml` | `models/` | Emits Micronaut Serde annotations for compile-time serialization. |
| [`mixedTypeUnion`](../src/test/resources/examples/mixedTypeUnion) | `api.yaml` | `models/` | Handles schemas combining multiple disparate primitive and object types. |
| [`mixingCamelSnakeLispCase`](../src/test/resources/examples/mixingCamelSnakeLispCase) | `api.yaml` | `models/` | Sanitizes and standardizes mixed casing styles into idiomatic Kotlin camelCase. |
| [`modelSuffix`](../src/test/resources/examples/modelSuffix) | `api.yaml` | `models/` | Appends custom name suffixes (e.g. `Dto`) to all generated model classes. |
| [`namedOneOfDeduction`](../src/test/resources/examples/namedOneOfDeduction) | `api.yaml` | `models/` | Generates polymorphic sealed interfaces without discriminators via Jackson subtype deduction. |
| [`nestedPolymorphicModels`](../src/test/resources/examples/nestedPolymorphicModels) | `api.yaml` | `models/` | Generates multi-level polymorphic inheritance hierarchies with nested sealed interfaces. |
| [`normalizedNameConflation`](../src/test/resources/examples/normalizedNameConflation) | `api.yaml` | `models/` | Resolves name clashes resulting from property name normalization. |
| [`oneOfMarkerInterface`](../src/test/resources/examples/oneOfMarkerInterface) | `api.yaml` | `models/` | Emits marker interfaces for unannotated `oneOf` unions. |
| [`oneOfPolymorphicModels`](../src/test/resources/examples/oneOfPolymorphicModels) | `api.yaml` | `models/` | Generates polymorphic interfaces and implementations for `oneOf` schema lists. |
| [`openEnum`](../src/test/resources/examples/openEnum) | `api.yaml` | `models/` | Generates open string wrapper types for extensible enum declarations. |
| [`parameterNameClash`](../src/test/resources/examples/parameterNameClash) | `api.yaml` | `models/` | Disambiguates method and constructor parameters that share sanitized names. |
| [`polymorphicModels`](../src/test/resources/examples/polymorphicModels) | `api.yaml` | `models/` | Generates inheritance hierarchies from legacy `allOf` discriminated schemas. |
| [`primitiveTypes`](../src/test/resources/examples/primitiveTypes) | `api.yaml` | `models/` | Generates Kotlin representations for OpenAPI primitive and scalar data types. |
| [`propertyPathRefParameter`](../src/test/resources/examples/propertyPathRefParameter) | `api.yaml` | `models/` | Resolves parameter references defined through JSON path pointers. |
| [`quarkusReflectionModels`](../src/test/resources/examples/quarkusReflectionModels) | `api.yaml` | `models/` | Emits Quarkus `@RegisterForReflection` annotations on generated models. |
| [`redundantHierarchyUnion`](../src/test/resources/examples/redundantHierarchyUnion) | `api.yaml` | `models/` | Normalizes redundant union definitions within class hierarchies. |
| [`requestBodiesSchema`](../src/test/resources/examples/requestBodiesSchema) | `api.yaml` | `models/` | Generates dedicated models from top-level `components/requestBodies`. |
| [`requiredReadOnly`](../src/test/resources/examples/requiredReadOnly) | `api.yaml` | `models/` | Preserves required property validation on readOnly schema properties. |
| [`responsesSchema`](../src/test/resources/examples/responsesSchema) | `api.yaml` | `models/` | Generates typed models from shared `components/responses` declarations. |
| [`unsupportedInlinedDefinitions`](../src/test/resources/examples/unsupportedInlinedDefinitions) | `api.yaml` | `models/` | Degrades gracefully when encountering unsupported inlined schema forms. |
| [`untypedObject`](../src/test/resources/examples/untypedObject) | `api.yaml` | `models/` | Generates fallback map and `Any` models for untyped object schemas. |
| [`wildCardTypes`](../src/test/resources/examples/wildCardTypes) | `api.yaml` | `models/` | Resolves wildcard and unbounded generic type definitions safely. |

## Composition & Inheritance

| Directory | Spec Input | Key Generated Output | Description |
|---|---|---|---|
| [`allOfParentOrder`](../src/test/resources/examples/allOfParentOrder) | `api.yaml` | `models/` | Preserves inheritance order when parents are composed with `allOf`. |
| [`composedOneOf`](../src/test/resources/examples/composedOneOf) | `api.yaml` | `models/` | Composes `oneOf` unions within parent objects and inheritance structures. |
| [`deepNestedSharingReferences`](../src/test/resources/examples/deepNestedSharingReferences) | `api.yaml` | `models/` | Resolves deeply nested shared schemas across composition boundaries. |
| [`sharedCompositionContracts`](../src/test/resources/examples/sharedCompositionContracts) | `api.yaml` | `models/` | Emits shared Kotlin interfaces for models sharing common properties via `allOf`. |
| [`sharedCompositionExternal`](../src/test/resources/examples/sharedCompositionExternal) | `api.yaml` | `models/` | Generates shared composition interfaces referencing external specification files. |
| [`sharedCompositionMappedContracts`](../src/test/resources/examples/sharedCompositionMappedContracts) | `api.yaml` | `models/` | Maps shared property contracts with custom property type mappings. |
| [`sharedCompositionRefinements`](../src/test/resources/examples/sharedCompositionRefinements) | `api.yaml` | `models/` | Refines property types and constraints in specialized composed models. |
| [`sharedCompositionRequestProjection`](../src/test/resources/examples/sharedCompositionRequestProjection) | `api.yaml` | `models/` | Generates request-specific shared composition contract interfaces. |
| [`sharedCompositionResponseProjection`](../src/test/resources/examples/sharedCompositionResponseProjection) | `api.yaml` | `models/` | Generates response-specific shared composition contract interfaces. |
| [`sharedCompositionUnions`](../src/test/resources/examples/sharedCompositionUnions) | `api.yaml` | `models/` | Generates shared interfaces across unions of composed model types. |
| [`singleAllOf`](../src/test/resources/examples/singleAllOf) | `api.yaml` | `models/` | Flattens single-element `allOf` schemas into standard Kotlin data classes. |
| [`singletonHierarchyUnion`](../src/test/resources/examples/singletonHierarchyUnion) | `api.yaml` | `models/` | Generates intermediate `<Name>Contract` sealed interfaces for single-subtype unions in class trees. |

## Clients (OkHttp, Feign, Ktor, Spring)

| Directory | Spec Input | Key Generated Output | Description |
|---|---|---|---|
| [`apiSecurity`](../src/test/resources/examples/apiSecurity) | `api.yaml` | `client/` | Emits neutral `ApiSecurity.kt` helper resolving authentication headers across client targets. |
| [`deleteRequestBody`](../src/test/resources/examples/deleteRequestBody) | `api.yaml` | `client/`, `models/` | Generates OkHttp client delete methods accepting optional or required request bodies. |
| [`deprecatedOperations`](../src/test/resources/examples/deprecatedOperations) | `api.yaml` | `client/`, `models/` | Emits `@Deprecated` annotations on client methods for deprecated OpenAPI operations. |
| [`directionalEndpoints`](../src/test/resources/examples/directionalEndpoints) | `api.yaml` | `client_*/`, `controller_*/` | Generates multi-target clients and controllers bound to directional request and response models. |
| [`dynamicBaseUrl`](../src/test/resources/examples/dynamicBaseUrl) | `api.yaml` | `client/` | Generates HTTP clients supporting dynamic runtime base URL configuration. |
| [`ktorClient`](../src/test/resources/examples/ktorClient) | `api.yaml` | `client/` | Generates asynchronous Ktor HTTP client classes and request functions. |
| [`multipartClientParts`](../src/test/resources/examples/multipartClientParts) | `api.yaml` | `client/` | Emits multipart request methods with typed JSON parts and binary file attachments. |
| [`okHttpClient`](../src/test/resources/examples/okHttpClient) | `api.yaml` | `client/` | Generates synchronous OkHttp client implementations using Jackson serialization. |
| [`okHttpClientNonNullResponsePayloads`](../src/test/resources/examples/okHttpClientNonNullResponsePayloads) | `api.yaml` | `client/` | Enforces non-null assertions on OkHttp response payload deserialization. |
| [`okHttpClientPostWithoutRequestBody`](../src/test/resources/examples/okHttpClientPostWithoutRequestBody) | `api.yaml` | `client/` | Generates OkHttp POST methods for operations without request bodies. |
| [`openFeignClient`](../src/test/resources/examples/openFeignClient) | `api.yaml` | `client/` | Generates OpenFeign annotated client interfaces and parameter encoders. |
| [`springHttpInterfaceClient`](../src/test/resources/examples/springHttpInterfaceClient) | `api.yaml` | `client/` | Generates Spring HTTP Interface annotated client contracts (`@HttpExchange`). |

## Controllers (Spring, Micronaut, Ktor)

| Directory | Spec Input | Key Generated Output | Description |
|---|---|---|---|
| [`authentication`](../src/test/resources/examples/authentication) | `api.yaml` | `controllers/` | Generates controller interfaces accepting security principal parameters. |
| [`httpStatusCodeRangeDefinition`](../src/test/resources/examples/httpStatusCodeRangeDefinition) | `api.yaml` | `controllers/` | Maps HTTP status code ranges (e.g. `2XX`, `4XX`) to controller responses. |
| [`multiMediaType`](../src/test/resources/examples/multiMediaType) | `api.yaml` | `controllers/` | Generates controller endpoints handling multiple request and response media types. |
| [`multipleRequestMediaTypes`](../src/test/resources/examples/multipleRequestMediaTypes) | `api.yaml` | `controllers/` | Emits separate or overloaded controller methods for multiple request content types. |
| [`pathLevelParameters`](../src/test/resources/examples/pathLevelParameters) | `api.yaml` | `controllers/` | Inherits and resolves shared path-level parameters into controller operations. |
| [`pathParameters`](../src/test/resources/examples/pathParameters) | `api.yaml` | `controllers/` | Maps OpenAPI path parameters to framework-specific path variable annotations. |
| [`queryParameters`](../src/test/resources/examples/queryParameters) | `api.yaml` | `controllers/` | Binds and validates query parameters in controller action methods. |
| [`requestBodyAsArray`](../src/test/resources/examples/requestBodyAsArray) | `api.yaml` | `controllers/` | Generates Ktor controller operations accepting array request payloads. |
| [`springControllerMultipleConsumes`](../src/test/resources/examples/springControllerMultipleConsumes) | `api.yaml` | `controllers/` | Generates Spring controllers routing multiple consumable media types and versions. |
| [`springControllerSse`](../src/test/resources/examples/springControllerSse) | `api.yaml` | `controllers/` | Generates Spring MVC controller endpoints for Server-Sent Events (`text/event-stream`). |
| [`springFormatDateAndDateTime`](../src/test/resources/examples/springFormatDateAndDateTime) | `api.yaml` | `controllers/` | Emits Spring `@DateTimeFormat` annotations on date and date-time parameters. |
| [`tagGrouping`](../src/test/resources/examples/tagGrouping) | `api.yaml` | `controllers/` | Organizes generated controller interfaces by OpenAPI operation tags. |

## Validation & Constraints

| Directory | Spec Input | Key Generated Output | Description |
|---|---|---|---|
| [`jakartaValidationAnnotations`](../src/test/resources/examples/jakartaValidationAnnotations) | `api.yaml` | `models/`, `controllers/` | Emits `jakarta.validation` annotations on models and controller parameters. |
| [`noValidationAnnotations`](../src/test/resources/examples/noValidationAnnotations) | `api.yaml` | `models/` | Generates model classes without any validation annotations. |
| [`optionalVsRequired`](../src/test/resources/examples/optionalVsRequired) | `api.yaml` | `models/` | Enforces Kotlin nullability based on declared OpenAPI required property lists. |
| [`stringConstraints`](../src/test/resources/examples/stringConstraints) | `api.yaml` | `models/` | Emits `@Size` and `@Pattern` constraint annotations on string properties and collections. |
| [`validationAnnotations`](../src/test/resources/examples/validationAnnotations) | `api.yaml` | `models/`, `controllers/` | Emits `javax.validation` annotations and cascades `@Valid` to container elements. |

## OpenAPI 3.1 & Advanced

| Directory | Spec Input | Key Generated Output | Description |
|---|---|---|---|
| [`arrays`](../src/test/resources/examples/arrays) | `api.yaml` | `models/`, `controllers/` | Generates typed list and set collections with array item schema constraints. |
| [`binary`](../src/test/resources/examples/binary) | `api.yaml` | `models/`, `controllers/` | Handles `application/octet-stream` binary payloads in client and controller targets. |
| [`boundedModelNameCollisions`](../src/test/resources/examples/boundedModelNameCollisions) | `api.yaml` | `models/`, `controllers/` | Disambiguates naming collisions between generated models and standard library classes. |
| [`byteArrayStream`](../src/test/resources/examples/byteArrayStream) | `api.yaml` | `client/`, `controllers/`, `models/` | Generates streaming `ByteArray` and `InputStream` endpoints for binary data. |
| [`cookieParameters`](../src/test/resources/examples/cookieParameters) | `api.yaml` | `client/`, `controllers/`, `models/` | Binds and sends HTTP cookie parameters in client and controller interfaces. |
| [`dependenciesGradle`](../src/test/resources/examples/dependenciesGradle) | — | `dependencies` | Emits Gradle dependency notation for libraries required by generated source code. |
| [`dependenciesMaven`](../src/test/resources/examples/dependenciesMaven) | — | `dependencies` | Emits Maven dependency notation for libraries required by generated source code. |
| [`externalReferences`](../src/test/resources/examples/externalReferences) | Multiple specs | `aggressive/`, `targeted/`, `relativeSchemaDocument/` | Resolves `$ref` pointers to external specification files across resolution modes. |
| [`githubApi`](../src/test/resources/examples/githubApi) | `api.yaml` | `controllers/`, `models/` | Generates models and endpoints for complex real-world OpenAPI specifications (GitHub API). |
| [`jsonSchemaConversion`](../src/test/resources/examples/jsonSchemaConversion) | Multiple specs | `eventType/models/` | Converts plain JSON Schema documents and dialect manifests into OpenAPI 3.1 specifications. |
| [`multipartJson`](../src/test/resources/examples/multipartJson) | `api.yaml` | `client/`, `models/` | Handles mixed multipart requests containing JSON models and file streams. |
| [`multipartUpload`](../src/test/resources/examples/multipartUpload) | `api.yaml` | `client/`, `controllers/`, `models/` | Generates file upload endpoints using standard form multipart specifications. |
| [`openapi310`](../src/test/resources/examples/openapi310) | `api.yaml` | `models/` | Generates models from OpenAPI 3.1 specifications supporting type arrays and nullability. |
| [`queryOperation`](../src/test/resources/examples/queryOperation) | `api.yaml` | `client/`, `controllers/`, `models/` | Generates client and controller methods for OpenAPI 3.2 `QUERY` HTTP operations. |
| [`webhook`](../src/test/resources/examples/webhook) | `api.yaml` | `models/` | Generates data models and handlers for OpenAPI 3.1 incoming webhook definitions. |
