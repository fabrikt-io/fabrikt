package com.cjbooms.fabrikt.cli

import com.cjbooms.fabrikt.VersionCatalogLibraries
import com.cjbooms.fabrikt.generators.JakartaAnnotations
import com.cjbooms.fabrikt.generators.JavaxValidationAnnotations
import com.cjbooms.fabrikt.generators.NoValidationAnnotations
import com.cjbooms.fabrikt.generators.ValidationAnnotations
import com.cjbooms.fabrikt.generators.dependencies.DependencyNotation
import com.cjbooms.fabrikt.generators.dependencies.DependencyNotation.Companion.dependencyOf
import com.cjbooms.fabrikt.generators.dependencies.DependencyNotation.Scope.COMPILE
import com.cjbooms.fabrikt.generators.dependencies.MaybeRequiringDependencies
import com.cjbooms.fabrikt.model.JacksonAnnotations
import com.cjbooms.fabrikt.model.KotlinxSerializationAnnotations
import com.cjbooms.fabrikt.model.SerializationAnnotations

enum class GeneratedVisibility {
    PUBLIC,
    INTERNAL,
}

enum class CodeGenerationType(
    val description: String,
) {
    HTTP_MODELS(
        "Jackson annotated data classes to represent the schema objects defined in the input.",
    ),
    CONTROLLERS(
        "Spring / Micronaut / Ktor HTTP controllers for each of the endpoints defined in the input.",
    ),
    CLIENT(
        "Simple http rest client.",
    ),
    QUARKUS_REFLECTION_CONFIG(
        "This options generates the reflection-config.json file for quarkus integration projects",
    ),
    ;

    override fun toString() = "`${super.toString()}` - $description"
}

enum class ClientCodeGenOptionType(
    private val description: String,
) : MaybeRequiringDependencies {
    SUSPEND_MODIFIER("This option adds the suspend modifier to the generated client functions (only for OpenFeign clients)") {
        override fun requiredDependencies(): List<DependencyNotation> =
            listOf(
                COMPILE.dependencyOf(VersionCatalogLibraries.kotlinx_coroutines_core),
            )
    },
    SPRING_RESPONSE_ENTITY_WRAPPER(
        "This option adds the Spring-ResponseEntity generic around the response to be able to get response headers and status (only for OpenFeign clients).",
    ) {
        override fun requiredDependencies(): List<DependencyNotation> =
            listOf(
                COMPILE.dependencyOf(VersionCatalogLibraries.spring_web),
            )
    },
    SPRING_CLOUD_OPENFEIGN_STARTER_ANNOTATION("This option adds the @FeignClient annotation to generated client interface") {
        override fun requiredDependencies(): List<DependencyNotation> =
            listOf(
                COMPILE.dependencyOf(VersionCatalogLibraries.spring_cloud_starter_openfeign),
            )
    },
    GROUP_BY_TAG("This option groups clients based on the first tag rather than paths"),
    AGGREGATE_CLIENT("Generates one class in the base package with a property for each generated client"),
    OKHTTP_NON_NULL_RESPONSE_PAYLOADS(
        "This option makes ApiResponse.data non-null. Responses declared with a body must return one: a missing body, or one that deserializes to null, throws ApiException. An operation that declares both a body response and an empty success response (e.g. 200 and 204) throws on the empty success. Binary responses return an empty ByteArray for an empty body (only for OkHttp clients)",
    ),
    RESPONSE_MEDIA_TYPE_FUNCTIONS(
        "This option adds, for each operation whose success responses declare a different JSON schema per media type, one function per media type. The function always sends that media type as the Accept header and returns that schema's type instead of JsonNode. Its name is the operation's function name plus the media subtype, e.g. getItemsVndCustomJson for application/vnd.custom+json (only for OkHttp, OpenFeign and Spring HTTP Interface clients)",
    ),
    DYNAMIC_BASE_URL(
        "This option makes ApiConfiguration.basePath empty, allowing you to set the base URL at runtime (only for Ktor clients)",
    ),
    SPRING_URI_BUILDER_FACTORY(
        "Adds a UriBuilderFactory argument to each operation for choosing the base URL per call (only for Spring HTTP Interface clients).",
    ),
    OPENAPI_SECURITY(
        "Emits a scheme-agnostic security declaration (scheme dictionary, per-operation requirements) and a single header resolver",
    ),
    ;

    override fun toString() = "`${super.toString()}` - $description"

    override fun requiredDependencies(): List<DependencyNotation> = listOf()

    companion object {
        const val DEFAULT_OPEN_FEIGN_CLIENT_NAME = "fabrikt-client"
    }
}

