package com.cjbooms.fabrikt.cli

import com.beust.jcommander.IStringConverter
import com.beust.jcommander.IValueValidator
import com.beust.jcommander.JCommander
import com.beust.jcommander.Parameter
import com.beust.jcommander.ParameterException
import com.beust.jcommander.converters.PathConverter
import com.cjbooms.fabrikt.model.Destinations
import com.cjbooms.fabrikt.util.NormalisedString.isValidJavaPackage
import com.cjbooms.fabrikt.util.toUpperCase
import java.nio.file.InvalidPathException
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.system.exitProcess

class CodeGenArgs {
    companion object {
        private const val DEFAULT_API_FILE_NAME = "api.yaml"
        const val DEFAULT_API_FILE: String = "./$DEFAULT_API_FILE_NAME"

        fun parse(args: Array<String>): CodeGenArgs {
            val codeGenArgs = CodeGenArgs()
            val parser: JCommander =
                JCommander
                    .newBuilder()
                    .addObject(codeGenArgs)
                    .build()
            parser.usageFormatter = MarkdownUsageFormatter(parser)
            parser.parse(*args)

            if (codeGenArgs.jsonSchemaRootName != null && codeGenArgs.jsonSchemaFile == null) {
                throw ParameterException(
                    "--json-schema-root-name requires --json-schema-file.",
                )
            }
            if (codeGenArgs.jsonSchemaFile != null && codeGenArgs.apiFile != DEFAULT_API_FILE) {
                throw ParameterException(
                    "--api-file and --json-schema-file cannot be combined; --json-schema-file already " +
                        "supplies the primary input.",
                )
            }

            if (codeGenArgs.printUsage) {
                parser.usage()
                exitProcess(0)
            }
            return codeGenArgs
        }
    }

    @Parameter(
        names = ["--help"],
        help = true,
    )
    var printUsage: Boolean = false

    @Parameter(
        names = ["--output-directory"],
        description = "Allows the generation dir to be overridden. Defaults to current dir",
        converter = com.cjbooms.fabrikt.cli.PathConverter::class,
    )
    var outputDirectory: Path = Paths.get(".")

    @Parameter(
        names = ["--base-package"],
        description = "The base package which all code will be generated under.",
        required = true,
        validateValueWith = [PackageNameValidator::class],
    )
    lateinit var basePackage: String

    @Parameter(
        names = ["--api-file"],
        description =
            "This must be a valid Open API v3 spec. All code generation will be based off this input. " +
                "Accepts either a local file path or a resolvable http(s) URL.",
    )
    var apiFile: String = DEFAULT_API_FILE

    @Parameter(
        names = ["--api-fragment"],
        description =
            "A partial Open API v3 fragment, to be combined with the primary API for code generation purposes. " +
                "Accepts either a local file path or a resolvable http(s) URL.",
    )
    var apiFragments: List<String> = emptyList()

    @Parameter(
        names = ["--json-schema-file"],
        description =
            "Use a JSON Schema document (draft-04 through 2020-12) as the primary input instead of " +
                "--api-file, converting it to an OpenAPI 3.1 document before generation. Accepts either a " +
                "local file path or a resolvable http(s) URL, optionally with a trailing '#/json/pointer' " +
                "fragment (RFC 6901) selecting the schema nested inside a larger resource such as a Nakadi " +
                "EventType manifest — e.g. 'manifest.yaml#/spec/schemaObject'. An empty fragment " +
                "('manifest.yaml#') or no fragment treats the whole file as a bare JSON Schema document. " +
                "Cannot be combined with --api-file.",
    )
    var jsonSchemaFile: String? = null

    @Parameter(
        names = ["--json-schema-root-name"],
        description =
            "Name for the schema generated from a JSON Schema's own top-level properties, used with " +
                "--json-schema-file. Defaults to the schema's 'title', then the resource's " +
                "'/metadata/name', then 'Schema' with a warning if neither is present.",
    )
    var jsonSchemaRootName: String? = null

    @Parameter(
        names = ["--auth"],
        description =
            "Authorization header(s) sent when fetching a remote --api-file, --api-fragment, or " +
                "remote `\$ref`. Repeatable, format 'Name: value'. Value may contain `\${ENV_VAR}` placeholders, " +
                "name an env var, or contain !cmd (at start or after whitespace) to run a shell command and " +
                "substitute its trimmed stdout (e.g. --auth \"Authorization: Bearer !generate-fresh-auth-token\").",
    )
    var auth: List<String> = emptyList()

