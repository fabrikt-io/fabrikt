package com.cjbooms.fabrikt.parser

import com.cjbooms.fabrikt.model.OpenApi3Document
import com.cjbooms.fabrikt.model.SchemaConversionOptions
import com.cjbooms.fabrikt.util.OpenApi31Downgrader
import com.cjbooms.fabrikt.util.YamlObjectMapper
import com.fasterxml.jackson.databind.JsonNode
import com.reprezen.jsonoverlay.JsonLoader
import com.reprezen.kaizen.oasparser.model3.OpenApi3
import java.net.URI
import java.nio.file.Paths

internal data class ParsedOpenApiDocument(
    val source: SourceOpenApiDocument,
    val kaizenModel: OpenApi3,
) {
    val version: OpenApiVersion? = source.version

    fun asOpenApi3Document(): OpenApi3Document {
        val schemaDocument = toGeneratorSchemaDocument()
        return OpenApi3Document(
            kaizenModel,
            schemaDocument::schemaSemanticsAt,
            SourceSchemaPolymorphism(source)::includeSubtypes,
        )
    }
}

internal object OpenApiDocumentParser {
    fun parse(
        input: String,
        baseUri: URI = Paths.get("").toAbsolutePath().toUri(),
        jsonLoader: JsonLoader? = null,
        schemaConversion: SchemaConversionOptions? = null,
    ): ParsedOpenApiDocument {
        val effectiveInput =
            schemaConversion?.let {
                YamlObjectMapper.instance.writeValueAsString(
                    JsonSchemaToOpenApiConverter.convert(YamlObjectMapper.instance.readTree(input), it),
                )
            } ?: input
        return try {
            val normalized = YamlObjectMapper.instance.readTree(effectiveInput)
            val normalizedInput =
                if (SiblingAllOfNormalizer.normalize(normalized) or ComposedOneOfNormalizer.normalize(normalized)) {
                    YamlObjectMapper.instance.writeValueAsString(normalized)
                } else {
                    effectiveInput
                }
            val source = SourceOpenApiDocumentParser.parse(normalizedInput, baseUri)
            val kaizenInput = source.root.deepCopy<JsonNode>()
            OpenApi31Downgrader.downgradeIncompatibleElements(kaizenInput)
            OpenApiInputCleaner.resolveIntraDocumentParameterRefs(kaizenInput)
            OpenApiInputCleaner.cleanEmptyTypes(kaizenInput)
            val kaizenModel = OpenApi3ParserAdapter.parse(kaizenInput, baseUri.toURL(), jsonLoader)
            ParsedOpenApiDocument(source, kaizenModel)
        } catch (ex: NullPointerException) {
            throw IllegalArgumentException(
                "The openapi-parser library threw a NPE exception when parsing this API. " +
                    "This is commonly due to an external schema reference that is unresolvable, " +
                    "possibly due to a lack of internet connection",
                ex,
            )
        }
    }
}