enum class ClientCodeGenTargetType(
    val description: String,
) : MaybeRequiringDependencies {
    OK_HTTP("Generate OkHttp client.") {
        override fun requiredDependencies(): List<DependencyNotation> =
            listOf(
                COMPILE.dependencyOf(VersionCatalogLibraries.okhttp),
            )
    },
    OPEN_FEIGN("Generate OpenFeign client.") {
        override fun requiredDependencies(): List<DependencyNotation> =
            listOf(
                COMPILE.dependencyOf(VersionCatalogLibraries.feign_core),
            )
    },
    SPRING_HTTP_INTERFACE("Generate Spring HTTP Interface.") {
        override fun requiredDependencies(): List<DependencyNotation> =
            listOf(
                COMPILE.dependencyOf(VersionCatalogLibraries.spring_web),
            )
    },
    KTOR("Generate Ktor client.") {
        override fun requiredDependencies(): List<DependencyNotation> =
            listOf(
                COMPILE.dependencyOf(VersionCatalogLibraries.ktor_client_core),
                COMPILE.dependencyOf(VersionCatalogLibraries.ktor_client_content_negotiation),
            )
    },
    ;

    override fun toString() = "`${super.toString()}` - $description"

    override fun requiredDependencies(): List<DependencyNotation> = listOf()

    companion object {
        val default = OK_HTTP
    }
}

enum class ModelCodeGenOptionType(
    val description: String,
) : MaybeRequiringDependencies {
    EXCLUDE_READ_ONLY("Exclude readOnly properties and honour requiredness of retained writeOnly properties"),
    EXCLUDE_WRITE_ONLY("Exclude writeOnly properties and honour requiredness of retained readOnly properties"),
    REQUEST_RESPONSE_MODELS("Generate separate Request and Response model sets, excluding readOnly and writeOnly properties respectively"),
    SHARED_COMPOSITION_CONTRACTS("Expose explicitly included object schemas through shared Kotlin interfaces"),
    SEALED_CLASSES_FOR_ALL_OF(
        "Generate sealed classes for discriminated allOf parents. Default; takes precedence over OPEN_CLASSES_FOR_ALL_OF",
    ),
    OPEN_CLASSES_FOR_ALL_OF(
        "Generate open classes for all discriminated allOf parents with Jackson 2 or 3; ignored for kotlinx.serialization. " +
            "Exhaustive when expressions may need else branches.",
    ),
    X_EXTENSIBLE_ENUMS("This option treats x-extensible-enums as enums"),
    JAVA_SERIALIZATION("This option adds Java Serializable interface to the generated models"),
    QUARKUS_REFLECTION(
        "This option adds @RegisterForReflection to the generated models. Requires dependency \"'io.quarkus:quarkus-core:+\"",
    ) {
        override fun requiredDependencies(): List<DependencyNotation> =
            listOf(
                COMPILE.dependencyOf(VersionCatalogLibraries.quarkus_core),
            )
    },
    MICRONAUT_INTROSPECTION(
        "This option adds @Introspected to the generated models. Requires dependency \"'io.micronaut:micronaut-core:+\"",
    ) {
        override fun requiredDependencies(): List<DependencyNotation> =
            listOf(
                COMPILE.dependencyOf(VersionCatalogLibraries.micronaut_core),
            )
    },
    MICRONAUT_REFLECTION(
        "This option adds @ReflectiveAccess to the generated models. Requires dependency \"'io.micronaut:micronaut-core:+\"",
    ) {
        override fun requiredDependencies(): List<DependencyNotation> =
            listOf(
                COMPILE.dependencyOf(VersionCatalogLibraries.micronaut_core),
            )
    },
    MICRONAUT_SERDEABLE(
        "This option adds @Serdeable to the generated models. Requires dependency \"'io.micronaut.serde:micronaut-serde-jackson:+\"",
    ) {
        override fun requiredDependencies(): List<DependencyNotation> =
            listOf(
                COMPILE.dependencyOf(VersionCatalogLibraries.micronaut_serde_jackson),
            )
    },
    INCLUDE_COMPANION_OBJECT("This option adds a companion object to the generated models."),
    NON_NULL_MAP_VALUES(
        "This option makes map values non-null. The default (since v15) and most spec compliant is make map values nullable",
    ),
    FAULT_TOLERANT_ENUMS(
        "This option adds an UNRECOGNIZED enum entry as a fallback for unmapped values, preventing deserialization exceptions. If jackson is used, the deserialization option **READ_UNKNOWN_ENUM_VALUES_USING_DEFAULT_VALUE** will need to be enabled as well",
    ),
    FAULT_TOLERANT_OPEN_ENUMS(
        "This option converts the \"open enum\" pattern (an `anyOf` combining a string enum with an open `type: string`) into a fault-tolerant enum, i.e. an enum carrying the declared values plus an UNRECOGNIZED fallback, instead of collapsing the type to a plain `String`. Behaves like FAULT_TOLERANT_ENUMS for the affected enums",
    ),
    ;

    override fun toString() = "`${super.toString()}` - $description"

    override fun requiredDependencies(): List<DependencyNotation> = listOf()
}

