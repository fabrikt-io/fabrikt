package com.cjbooms.fabrikt.model

import com.cjbooms.fabrikt.parser.OpenApi3ParserAdapter
import com.cjbooms.fabrikt.util.OneOfSuperInterfaceCache
import com.fasterxml.jackson.databind.JsonNode
import com.reprezen.jsonoverlay.Overlay
import com.reprezen.kaizen.oasparser.model3.Discriminator
import com.reprezen.kaizen.oasparser.model3.MediaType
import com.reprezen.kaizen.oasparser.model3.OpenApi3
import com.reprezen.kaizen.oasparser.model3.Operation
import com.reprezen.kaizen.oasparser.model3.Parameter
import com.reprezen.kaizen.oasparser.model3.Path
import com.reprezen.kaizen.oasparser.model3.RequestBody
import com.reprezen.kaizen.oasparser.model3.Response
import com.reprezen.kaizen.oasparser.model3.Schema
import com.reprezen.kaizen.oasparser.model3.SecurityRequirement
import com.reprezen.kaizen.oasparser.model3.SecurityScheme
import com.reprezen.kaizen.oasparser.model3.Server

data class StringConstraints(
    val format: String? = null,
    val pattern: String? = null,
    val minLength: Int? = null,
    val maxLength: Int? = null,
)

data class SchemaSemantics(
    val isUninhabitable: Boolean = false,
    val hasMultipleNonNullTypes: Boolean = false,
    val declaredType: String? = null,
    val isNullable: Boolean? = null,
    val propertyNameConstraints: StringConstraints? = null,
)

/**
 * Fabrikt-owned facade insulating code generation from the OpenAPI parser it happens to run on.
 *
 * Every class in this file wraps a single parser type and exposes the same member names
 * generation already depends on. Generation code (`generators/`, and the rest of `model/`)
 * talks only to these classes — never to a parser type directly — so the parser backing a
 * given facade class can change (or, mid-migration, differ per instance) without generation
 * code changing at all. See `AGENTS.md`'s "Parser/generator boundary" section: this file is
 * the one place a parser-representation type may be held, and only as an unexposed backing
 * field, never through a public member.
 *
 * Today every facade class delegates to Kaizen (`internal val kaizen: Schema`, etc.). [equals]
 * and [hashCode] deliberately delegate to that backing value rather than defaulting to identity:
 * every accessor below (`.properties`, `.itemsSchema`, ...) allocates a fresh wrapper instance
 * around the same underlying parser node, and callers such as `ModelNameRegistry`'s
 * `inlineSchemaTracking` map and `ModelGenerator`'s `oneOfSuperInterfaces` sets rely on two such
 * wrappers around the same node comparing equal. Any future backing change must preserve that:
 * two facade instances wrapping the same underlying schema, however it's represented, must
 * remain equal.
 */