    @Parameter(
        names = ["--targets"],
        description = "Targets are the parts of the application that you want to be generated.",
        converter = CodeGenerationTypesConverter::class,
    )
    var targets: Set<CodeGenerationType> = emptySet()

    @Parameter(
        names = ["--output-opts"],
        description = "Select options for the output.",
        converter = OutputOptionConverter::class,
    )
    var outputOptions: Set<OutputOptionType> = emptySet()

    @Parameter(
        names = ["--visibility"],
        description = "Visibility of generated models, clients, controllers and supporting declarations. Defaults to PUBLIC.",
        converter = GeneratedVisibilityConverter::class,
    )
    var visibility: GeneratedVisibility = GeneratedVisibility.PUBLIC

    @Parameter(
        names = ["--http-controller-opts"],
        description = "Select the options for the controllers that you want to be generated.",
        converter = ControllerCodeGenOptionConverter::class,
    )
    var controllerOptions: Set<ControllerCodeGenOptionType> = emptySet()

    @Parameter(
        names = ["--http-controller-target"],
        description =
            "Optionally select the target framework for the controllers that you want to be generated. " +
                "Defaults to Spring Controllers",
        converter = ControllerCodeGenTargetConverter::class,
    )
    var controllerTarget: ControllerCodeGenTargetType = ControllerCodeGenTargetType.SPRING

    @Parameter(
        names = ["--http-model-opts"],
        description = "Select the options for the http models that you want to be generated.",
        converter = ModelCodeGenOptionConverter::class,
    )
    var modelOptions: Set<ModelCodeGenOptionType> = emptySet()

    @Parameter(
        names = ["--http-model-additional-annotations"],
        description =
            "Repeatable fully qualified annotation class name to add to generated HTTP model types. " +
                "Only annotations without arguments are supported.",
    )
    var modelAdditionalAnnotations: List<String> = emptyList()

    @Parameter(
        names = ["--http-model-suffix"],
        description = "Specify custom suffix for all generated model classes. Defaults to no suffix.",
    )
    var modelSuffix: String = ""

    @Parameter(
        names = ["--http-client-opts"],
        description = "Select the options for the http client code that you want to be generated.",
        converter = ClientCodeGenOptionConverter::class,
    )
    var clientOptions: Set<ClientCodeGenOptionType> = emptySet()

    @Parameter(
        names = ["--aggregate-client-name"],
        description = "Set the class name for AGGREGATE_CLIENT. The default comes from info.title with the Client suffix.",
    )
    var aggregateClientName: String? = null

    @Parameter(
        names = ["--client-common-package"],
        description = "Share OkHttp exception types and Ktor result types in this package. Defaults to the client package.",
        validateValueWith = [PackageNameValidator::class],
    )
    var clientCommonPackage: String? = null

    @Parameter(
        names = ["--http-client-target"],
        description = "Optionally select the target client that you want to be generated. Defaults to OK_HTTP",
        converter = ClientCodeGenTargetConverter::class,
    )
    var clientTarget: ClientCodeGenTargetType = ClientCodeGenTargetType.OK_HTTP

    @Parameter(
        names = ["--openfeign-client-name"],
        description = "Specify openfeign client name for spring-cloud-starter-openfeign. Defaults to 'fabrikt-client'.",
    )
    var openfeignClientName: String = ClientCodeGenOptionType.DEFAULT_OPEN_FEIGN_CLIENT_NAME

    @Parameter(
        names = ["--operation-id-transform"],
        description =
            "Regex replacement applied to every operationId before it becomes a generated function name, " +
                "format '<regex>:<replacement>'. Applies to clients and controllers. E.g. '.*_:' strips a prefix " +
                "through the last underscore; '^V2_(.*):v2$1' rewrites a prefix.",
        converter = OperationIdTransformConverter::class,
    )
    var operationIdTransform: Pair<Regex, String>? = null

    @Parameter(
        names = ["--src-path"],
        description = "Allows the path for generated source files to be overridden. Defaults to `src/main/kotlin`",
        converter = PathConverter::class,
    )
    var srcPath: Path = Destinations.MAIN_KT_SOURCE