enum class ControllerCodeGenOptionType(
    val description: String,
) : MaybeRequiringDependencies {
    SUSPEND_MODIFIER("This option adds the suspend modifier to the generated controller functions") {
        override fun requiredDependencies(): List<DependencyNotation> =
            listOf(
                COMPILE.dependencyOf(VersionCatalogLibraries.kotlinx_coroutines_core),
            )
    },
    AUTHENTICATION("This option adds the authentication parameter to the generated controller functions"),
    GROUP_BY_TAG("This option groups controllers based on the first tag rather than paths"),
    COMPLETION_STAGE(
        "This option makes generated controller functions have Type CompletionStage<T> (works only with Spring Controller generator). Can be overridden per operation using the OpenAPI extension `x-async-support: true|false`",
    ),
    SSE_EMITTER("This option makes generated controller functions have Type SseEmitter (works only with Spring Controller generator)"),
    WEBFLUX_FILE_PARTS("Use `FilePart` for binary multipart uploads in Spring WebFlux controllers. Defaults to `MultipartFile`"),
    RESPONSE_MEDIA_TYPE_VERSIONS(
        "This option emits one abstract method per API version for an operation whose success responses are versioned variants of a single media type (keys carrying a `version` parameter), each with a narrow `produces` and `@RequestMapping(version = \"...\")` (works only with Spring Controller generator)",
    ),
    KTOR_OPERATION_METADATA_ON(
        "Emits OperationMetadata, OperationMetadataKey, ApplicationCall.operationMetadata, and attaches per-operation metadata to Ktor Route.attributes (works only with Ktor Controller generator)",
    ),
    KTOR_OPERATION_METADATA_OFF(
        "Disables Ktor operation metadata generation. Default; takes precedence over KTOR_OPERATION_METADATA_ON (works only with Ktor Controller generator)",
    ),
    KTOR_WRAP_ROUTE_ON(
        "Adds a wrapRoute parameter to generated Ktor *Routes functions to wrap each route with custom logic such as authentication or plugins; implies KTOR_OPERATION_METADATA_ON (works only with Ktor Controller generator)",
    ),
    KTOR_WRAP_ROUTE_OFF(
        "Disables the wrapRoute parameter on generated Ktor *Routes functions. Default; takes precedence over KTOR_WRAP_ROUTE_ON (works only with Ktor Controller generator)",
    ),
    ;

    override fun toString() = "`${super.toString()}` - $description"

    override fun requiredDependencies(): List<DependencyNotation> = emptyList()
}

enum class ControllerCodeGenTargetType(
    val description: String,
) : MaybeRequiringDependencies {
    SPRING("Generate for Spring framework.") {
        override fun requiredDependencies(): List<DependencyNotation> =
            listOf(
                COMPILE.dependencyOf(VersionCatalogLibraries.spring_webmvc),
            )
    },
    MICRONAUT("Generate for Micronaut framework.") {
        override fun requiredDependencies(): List<DependencyNotation> =
            listOf(
                COMPILE.dependencyOf(VersionCatalogLibraries.micronaut_http),
                COMPILE.dependencyOf(VersionCatalogLibraries.micronaut_security),
            )
    },
    KTOR("Generate for Ktor server.") {
        override fun requiredDependencies(): List<DependencyNotation> =
            listOf(
                COMPILE.dependencyOf(VersionCatalogLibraries.ktor_server_core),
            )
    },
    ;

    override fun toString() = "`${super.toString()}` - $description"

    override fun requiredDependencies(): List<DependencyNotation> = emptyList()

    companion object {
        val default = SPRING
    }
}