class OpenApiSchema(
    internal val kaizen: Schema,
    private val schemaSemanticsAt: (String) -> SchemaSemantics = { SchemaSemantics() },
    private val allOfParentReferences: () -> Set<String> = { emptySet() },
) {
    val name: String? get() = kaizen.name
    val type: String?
        get() =
            schemaSemanticsAt(jsonPathFromRoot).let { semantics ->
                if (semantics.hasMultipleNonNullTypes) null else semantics.declaredType ?: kaizen.type
            }
    val format: String? get() = kaizen.format
    val properties: Map<String, OpenApiSchema>
        get() =
            kaizen.properties?.mapValues { OpenApiSchema(it.value, schemaSemanticsAt, allOfParentReferences = allOfParentReferences) }
                ?: emptyMap()
    val requiredFields: List<String> get() = kaizen.requiredFields ?: emptyList()
    val allOfSchemas: List<OpenApiSchema>
        get() =
            kaizen.allOfSchemas?.map { OpenApiSchema(it, schemaSemanticsAt, allOfParentReferences = allOfParentReferences) }
                ?: emptyList()
    val anyOfSchemas: List<OpenApiSchema>
        get() =
            kaizen.anyOfSchemas?.map { OpenApiSchema(it, schemaSemanticsAt, allOfParentReferences = allOfParentReferences) }
                ?: emptyList()
    val oneOfSchemas: List<OpenApiSchema>
        get() =
            kaizen.oneOfSchemas?.map { OpenApiSchema(it, schemaSemanticsAt, allOfParentReferences = allOfParentReferences) }
                ?: emptyList()
    val itemsSchema: OpenApiSchema get() =
        OpenApiSchema(
            kaizen.itemsSchema,
            schemaSemanticsAt,
            allOfParentReferences = allOfParentReferences,
        )
    val additionalProperties: Boolean? get() = kaizen.additionalProperties
    val additionalPropertiesSchema: OpenApiSchema get() =
        OpenApiSchema(
            kaizen.additionalPropertiesSchema,
            schemaSemanticsAt,
            allOfParentReferences = allOfParentReferences,
        )
    val discriminator: OpenApiDiscriminator get() = OpenApiDiscriminator(kaizen.discriminator)
    val default: Any? get() = kaizen.default
    val extensions: Map<String, Any> get() = kaizen.extensions ?: emptyMap()
    val enums: List<Any?> get() = kaizen.enums ?: emptyList()
    val isNullable: Boolean get() = schemaSemanticsAt(jsonPathFromRoot).isNullable ?: kaizen.isNullable ?: false
    val isReadOnly: Boolean get() = kaizen.isReadOnly ?: false
    val isWriteOnly: Boolean get() = kaizen.isWriteOnly ?: false
    val isDeprecated: Boolean get() = kaizen.isDeprecated ?: false
    val isUniqueItems: Boolean get() = kaizen.isUniqueItems ?: false
    val minimum: Number? get() = kaizen.minimum
    val maximum: Number? get() = kaizen.maximum
    val isExclusiveMinimum: Boolean get() = kaizen.isExclusiveMinimum ?: false
    val isExclusiveMaximum: Boolean get() = kaizen.isExclusiveMaximum ?: false
    val minLength: Int? get() = kaizen.minLength
    val maxLength: Int? get() = kaizen.maxLength
    val pattern: String? get() = kaizen.pattern
    val minItems: Int? get() = kaizen.minItems
    val maxItems: Int? get() = kaizen.maxItems
    val minProperties: Int? get() = kaizen.minProperties
    val maxProperties: Int? get() = kaizen.maxProperties
    val stringConstraints: StringConstraints get() = StringConstraints(format, pattern, minLength, maxLength)
    val propertyNameConstraints: StringConstraints? get() = schemaSemanticsAt(jsonPathFromRoot).propertyNameConstraints
    val example: Any? get() = kaizen.example
    val title: String? get() = kaizen.title
    val description: String? get() = kaizen.description
    val jsonPathFromRoot: String get() = Overlay.of(kaizen).pathFromRoot
    val jsonPathInParent: String? get() = Overlay.of(kaizen).pathInParent
    val jsonReference: String get() = Overlay.of(kaizen).jsonReference
    val isPresent: Boolean get() = Overlay.of(kaizen).isPresent
    val documentUrl: String?
        get() =
            Overlay
                .of(kaizen)
                .positionInfo
                ?.orElse(null)
                ?.documentUrl
    val parsedJson: JsonNode? get() = Overlay.of(kaizen).parsedJson

    fun declaredPropertyDefault(propertyName: String): Any? =
        parsedJson?.get("properties")?.get(propertyName)?.get("default")?.let {
            when {
                it.isTextual -> it.textValue()
                it.isNumber -> it.numberValue()
                it.isBoolean -> it.booleanValue()
                else -> null
            }
        }

    internal val isUninhabitable: Boolean get() = schemaSemanticsAt(jsonPathFromRoot).isUninhabitable
    internal val hasMultipleNonNullTypes: Boolean get() = schemaSemanticsAt(jsonPathFromRoot).hasMultipleNonNullTypes

    internal val declaresAdditionalProperties: Boolean get() = parsedJson?.has("additionalProperties") == true

    internal val forbidsAdditionalProperties: Boolean
        get() = parsedJson?.get("additionalProperties")?.let { it.isBoolean && !it.booleanValue() } == true

    internal fun hasAllOfDescendants(): Boolean = jsonReference in allOfParentReferences()

    fun hasEnums(): Boolean = kaizen.hasEnums()

    fun hasAllOfSchemas(): Boolean = kaizen.hasAllOfSchemas()

    fun hasOneOfSchemas(): Boolean = kaizen.hasOneOfSchemas()

    fun hasAnyOfSchemas(): Boolean = kaizen.hasAnyOfSchemas()

    override fun equals(other: Any?): Boolean = other is OpenApiSchema && kaizen == other.kaizen

    override fun hashCode(): Int = kaizen.hashCode()

    override fun toString(): String = kaizen.toString()
}