    @Parameter(
        names = ["--resources-path"],
        description = "Allows the path for generated resources to be overridden. Defaults to `src/main/resources`",
        converter = PathConverter::class,
    )
    var resourcesPath: Path = Destinations.MAIN_RESOURCES

    @Parameter(
        names = ["--type-overrides"],
        description = "Specify non-default kotlin types for certain OAS types. For example, generate `Instant` instead of `OffsetDateTime`",
        converter = TypeCodeGenOptionsConverter::class,
    )
    var typeOverrides: Set<CodeGenTypeOverride> = emptySet()

    @Parameter(
        names = ["--custom-type-mapping"],
        description =
            "Map an OpenAPI type and format to a Kotlin type. Use type:format=KotlinFqcn. " +
                "For a schema without a format, use type:=KotlinFqcn. Optionally add " +
                ";kotlinx=SerializerFqcn for kotlinx.serialization.",
        converter = CustomTypeMappingConverter::class,
    )
    var customTypeMappings: List<CustomTypeMapping> = emptyList()

    @Parameter(
        names = ["--schema-type-mapping"],
        description =
            "Map a named schema in components/schemas that Fabrikt generates no class for, such as a string id, to a Kotlin type. " +
                "Use SchemaName=KotlinFqcn. Fabrikt uses the Kotlin type wherever the schema is referenced. " +
                "Optionally add ;kotlinx=SerializerFqcn for kotlinx.serialization. Takes precedence over --custom-type-mapping. " +
                "Generated clients send the type's toString() as a path, query or header value. A server needs a converter from String. " +
                "Fabrikt adds no constraint annotations from the schema, such as minimum or pattern. The Kotlin type must enforce them.",
        converter = SchemaTypeMappingConverter::class,
    )
    var schemaTypeMappings: List<SchemaTypeMapping> = emptyList()

    @Parameter(
        names = ["--validation-library"],
        description = "Specify which validation library to use for annotations in generated model classes. Default: JAKARTA_VALIDATION",
        converter = ValidationLibraryOptionConverter::class,
    )
    var validationLibrary: ValidationLibrary = ValidationLibrary.JAKARTA_VALIDATION

    @Parameter(
        names = ["--external-ref-resolution"],
        description = "Specify to which degree referenced schemas from external files are included in model generation. Default: TARGETED",
        converter = ExternalReferencesResolutionModeConverter::class,
    )
    var externalRefResolutionMode: ExternalReferencesResolutionMode = ExternalReferencesResolutionMode.TARGETED

    @Parameter(
        names = ["--serialization-library"],
        description = "Specify which serialization library to use for annotations in generated model classes. Default: JACKSON_3",
        converter = SerializationLibraryOptionConverter::class,
    )
    var serializationLibrary: SerializationLibrary = SerializationLibrary.default

    @Parameter(
        names = ["--instant-library"],
        description =
            "Specify which Instant library to use in generated model classes for kotlinx.serialization. " +
                "Default: KOTLIN_TIME_INSTANT",
        converter = InstantOptionConverter::class,
    )
    var instantLibrary: InstantLibrary = InstantLibrary.default

    @Parameter(
        names = ["--jackson-nullability-mode"],
        description = "Configure advanced handling when serializing null values with Jackson. Default: NONE",
        converter = JacksonNullabilityModeOptionConverter::class,
    )
    var jacksonNullabilityMode: JacksonNullabilityMode = JacksonNullabilityMode.NONE

    @Parameter(
        names = ["--additional-properties"],
        description =
            "Control undeclared object properties when additionalProperties is absent. " +
                "UNLESS_EXPLICITLY_DISABLED follows the specification's default for absent additionalProperties. " +
                "Default: ONLY_WHEN_REQUESTED for generated-output compatibility",
        converter = AdditionalPropertiesModeConverter::class,
    )
    var additionalProperties: AdditionalPropertiesMode = AdditionalPropertiesMode.default

    @Parameter(
        names = ["--dependencies-generation-mode"],
        description = "Configure generation of file containing dependencies of the generated source code. Default: NONE",
        converter = DependenciesGenerationModeConverter::class,
    )
    var dependenciesGenerationMode: DependenciesGenerationMode = DependenciesGenerationMode.NONE
}

class CodeGenerationTypesConverter : IStringConverter<CodeGenerationType> {
    override fun convert(value: String): CodeGenerationType = convertToEnumValue(value)
}