enum class CodeGenTypeOverride(
    val description: String,
) : MaybeRequiringDependencies {
    DATETIME_AS_INSTANT("Use `Instant` as the datetime type. Defaults to `OffsetDateTime`"),
    DATETIME_AS_LOCALDATETIME("Use `LocalDateTime` as the datetime type. Defaults to `OffsetDateTime`"),
    DATETIME_AS_OFFSETDATETIME("Use `OffsetDateTime` as the datetime type. Default for Jackson"),
    BYTE_AS_STRING("Ignore string format `byte` and use `String` as the type"),
    BYTE_AS_BYTEARRAY("Use `ByteArray` as the byte type. Default"),
    BINARY_AS_STRING("Ignore string format `binary` and use `String` as the type"),
    BINARY_AS_BYTEARRAY("Use `ByteArray` as the binary type. Default"),
    URI_AS_STRING("Ignore string format `uri` and use `String` as the type"),
    URI_AS_URI("Use `java.net.URI` as the uri type. Default"),
    UUID_AS_STRING("Ignore string format `uuid` and use `String` as the type"),
    UUID_AS_UUID("Use `java.util.UUID` as the uuid type. Default"),
    UUID_AS_KOTLIN_UUID(
        "Use `kotlin.uuid.Uuid` for `uuid` (stable in Kotlin 2.4). Jackson needs a serializer and deserializer. Spring controllers need a converter for request parameters",
    ),
    DATE_AS_STRING("Ignore string format `date` and use `String` as the type"),
    DATE_AS_LOCALDATE("Use `java.time.LocalDate` as the date type. Default for Jackson"),
    DATE_AS_KOTLINXLOCALDATE("Use `kotlinx.datetime.LocalDate` as the date type. Default for kotlinx.serialization"),
    TIME_AS_STRING("Use `String` for the `time` format. Default"),
    TIME_AS_OFFSETTIME("Use `java.time.OffsetTime` for the `time` format and preserve the UTC offset"),
    TIME_AS_LOCALTIME("Use `java.time.LocalTime` for offset-free times. The type discards any offset information"),
    DATETIME_AS_STRING("Ignore string format `date-time` and use `String` as the type"),
    BYTEARRAY_AS_INPUTSTREAM("Use `InputStream` as ByteArray type. Defaults to `ByteArray`"),
    ANY_AS_JSONELEMENT(
        "Use `kotlinx.serialization.json.JsonElement` for untyped (any) schemas and `JsonObject` for untyped objects. Requires the KOTLINX_SERIALIZATION serialization library. Default for kotlinx.serialization",
    ),
    ANY_AS_ANY("Use `Any` as the untyped (any) type. Default for Jackson"),
    ;

    override fun toString() = "`${super.toString()}` - $description"

    override fun requiredDependencies(): List<DependencyNotation> = emptyList()
}

enum class OutputOptionType(
    val description: String,
) {
    ADD_FILE_DISCLAIMER("This option adds a disclaimer to the generated files."),
    ADD_GENERATED_ANNOTATION("Annotate generated types and top-level functions with javax.annotation.processing.Generated."),
    ;

    override fun toString() = "`${super.toString()}` - $description"
}

enum class ValidationLibrary(
    val description: String,
    val annotations: ValidationAnnotations,
) : MaybeRequiringDependencies {
    JAVAX_VALIDATION(
        "Use `javax.validation` annotations in generated model classes",
        JavaxValidationAnnotations,
    ) {
        override fun requiredDependencies(): List<DependencyNotation> =
            listOf(
                COMPILE.dependencyOf(VersionCatalogLibraries.validation_api),
            )
    },
    JAKARTA_VALIDATION(
        "Use `jakarta.validation` annotations in generated model classes (default)",
        JakartaAnnotations,
    ) {
        override fun requiredDependencies(): List<DependencyNotation> =
            listOf(
                COMPILE.dependencyOf(VersionCatalogLibraries.jakarta_validation_api),
            )
    },
    NO_VALIDATION("Use no validation annotations in generated model classes", NoValidationAnnotations),
    ;

    override fun toString() = "`${super.toString()}` - $description"

    override fun requiredDependencies(): List<DependencyNotation> = emptyList()

    companion object {
        val default = JAKARTA_VALIDATION
    }
}