class OpenApi3Document(
    internal val kaizen: OpenApi3,
    private val schemaSemanticsAt: (String) -> SchemaSemantics = { SchemaSemantics() },
    private val includePolymorphicSubtypes: (Set<String>) -> Set<String> = { it },
) {
    private val compositionRelationships by lazy { SchemaCompositionRelationships(schemas.values) }
    private val allOfParentReferences get() = compositionRelationships.parentReferences
    private val oneOfRelationships by lazy { OneOfSuperInterfaceCache(schemas.values.toList()) }

    internal fun oneOfSuperInterfaces(schema: OpenApiSchema): List<OpenApiSchema> = oneOfRelationships.find(schema)

    val title: String? get() = kaizen.info?.title

    val schemas: Map<String, OpenApiSchema>
        get() =
            kaizen.schemas?.mapValues { OpenApiSchema(it.value, schemaSemanticsAt, allOfParentReferences = { allOfParentReferences }) }
                ?: emptyMap()
    val paths: Map<String, OpenApiPath>
        get() =
            kaizen.paths?.mapValues { OpenApiPath(it.value, schemaSemanticsAt, allOfParentReferences = { allOfParentReferences }) }
                ?: emptyMap()
    val parameters: Map<String, OpenApiParameter>
        get() =
            kaizen.parameters?.mapValues {
                OpenApiParameter(
                    it.value,
                    schemaSemanticsAt,
                    allOfParentReferences = { allOfParentReferences },
                )
            }
                ?: emptyMap()
    val requestBodies: Map<String, OpenApiRequestBody>
        get() =
            kaizen.requestBodies?.mapValues {
                OpenApiRequestBody(
                    it.value,
                    schemaSemanticsAt,
                    allOfParentReferences = { allOfParentReferences },
                )
            }
                ?: emptyMap()
    val responses: Map<String, OpenApiResponse>
        get() =
            kaizen.responses?.mapValues { OpenApiResponse(it.value, schemaSemanticsAt, allOfParentReferences = { allOfParentReferences }) }
                ?: emptyMap()
    val servers: List<OpenApiServer> get() = kaizen.servers?.map(::OpenApiServer) ?: emptyList()
    val securityRequirements: List<OpenApiSecurityRequirement>
        get() = kaizen.securityRequirements?.map(::OpenApiSecurityRequirement) ?: emptyList()
    val securitySchemes: Map<String, OpenApiSecurityScheme>
        get() = kaizen.securitySchemes?.mapValues { OpenApiSecurityScheme(it.value) } ?: emptyMap()
    val parsedJson: JsonNode? get() = Overlay.of(kaizen).parsedJson

    /** Named components included directly or transitively through allOf, excluding the schema itself. */
    fun allOfComponentSchemas(schema: OpenApiSchema): List<OpenApiSchema> = compositionRelationships.allOfComponents(schema)

    internal fun allOfDescendants(
        schema: OpenApiSchema,
        additionalMembers: Collection<OpenApiSchema> = emptyList(),
    ): List<OpenApiSchema> = compositionRelationships.descendantsOf(schema, additionalMembers)

    internal fun conflictingAllOfPropertyKeys(schema: OpenApiSchema): Set<String> = compositionRelationships.conflictingPropertyKeys(schema)

    fun schemaNamesWithPolymorphicSubtypes(schemaNames: Set<String>): Set<String> = includePolymorphicSubtypes(schemaNames)

    override fun equals(other: Any?): Boolean = other is OpenApi3Document && kaizen == other.kaizen

    override fun hashCode(): Int = kaizen.hashCode()

    override fun toString(): String = kaizen.toString()
}

