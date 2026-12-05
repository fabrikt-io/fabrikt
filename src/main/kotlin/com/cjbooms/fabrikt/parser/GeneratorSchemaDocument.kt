package com.cjbooms.fabrikt.parser

import com.cjbooms.fabrikt.model.SchemaSemantics
import com.cjbooms.fabrikt.model.StringConstraints
import java.util.concurrent.ConcurrentHashMap

internal class GeneratorSchemaDocument(
    val version: OpenApiVersion?,
    val componentSchemas: Map<String, GeneratorSchema>,
    private val sourceSchemasByLocation: Map<String, SourceSchema>,
    private val referencedSchemas: Map<GeneratorSchemaIdentity, GeneratorSchema>,
) {
    private val semantics = ConcurrentHashMap<String, SchemaSemantics>()

    fun resolve(schema: GeneratorSchema): GeneratorSchema {
        val sourceSchema = schema as? SourceSchema ?: sourceSchemaAt(schema.location)
        return sourceSchema?.let { referencedSchemas[it.identity] } ?: schema
    }

    fun schemaSemanticsAt(location: String): SchemaSemantics = semantics.computeIfAbsent(location, ::computeSchemaSemanticsAt)

    private fun computeSchemaSemanticsAt(location: String): SchemaSemantics {
        val schema = sourceSchemaAt(location) ?: return SchemaSemantics()
        val classification = GeneratorSchemaTypeClassifier.classify(resolve(schema), ::resolve)
        val declaredTypes =
            if (version?.isAtLeast(3, 1) == true && schema is SourceObjectSchema) schema.types else emptySet()
        val nonNullTypes = declaredTypes - SourceSchemaType.NULL
        return SchemaSemantics(
            isUninhabitable = classification is GeneratorSchemaTypeClassification.Uninhabitable,
            hasMultipleNonNullTypes =
                classification is GeneratorSchemaTypeClassification.Unsupported &&
                    classification.reason == GeneratorSchemaTypeClassification.Reason.MULTIPLE_NON_NULL_TYPES,
            declaredType =
                nonNullTypes.singleOrNull()?.takeIf { it is SourceSchemaType.Recognised }?.value,
            isNullable = if (SourceSchemaType.NULL in declaredTypes) true else null,
            propertyNameConstraints = (resolve(schema) as? GeneratorObjectSchema)?.propertyNames?.let(::stringConstraints),
        )
    }

    private fun stringConstraints(schema: GeneratorSchema): StringConstraints? =
        (resolve(schema) as? GeneratorObjectSchema)?.let {
            StringConstraints(it.metadata.format, it.constraints.pattern, it.constraints.minLength, it.constraints.maxLength)
        }

    private fun sourceSchemaAt(location: String): SourceSchema? =
        sourceSchemasByLocation[location]
            ?: sourceSchemasByLocation["#$location"]
            ?: sourceSchemasByLocation[location.removePrefix("#")]
}

internal fun ParsedOpenApiDocument.toGeneratorSchemaDocument(): GeneratorSchemaDocument {
    val adapter = LegacyGeneratorSchemaAdapter()
    return GeneratorSchemaDocument(
        version = version,
        componentSchemas = kaizenModel.schemas.mapValues { (_, schema) -> adapter.adapt(schema) },
        sourceSchemasByLocation = source.schemasByLocation,
        referencedSchemas =
            source.schemaReferenceResolutions
                .mapNotNull { (location, resolution) ->
                    val sourceSchema = source.schemasByLocation[location] ?: return@mapNotNull null
                    val target = (resolution as? SourceSchemaReferenceResolution.Resolved)?.target ?: return@mapNotNull null
                    sourceSchema.identity to target
                }.toMap(),
    )
}