enum class InstantLibrary(
    val description: String,
) : MaybeRequiringDependencies {
    KOTLINX_INSTANT("Use `kotlinx.datetime` Instant in generated classes") {
        override fun requiredDependencies(): List<DependencyNotation> =
            listOf(
                COMPILE.dependencyOf(VersionCatalogLibraries.kotlinx_datetime),
            )
    },
    KOTLIN_TIME_INSTANT("Use `kotlin.time` Instant in generated classes (default)"),
    ;

    override fun toString() = "`${super.toString()}` - $description"

    override fun requiredDependencies(): List<DependencyNotation> = emptyList()

    companion object {
        val default = KOTLIN_TIME_INSTANT
    }
}

enum class ExternalReferencesResolutionMode(
    val description: String,
) {
    TARGETED("Generate referenced schemas and their polymorphic subtypes from external API files."),
    AGGRESSIVE("Referencing any schema in an external API file triggers generation of every external schema in that file."),
    ;

    override fun toString() = "`${super.toString()}` - $description"

    companion object {
        val default = TARGETED
    }
}

enum class SerializationLibrary(
    val description: String,
    val serializationAnnotations: SerializationAnnotations,
) : MaybeRequiringDependencies {
    @Deprecated("Use JACKSON_2 instead")
    JACKSON("Use Jackson 2 for serialization and deserialization", JacksonAnnotations) {
        override fun requiredDependencies(): List<DependencyNotation> = JACKSON_2.requiredDependencies()
    },
    JACKSON_2("Use Jackson 2 for serialization and deserialization", JacksonAnnotations) {
        override fun requiredDependencies(): List<DependencyNotation> =
            listOf(
                COMPILE.dependencyOf(VersionCatalogLibraries.jackson_core),
                COMPILE.dependencyOf(VersionCatalogLibraries.jackson_databind),
                COMPILE.dependencyOf(VersionCatalogLibraries.jackson_module_kotlin),
            )
    },
    JACKSON_3("Use Jackson 3 for serialization and deserialization", JacksonAnnotations) {
        override fun requiredDependencies(): List<DependencyNotation> =
            listOf(
                COMPILE.dependencyOf(VersionCatalogLibraries.jackson3_databind),
                COMPILE.dependencyOf(VersionCatalogLibraries.jackson3_module_kotlin),
            )
    },
    KOTLINX_SERIALIZATION(
        "Use kotlinx.serialization for serialization and deserialization",
        KotlinxSerializationAnnotations,
    ) {
        override fun requiredDependencies(): List<DependencyNotation> =
            listOf(
                COMPILE.dependencyOf(VersionCatalogLibraries.kotlinx_serialization_json),
            )
    },
    ;

    val isJackson: Boolean
        get() = this != KOTLINX_SERIALIZATION

    override fun toString() = "`${super.toString()}` - $description"

    override fun requiredDependencies(): List<DependencyNotation> = emptyList()

    companion object {
        val default = JACKSON_3
    }
}

enum class AdditionalPropertiesMode(
    val description: String,
) {
    ONLY_WHEN_REQUESTED("Use additional properties only when declared by the schema"),
    UNLESS_EXPLICITLY_DISABLED("Allow additional properties unless explicitly disabled by the schema"),
    ;

    override fun toString() = "`${super.toString()}` - $description"

    companion object {
        val default = ONLY_WHEN_REQUESTED
    }
}

enum class JacksonNullabilityMode(
    val description: String,
) {
    NONE("Default Jackson behaviour"),
    ENFORCE_OPTIONAL_NON_NULL("Omit null values for optional non-null fields"),
    ENFORCE_REQUIRED_NULLABLE("Include null values for required nullable fields"),
    STRICT("Combines `ENFORCE_OPTIONAL_NON_NULL` and `ENFORCE_REQUIRED_NULLABLE` for strictest contract enforcement"),
    ;

    override fun toString() = "`${super.toString()}` - $description"

    companion object {
        val default = NONE
    }
}

enum class DependenciesGenerationMode(
    val description: String,
) {
    NONE("No extra (dependencies) file is generated."),
    GRADLE_NOTATION(
        "Dependencies file is generated with gradle notation (expected to be placed inside dependencies {} block in build.gradle(.kts)",
    ),
    MAVEN_NOTATION(
        "Dependencies file is generated with maven notation (expected to be placed inside <dependencies></dependencies> tags in pom.xml)",
    ),
    ;

    override fun toString() = "`${super.toString()}` - $description"
}