class OpenApiOperation(
    internal val kaizen: Operation,
    private val schemaSemanticsAt: (String) -> SchemaSemantics = { SchemaSemantics() },
    private val requestContentOverride: Map<String, OpenApiMediaType>? = null,
    val requestFunctionSuffix: String = "",
    val hasDistinctRequestRepresentations: Boolean = false,
    private val allOfParentReferences: () -> Set<String> = { emptySet() },
) {
    val parameters: List<OpenApiParameter>
        get() =
            kaizen.parameters?.map { OpenApiParameter(it, schemaSemanticsAt, allOfParentReferences = allOfParentReferences) }
                ?: emptyList()
    val responses: Map<String, OpenApiResponse>
        get() =
            kaizen.responses?.mapValues { OpenApiResponse(it.value, schemaSemanticsAt, allOfParentReferences = allOfParentReferences) }
                ?: emptyMap()
    val operationId: String? get() = kaizen.operationId
    val tags: List<String> get() = kaizen.tags ?: emptyList()
    val summary: String? get() = kaizen.summary
    val description: String? get() = kaizen.description
    val isDeprecated: Boolean get() = kaizen.isDeprecated ?: false
    val requestBody: OpenApiRequestBody get() =
        OpenApiRequestBody(
            kaizen.requestBody,
            schemaSemanticsAt,
            requestContentOverride,
            allOfParentReferences,
        )
    val securityRequirements: List<OpenApiSecurityRequirement>
        get() = kaizen.securityRequirements?.map(::OpenApiSecurityRequirement) ?: emptyList()
    val extensions: Map<String, Any?> get() = kaizen.extensions ?: emptyMap()

    fun withRequestContent(
        content: Map<String, OpenApiMediaType>,
        functionSuffix: String,
        distinctRepresentations: Boolean,
    ): OpenApiOperation =
        OpenApiOperation(kaizen, schemaSemanticsAt, content, functionSuffix, distinctRepresentations, allOfParentReferences)

    fun hasSecurityRequirements(): Boolean = kaizen.hasSecurityRequirements()

    override fun equals(other: Any?): Boolean = other is OpenApiOperation && kaizen == other.kaizen

    override fun hashCode(): Int = kaizen.hashCode()

    override fun toString(): String = kaizen.toString()
}

class OpenApiPath(
    internal val kaizen: Path,
    private val schemaSemanticsAt: (String) -> SchemaSemantics = { SchemaSemantics() },
    private val allOfParentReferences: () -> Set<String> = { emptySet() },
) {
    private val queryOperations: Map<String, OpenApiOperation> by lazy {
        OpenApi3ParserAdapter.parseQueryOperations(kaizen).mapValues {
            OpenApiOperation(it.value, schemaSemanticsAt, allOfParentReferences = allOfParentReferences)
        }
    }

    val parameters: List<OpenApiParameter>
        get() =
            kaizen.parameters?.map { OpenApiParameter(it, schemaSemanticsAt, allOfParentReferences = allOfParentReferences) }
                ?: emptyList()
    val operations: Map<String, OpenApiOperation>
        get() =
            kaizen.operations.orEmpty().mapValues {
                OpenApiOperation(
                    it.value,
                    schemaSemanticsAt,
                    allOfParentReferences = allOfParentReferences,
                )
            } +
                queryOperations
    val pathString: String get() = kaizen.pathString

    override fun equals(other: Any?): Boolean = other is OpenApiPath && kaizen == other.kaizen

    override fun hashCode(): Int = kaizen.hashCode()

    override fun toString(): String = kaizen.toString()
}