class ControllerCodeGenOptionConverter : IStringConverter<ControllerCodeGenOptionType> {
    override fun convert(value: String): ControllerCodeGenOptionType = convertToEnumValue(value)
}

class ControllerCodeGenTargetConverter : IStringConverter<ControllerCodeGenTargetType> {
    override fun convert(value: String): ControllerCodeGenTargetType = convertToEnumValue(value)
}

class OutputOptionConverter : IStringConverter<OutputOptionType> {
    override fun convert(value: String): OutputOptionType = convertToEnumValue(value)
}

class ModelCodeGenOptionConverter : IStringConverter<ModelCodeGenOptionType> {
    override fun convert(value: String): ModelCodeGenOptionType = convertToEnumValue(value)
}

class ClientCodeGenOptionConverter : IStringConverter<ClientCodeGenOptionType> {
    override fun convert(value: String): ClientCodeGenOptionType = convertToEnumValue(value)
}

class GeneratedVisibilityConverter : IStringConverter<GeneratedVisibility> {
    override fun convert(value: String): GeneratedVisibility = convertToEnumValue(value)
}

class ClientCodeGenTargetConverter : IStringConverter<ClientCodeGenTargetType> {
    override fun convert(value: String): ClientCodeGenTargetType = convertToEnumValue(value)
}

class ValidationLibraryOptionConverter : IStringConverter<ValidationLibrary> {
    override fun convert(value: String): ValidationLibrary = convertToEnumValue(value)
}

class InstantOptionConverter : IStringConverter<InstantLibrary> {
    override fun convert(value: String): InstantLibrary = convertToEnumValue(value)
}

class TypeCodeGenOptionsConverter : IStringConverter<CodeGenTypeOverride> {
    override fun convert(value: String): CodeGenTypeOverride = convertToEnumValue(value)
}

class ExternalReferencesResolutionModeConverter : IStringConverter<ExternalReferencesResolutionMode> {
    override fun convert(value: String): ExternalReferencesResolutionMode = convertToEnumValue(value)
}

class SerializationLibraryOptionConverter : IStringConverter<SerializationLibrary> {
    override fun convert(value: String): SerializationLibrary = convertToEnumValue(value)
}

class JacksonNullabilityModeOptionConverter : IStringConverter<JacksonNullabilityMode> {
    override fun convert(value: String): JacksonNullabilityMode = convertToEnumValue(value)
}

class AdditionalPropertiesModeConverter : IStringConverter<AdditionalPropertiesMode> {
    override fun convert(value: String): AdditionalPropertiesMode = convertToEnumValue(value)
}

class DependenciesGenerationModeConverter : IStringConverter<DependenciesGenerationMode> {
    override fun convert(value: String): DependenciesGenerationMode = convertToEnumValue(value)
}

class PackageNameValidator : IValueValidator<String> {
    override fun validate(
        name: String,
        value: String,
    ) {
        if (!value.isValidJavaPackage()) {
            throw ParameterException("Requested package [$value] was not a valid java package.")
        }
    }
}

class PathConverter : IStringConverter<Path> {
    override fun convert(value: String): Path =
        try {
            Paths.get(value)
        } catch (e: InvalidPathException) {
            throw ParameterException("$value is not a valid file directory", e)
        }
}

object OperationIdTransform {
    fun parse(value: String): Pair<Regex, String> {
        val separatorIndex = value.indexOf(':')
        require(separatorIndex > 0) {
            "--operation-id-transform must be of the form '<regex>:<replacement>' (got '$value'). " +
                "The first ':' separates pattern from replacement; replacement may be empty."
        }
        val pattern = value.substring(0, separatorIndex)
        val replacement = value.substring(separatorIndex + 1)
        return try {
            Regex(pattern) to replacement
        } catch (e: Exception) {
            throw ParameterException("Invalid regex in --operation-id-transform: '$pattern' (${e.message})")
        }
    }
}

class OperationIdTransformConverter : IStringConverter<Pair<Regex, String>> {
    override fun convert(value: String): Pair<Regex, String> = OperationIdTransform.parse(value)
}

inline fun <reified T : Enum<T>> convertToEnumValue(value: String): T =
    try {
        enumValueOf(value.toUpperCase())
    } catch (e: IllegalArgumentException) {
        throw ParameterException("$value is not a valid option. Please choose from ${enumValues<T>().joinToString()}")
    }