class OpenApiParameter(
    internal val kaizen: Parameter,
    private val schemaSemanticsAt: (String) -> SchemaSemantics = { SchemaSemantics() },
    private val allOfParentReferences: () -> Set<String> = { emptySet() },
) {
    val name: String get() = kaizen.name
    val `in`: String get() = kaizen.`in`
    val schema: OpenApiSchema get() = OpenApiSchema(kaizen.schema, schemaSemanticsAt, allOfParentReferences = allOfParentReferences)
    val isRequired: Boolean get() = kaizen.isRequired ?: false
    val isDeprecated: Boolean get() = kaizen.isDeprecated ?: false
    val description: String? get() = kaizen.description
    val explode: Boolean? get() = kaizen.explode

    override fun equals(other: Any?): Boolean = other is OpenApiParameter && kaizen == other.kaizen

    override fun hashCode(): Int = kaizen.hashCode()

    override fun toString(): String = kaizen.toString()
}

class OpenApiResponse(
    internal val kaizen: Response,
    private val schemaSemanticsAt: (String) -> SchemaSemantics = { SchemaSemantics() },
    private val allOfParentReferences: () -> Set<String> = { emptySet() },
) {
    val contentMediaTypes: Map<String, OpenApiMediaType>
        get() =
            kaizen.contentMediaTypes?.mapValues {
                OpenApiMediaType(
                    it.value,
                    schemaSemanticsAt,
                    allOfParentReferences = allOfParentReferences,
                )
            }
                ?: emptyMap()
    val description: String? get() = kaizen.description

    fun hasContentMediaTypes(): Boolean = kaizen.hasContentMediaTypes()

    override fun equals(other: Any?): Boolean = other is OpenApiResponse && kaizen == other.kaizen

    override fun hashCode(): Int = kaizen.hashCode()

    override fun toString(): String = kaizen.toString()
}

class OpenApiRequestBody(
    internal val kaizen: RequestBody,
    private val schemaSemanticsAt: (String) -> SchemaSemantics = { SchemaSemantics() },
    private val contentOverride: Map<String, OpenApiMediaType>? = null,
    private val allOfParentReferences: () -> Set<String> = { emptySet() },
) {
    val contentMediaTypes: Map<String, OpenApiMediaType>
        get() =
            contentOverride
                ?: kaizen.contentMediaTypes?.mapValues {
                    OpenApiMediaType(
                        it.value,
                        schemaSemanticsAt,
                        allOfParentReferences = allOfParentReferences,
                    )
                }
                ?: emptyMap()
    val description: String? get() = kaizen.description
    val isRequired: Boolean get() = kaizen.isRequired ?: false

    override fun equals(other: Any?): Boolean = other is OpenApiRequestBody && kaizen == other.kaizen

    override fun hashCode(): Int = kaizen.hashCode()

    override fun toString(): String = kaizen.toString()
}

class OpenApiMediaType(
    internal val kaizen: MediaType,
    private val schemaSemanticsAt: (String) -> SchemaSemantics = { SchemaSemantics() },
    private val schemaOverride: OpenApiSchema? = null,
    private val allOfParentReferences: () -> Set<String> = { emptySet() },
) {
    val schema: OpenApiSchema get() =
        schemaOverride
            ?: OpenApiSchema(kaizen.schema, schemaSemanticsAt, allOfParentReferences = allOfParentReferences)

    fun encodingContentType(partName: String): String? = kaizen.getEncodingProperty(partName)?.contentType

    fun withSchema(schema: OpenApiSchema): OpenApiMediaType = OpenApiMediaType(kaizen, schemaSemanticsAt, schema, allOfParentReferences)

    override fun equals(other: Any?): Boolean = other is OpenApiMediaType && kaizen == other.kaizen

    override fun hashCode(): Int = kaizen.hashCode()

    override fun toString(): String = kaizen.toString()
}

class OpenApiDiscriminator(
    internal val kaizen: Discriminator,
) {
    val propertyName: String? get() = kaizen.propertyName
    val mappings: Map<String, String> get() = kaizen.mappings ?: emptyMap()

    override fun equals(other: Any?): Boolean = other is OpenApiDiscriminator && kaizen == other.kaizen

    override fun hashCode(): Int = kaizen.hashCode()

    override fun toString(): String = kaizen.toString()
}

class OpenApiSecurityRequirement(
    internal val kaizen: SecurityRequirement,
) {
    val requirements: Map<String, List<String>>
        get() = kaizen.requirements?.mapValues { it.value?.parameters ?: emptyList() } ?: emptyMap()

    override fun equals(other: Any?): Boolean = other is OpenApiSecurityRequirement && kaizen == other.kaizen

    override fun hashCode(): Int = kaizen.hashCode()

    override fun toString(): String = kaizen.toString()
}

class OpenApiSecurityScheme(
    internal val kaizen: SecurityScheme,
) {
    val type: String? get() = kaizen.type

    val scheme: String? get() = kaizen.scheme

    val name: String? get() = kaizen.name

    val location: String? get() = kaizen.`in`

    val bearerFormat: String? get() = kaizen.bearerFormat

    val openIdConnectUrl: String? get() = kaizen.openIdConnectUrl

    /**
     * Keyed by the OpenAPI flow name (`implicit`, `password`, `clientCredentials`, `authorizationCode`).
     *
     * Read from the parsed JSON: the Kaizen flow accessors return an empty placeholder for flows the
     * specification does not declare, and their accessors yield no values even for declared flows.
     */
    val oauth2Flows: Map<String, OpenApiOAuth2Flow>
        get() {
            val flows = Overlay.of(kaizen).parsedJson?.get("flows") ?: return emptyMap()
            return OAUTH2_FLOW_KEYS
                .mapNotNull { key -> flows.get(key)?.let { key to OpenApiOAuth2Flow(it) } }
                .toMap()
        }

    override fun equals(other: Any?): Boolean = other is OpenApiSecurityScheme && kaizen == other.kaizen

    override fun hashCode(): Int = kaizen.hashCode()

    companion object {
        private val OAUTH2_FLOW_KEYS = listOf("implicit", "password", "clientCredentials", "authorizationCode")
    }
}

class OpenApiOAuth2Flow(
    internal val json: JsonNode,
) {
    val authorizationUrl: String? get() = textOrNull("authorizationUrl")

    val tokenUrl: String? get() = textOrNull("tokenUrl")

    val refreshUrl: String? get() = textOrNull("refreshUrl")

    val scopes: Map<String, String>
        get() =
            json
                .get("scopes")
                ?.takeIf { it.isObject }
                ?.fields()
                ?.asSequence()
                ?.associate { it.key to it.value.asText() }
                ?: emptyMap()

    private fun textOrNull(name: String): String? = json.get(name)?.takeIf { it.isTextual }?.asText()

    override fun equals(other: Any?): Boolean = other is OpenApiOAuth2Flow && json == other.json

    override fun hashCode(): Int = json.hashCode()
}

class OpenApiServer(
    internal val kaizen: Server,
) {
    val url: String? get() = kaizen.url

    override fun equals(other: Any?): Boolean = other is OpenApiServer && kaizen == other.kaizen

    override fun hashCode(): Int = kaizen.hashCode()

    override fun toString(): String = kaizen.toString()
}
