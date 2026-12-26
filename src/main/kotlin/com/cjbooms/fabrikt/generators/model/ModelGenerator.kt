package com.cjbooms.fabrikt.generators.model

import com.cjbooms.fabrikt.cli.ExternalReferencesResolutionMode
import com.cjbooms.fabrikt.cli.JacksonNullabilityMode
import com.cjbooms.fabrikt.cli.ModelCodeGenOptionType
import com.cjbooms.fabrikt.cli.SerializationLibrary
import com.cjbooms.fabrikt.configurations.Packages
import com.cjbooms.fabrikt.generators.ClassSettings
import com.cjbooms.fabrikt.generators.GeneratorUtils.addDeprecation
import com.cjbooms.fabrikt.generators.GeneratorUtils.toClassName
import com.cjbooms.fabrikt.generators.GeneratorUtils.toKDoc
import com.cjbooms.fabrikt.generators.GeneratorUtils.toObjectTypeSpec
import com.cjbooms.fabrikt.generators.MutableSettings
import com.cjbooms.fabrikt.generators.PropertyUtils.addToClass
import com.cjbooms.fabrikt.generators.PropertyUtils.isNullable
import com.cjbooms.fabrikt.generators.TypeFactory.createList
import com.cjbooms.fabrikt.generators.TypeFactory.createMapOfMapsStringToStringAny
import com.cjbooms.fabrikt.generators.TypeFactory.createMapOfStringToNonNullType
import com.cjbooms.fabrikt.generators.TypeFactory.createMapOfStringToType
import com.cjbooms.fabrikt.generators.TypeFactory.createMutableMapOfMapsStringToStringType
import com.cjbooms.fabrikt.generators.TypeFactory.createMutableMapOfStringToType
import com.cjbooms.fabrikt.generators.TypeFactory.createSet
import com.cjbooms.fabrikt.generators.ValidationAnnotations
import com.cjbooms.fabrikt.generators.model.RelativeSchemaHandler.maybeConvertRelativeSchemaFile
import com.cjbooms.fabrikt.model.Destinations.modelsPackage
import com.cjbooms.fabrikt.model.Destinations.modelsUtilsPackage
import com.cjbooms.fabrikt.model.GeneratedType
import com.cjbooms.fabrikt.model.KotlinTypeInfo
import com.cjbooms.fabrikt.model.ModelDirection
import com.cjbooms.fabrikt.model.ModelType
import com.cjbooms.fabrikt.model.Models
import com.cjbooms.fabrikt.model.OasType
import com.cjbooms.fabrikt.model.PropertyInfo
import com.cjbooms.fabrikt.model.PropertyInfo.Companion.topLevelProperties
import com.cjbooms.fabrikt.model.SchemaCompositionRelationships
import com.cjbooms.fabrikt.model.SchemaInfo
import com.cjbooms.fabrikt.model.SerializationAnnotations
import com.cjbooms.fabrikt.model.SourceApi
import com.cjbooms.fabrikt.parser.OpenApiDocumentParser
import com.cjbooms.fabrikt.util.ModelNameRegistry
import com.cjbooms.fabrikt.util.NormalisedString.toEnumName
import com.cjbooms.fabrikt.util.NormalisedString.toModelClassName
import com.cjbooms.fabrikt.util.OneOfSuperInterfaceCache
import com.cjbooms.fabrikt.util.SchemaParserExtensions.allOfAncestors
import com.cjbooms.fabrikt.util.SchemaParserExtensions.componentKey
import com.cjbooms.fabrikt.util.SchemaParserExtensions.getDiscriminatorForInlinedObjectUnderAllOf
import com.cjbooms.fabrikt.util.SchemaParserExtensions.getSuperType
import com.cjbooms.fabrikt.util.SchemaParserExtensions.hasDiscriminator
import com.cjbooms.fabrikt.util.SchemaParserExtensions.hasInlinedItemsSchemaOfTypeObject
import com.cjbooms.fabrikt.util.SchemaParserExtensions.hasInlinedItemsSchemaWithOneOf
import com.cjbooms.fabrikt.util.SchemaParserExtensions.hasNoDiscriminator
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isComplexTypedAdditionalProperties
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isInlinedEnumDefinition
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isInlinedObjectDefinition
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isInlinedObjectDefinitionUnderTopLevelArrayDefinition
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isInlinedOneOfSuperInterface
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isInlinedOneOfUnderTopLevelArrayDefinition
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isInlinedTypedAdditionalProperties
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isNamedComponent
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isNamedEnumUnion
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isOneOfSuperInterface
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isOneOfWhereAllTypesInheritFromACommonAllOfSuperType
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isOpenEnumDefinition
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isPolymorphicSubType
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isPolymorphicSuperType
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isSimpleType
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isSourceDocumentRoot
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isSubTypeDeductionEnabled
import com.cjbooms.fabrikt.util.SchemaParserExtensions.mappingKeyForSchemaName
import com.cjbooms.fabrikt.util.SchemaParserExtensions.safeName
import com.cjbooms.fabrikt.util.SchemaParserExtensions.singleAggregatedAliasSchema
import com.cjbooms.fabrikt.util.SchemaParserExtensions.singleAggregatedEnumAliasSchema
import com.squareup.kotlinpoet.AnnotationSpec
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.asTypeName
import com.squareup.kotlinpoet.joinToCode
import java.io.Serializable
import java.net.MalformedURLException
import java.net.URI
import java.net.URISyntaxException
import java.net.URL
import java.util.AbstractMap
import java.util.logging.Logger
import com.cjbooms.fabrikt.model.OpenApi3Document as OpenApi3
import com.cjbooms.fabrikt.model.OpenApiDiscriminator as Discriminator
import com.cjbooms.fabrikt.model.OpenApiSchema as Schema

class ModelGenerator(
    private val packages: Packages,
    private val sourceApi: SourceApi,
    private val direction: ModelDirection? = null,
) {
    private val propertySettings = PropertyInfo.httpSettings(direction)
    private val options = MutableSettings.modelOptions
    private val intermediateContracts = IntermediateContractGenerator(packages, direction)
    private val openAllOfParents =
        run {
            val requested = ModelCodeGenOptionType.OPEN_CLASSES_FOR_ALL_OF in options
            when {
                requested && ModelCodeGenOptionType.SEALED_CLASSES_FOR_ALL_OF in options -> {
                    logger.warning(
                        "Both allOf class options are set; using SEALED_CLASSES_FOR_ALL_OF. Remove it to select OPEN_CLASSES_FOR_ALL_OF.",
                    )
                    false
                }
                requested && !MutableSettings.serializationLibrary.isJackson -> {
                    logger.warning(
                        "Ignoring OPEN_CLASSES_FOR_ALL_OF for kotlinx.serialization; keeping sealed parents. Select JACKSON_2 or JACKSON_3 to use open parents.",
                    )
                    false
                }
                else -> requested
            }
        }
    private val validationAnnotations: ValidationAnnotations = MutableSettings.validationLibrary.annotations
    private val serializationAnnotations: SerializationAnnotations = MutableSettings.effectiveSerializationAnnotations
    private val externalRefResolutionMode: ExternalReferencesResolutionMode = MutableSettings.externalRefResolutionMode
    private val jacksonNullabilityMode: JacksonNullabilityMode = MutableSettings.effectiveJacksonNullabilityMode
    private val additionalModelAnnotations: List<AnnotationSpec> =
        MutableSettings.modelAdditionalAnnotations.distinct().mapNotNull { name ->
            val type =
                try {
                    ClassName.bestGuess(name.trim()).takeIf { it.packageName.isNotEmpty() }
                } catch (_: IllegalArgumentException) {
                    null
                }
            if (type == null) {
                logger.warning(
                    "Ignoring model annotation '$name': expected a fully qualified class name without arguments. " +
                        "Use --http-model-additional-annotations package.AnnotationName.",
                )
            }
            type?.let { AnnotationSpec.builder(it).build() }
        }

    companion object {
        private val logger = Logger.getGlobal()

        fun toModelType(
            basePackage: String,
            typeInfo: KotlinTypeInfo,
            isNullable: Boolean = false,
            validationAnnotations: ValidationAnnotations? = null,
            schema: Schema? = null,
        ): TypeName {
            val className =
                toClassName(
                    basePackage,
                    typeInfo,
                )
            val typeName =
                when (typeInfo) {
                    is KotlinTypeInfo.Array -> {
                        val elementSchema = (schema?.singleAggregatedAliasSchema() ?: schema)?.itemsSchema
                        val elementType =
                            toModelType(
                                basePackage,
                                typeInfo.parameterizedType,
                                typeInfo.isParameterizedTypeNullable,
                                validationAnnotations,
                                elementSchema,
                            )
                        val annotatedElementType =
                            MutableSettings.serializationLibrary.serializationAnnotations
                                .annotateArrayElementType(elementType, typeInfo.parameterizedType)
                                .withContainerElementAnnotations(typeInfo.parameterizedType, validationAnnotations, elementSchema)
                        if (typeInfo.hasUniqueItems) {
                            createSet(annotatedElementType)
                        } else {
                            createList(annotatedElementType)
                        }
                    }

                    is KotlinTypeInfo.Map -> {
                        val keyType = mapKeyType(schema, validationAnnotations)
                        when (val paramType = typeInfo.parameterizedType) {
                            is KotlinTypeInfo.UntypedObjectAdditionalProperties -> createMapOfMapsStringToStringAny(keyType)
                            is KotlinTypeInfo.UnknownAdditionalProperties ->
                                createMapOfStringToType(
                                    toClassName(
                                        basePackage,
                                        paramType,
                                    ),
                                    keyType,
                                )

                            is KotlinTypeInfo.GeneratedTypedAdditionalProperties ->
                                createMapOfStringToType(
                                    toClassName(
                                        basePackage,
                                        paramType,
                                    ).withContainerElementAnnotations(paramType, validationAnnotations),
                                    keyType,
                                )

                            else ->
                                createMapOfStringToType(
                                    MutableSettings.serializationLibrary.serializationAnnotations
                                        .annotateMapValueType(
                                            toModelType(
                                                basePackage,
                                                paramType,
                                                validationAnnotations = validationAnnotations,
                                                schema = schema?.additionalPropertiesSchema,
                                            ),
                                            paramType,
                                        ).withContainerElementAnnotations(paramType, validationAnnotations),
                                    keyType,
                                )
                        }
                    }

                    is KotlinTypeInfo.UntypedObject -> createMapOfStringToType(className, mapKeyType(schema, validationAnnotations))
                    is KotlinTypeInfo.UnknownAdditionalProperties -> createMutableMapOfStringToType(className)
                    is KotlinTypeInfo.UntypedObjectAdditionalProperties -> createMutableMapOfStringToType(className)
                    is KotlinTypeInfo.GeneratedTypedAdditionalProperties -> createMutableMapOfStringToType(className)
                    is KotlinTypeInfo.MapTypeAdditionalProperties ->
                        createMutableMapOfMapsStringToStringType(
                            toModelType(
                                basePackage,
                                typeInfo.parameterizedType,
                            ),
                        )

                    is KotlinTypeInfo.SimpleTypedAdditionalProperties ->
                        createMutableMapOfStringToType(
                            toModelType(
                                basePackage,
                                typeInfo.parameterizedType,
                            ),
                        )

                    else -> className
                }
            return if (isNullable) typeName.copy(nullable = true) else typeName
        }

        private fun TypeName.withContainerElementAnnotations(
            elementInfo: KotlinTypeInfo,
            validationAnnotations: ValidationAnnotations?,
            schema: Schema? = null,
        ): TypeName {
            val extra =
                validationAnnotations
                    ?.run {
                        containerElementAnnotations(elementInfo) +
                            if (elementInfo == KotlinTypeInfo.Text && schema != null) {
                                stringConstraints(schema.stringConstraints)
                            } else {
                                emptyList()
                            }
                    }.orEmpty()
            return if (extra.isEmpty()) this else copy(annotations = annotations + extra)
        }

        private fun mapKeyType(
            schema: Schema?,
            validationAnnotations: ValidationAnnotations?,
        ): TypeName {
            val keyAnnotations = schema?.propertyNameConstraints?.let { validationAnnotations?.stringConstraints(it) }.orEmpty()
            return String::class.asTypeName().copy(annotations = keyAnnotations)
        }

        private fun toClassName(
            basePackage: String,
            typeInfo: KotlinTypeInfo,
        ): ClassName =
            when {
                typeInfo.modelKClass == GeneratedType::class ->
                    generatedType(basePackage, typeInfo.generatedModelClassName!!)

                typeInfo is KotlinTypeInfo.Custom -> typeInfo.className

                typeInfo is KotlinTypeInfo.MapTypeAdditionalProperties ->
                    generatedType(basePackage, typeInfo.parameterizedType.generatedModelClassName!!)

                typeInfo is KotlinTypeInfo.UnknownAdditionalProperties &&
                    KotlinTypeInfo.anyAsJsonElementMapValueOverride() != null ->
                    KotlinTypeInfo.JsonElement.modelKClass.asTypeName()

                else -> typeInfo.modelKClass.asTypeName()
            }

        fun generatedType(
            basePackage: String,
            modelName: String,
        ) = ClassName(modelsPackage(basePackage), modelName)
    }

    private val externalApiSchemas = mutableMapOf<String, MutableSet<String>>()
    private val primaryModels = linkedMapOf<String, TypeSpec>()
    private val mappedCompositionSchemas = linkedMapOf<String, Pair<OpenApi3, SchemaInfo>>()
    private val mappedContractModels = linkedMapOf<String, TypeSpec>()
    private val compositionSchemas = linkedMapOf<String, Schema>()
    private val generatedCompositionSchemas = linkedMapOf<String, Schema>()
    private val oneOfInterfaceCaches = mutableListOf<OneOfSuperInterfaceCache>()
    private val contentPolymorphicOneOfAnalyzers = mutableMapOf<OneOfSuperInterfaceCache, ContentPolymorphicOneOfAnalyzer>()
    private val externalCompositionRoots = linkedMapOf<String, MutableSet<String>>()
    private val sourceApiSchemas: List<Schema> by lazy { sourceApi.allSchemas.map { it.schema } }

    private fun oneOfInterfaceCache(candidates: List<Schema>): OneOfSuperInterfaceCache =
        oneOfInterfaceCaches.firstOrNull { it.matchesCandidates(candidates) }
            ?: OneOfSuperInterfaceCache(candidates).also { oneOfInterfaceCaches.add(it) }

    private fun contentPolymorphicOneOfAnalyzer(candidates: List<Schema>): ContentPolymorphicOneOfAnalyzer {
        val cache = oneOfInterfaceCache(candidates)
        return contentPolymorphicOneOfAnalyzers.getOrPut(cache) {
            ContentPolymorphicOneOfAnalyzer(candidates, cache)
        }
    }

    private fun Schema.findOneOfSuperInterface(candidates: List<Schema>): List<Schema> = oneOfInterfaceCache(candidates).find(this)

    fun generate(): Models {
        ModelNameRegistry.intermediateReferences.clear()
        if (ModelCodeGenOptionType.REQUEST_RESPONSE_MODELS in options) {
            return Models(
                ModelDirection.entries.flatMap { direction ->
                    ModelGenerator(packages, sourceApi, direction).generateModelSet().models
                },
            )
        }
        return generateModelSet()
    }

    private fun generateModelSet(): Models {
        if (MutableSettings.serializationLibrary.isJackson) intermediateContracts.prepare(sourceApi.openApi3, sourceApi.allSchemas)
        registerCompositionSchemas(sourceApi.openApi3, sourceApi.baseUri.toString())
        val models: MutableSet<TypeSpec> = createModels(sourceApi.openApi3, sourceApi.allSchemas)

        fun addExternalModels(externalReferences: Map.Entry<String, MutableSet<String>>) {
            val externalUrl = URL(externalReferences.key)
            val parsed =
                OpenApiDocumentParser
                    .parse(externalUrl.readText(), externalUrl.toURI())
                    .asOpenApi3Document()
            val api = maybeConvertRelativeSchemaFile(externalReferences.key, parsed)
            registerCompositionSchemas(api, externalReferences.key)
            val requiredSchemas =
                AbstractMap.SimpleEntry(
                    externalReferences.key,
                    api.schemaNamesWithPolymorphicSubtypes(externalReferences.value).toMutableSet(),
                )
            val schemas =
                api.schemas.entries
                    .map { (key, schema) -> SchemaInfo(key, schema) }
                    .filterByExternalRefResolutionMode(requiredSchemas)
            if (MutableSettings.serializationLibrary.isJackson) intermediateContracts.prepare(api, schemas)
            val externalModels = createModels(api, schemas)
            if (parsed.schemas.isEmpty() && api.schemas.size == 1) {
                val wrapped = api.schemas.values.single()
                primaryModels[wrapped.jsonReference]?.let { model ->
                    externalCompositionRoots[externalReferences.key].orEmpty().forEach { reference -> primaryModels[reference] = model }
                }
                mappedCompositionSchemas[wrapped.jsonReference]?.let { mapped ->
                    externalCompositionRoots[externalReferences.key].orEmpty().forEach { reference ->
                        mappedCompositionSchemas[reference] =
                            mapped
                    }
                }
            }
            externalModels.forEach { additionalModel ->
                if (models.none { it.name == additionalModel.name }) models.add(additionalModel)
            }
        }
        if (propertySettings.excludeReadOnly || propertySettings.excludeWriteOnly) {
            val parameters =
                sourceApi.openApi3.parameters.values +
                    sourceApi.openApi3.paths.values.flatMap { path ->
                        path.parameters + path.operations.values.flatMap { it.parameters }
                    }
            parameters.forEach { parameter ->
                addParameterModel(
                    models,
                    parameter.schema,
                    KotlinTypeInfo.fromParameterSchema(parameter.schema, parameter.name, direction = direction),
                )
            }
        }
        captureExternalResponseSchemas()
        val processed = mutableMapOf<String, MutableSet<String>>()
        while (true) {
            if (ModelCodeGenOptionType.SHARED_COMPOSITION_CONTRACTS in options) addMappedCompositionContracts(models)
            val next =
                externalApiSchemas.entries.firstOrNull { entry ->
                    entry.key !in processed || entry.value.any { it !in processed.getValue(entry.key) }
                } ?: break
            val requested = AbstractMap.SimpleEntry(next.key, next.value.toMutableSet())
            addExternalModels(requested)
            processed.getOrPut(next.key, ::mutableSetOf).addAll(requested.value)
        }
        intermediateContracts.allocateNames(primaryModels)
        val referencedModels = rewriteContractReferences(models, modelsPackage(packages.base), intermediateContracts.referenceNames)
        val referencedByName = referencedModels.associateBy { it.name }
        primaryModels.replaceAll { _, model -> referencedByName[model.name] ?: model }
        val composedModels =
            if (ModelCodeGenOptionType.SHARED_COMPOSITION_CONTRACTS in options) {
                SharedCompositionContractGenerator(
                    packages,
                    compositionSchemas.values,
                    primaryModels,
                    mappedContractModels,
                    generatedCompositionSchemas.values,
                ).apply(referencedModels)
            } else {
                referencedModels
            }
        val modelTypes =
            intermediateContracts.apply(composedModels, primaryModels).map { model ->
                val existingAnnotationTypes = model.annotations.map { it.typeName }.toSet()
                val annotationsToAdd = additionalModelAnnotations.filterNot { it.typeName in existingAnnotationTypes }
                val annotatedModel =
                    if (annotationsToAdd.isEmpty()) model else model.toBuilder().addAnnotations(annotationsToAdd).build()
                ModelType(annotatedModel, packages.base)
            }
        val helper = KotlinxAdditionalProperties.helperSpec().takeIf { modelTypes.any { KotlinxAdditionalProperties.usesHelper(it.spec) } }
        return Models(modelTypes + listOfNotNull(helper?.let { ModelType(it, packages.base, modelsUtilsPackage(packages.base)) }))
    }

    private fun addParameterModel(
        models: MutableSet<TypeSpec>,
        schema: Schema,
        type: KotlinTypeInfo,
    ) {
        if (type is KotlinTypeInfo.Array) {
            addParameterModel(models, schema.itemsSchema, type.parameterizedType)
            return
        }
        if (type is KotlinTypeInfo.Map) {
            addParameterModel(models, schema.additionalPropertiesSchema, type.parameterizedType)
            return
        }
        val name = type.generatedModelClassName ?: return
        if (models.any { it.name == name }) return
        when (type) {
            is KotlinTypeInfo.Enum -> models.add(buildEnumClass(schema, type))
            is KotlinTypeInfo.Object, is KotlinTypeInfo.GeneratedTypedAdditionalProperties -> {
                val properties = schema.topLevelProperties(propertySettings, sourceApi.openApi3, schema)
                models.add(
                    standardDataClass(name, schema.safeName(), properties, schema, emptyList()).also {
                        registerCompositionModel(schema, it)
                    },
                )
                models.addAll(buildInLinedModels(properties, schema, schema.getDocumentUrl()))
            }
            else -> Unit
        }
    }

    private fun registerCompositionModel(
        schema: Schema,
        model: TypeSpec,
    ) {
        if (ModelCodeGenOptionType.SHARED_COMPOSITION_CONTRACTS !in options) return
        generatedCompositionSchemas[schema.jsonReference] = schema
        primaryModels.putIfAbsent(schema.jsonReference, model)
    }

    private fun registerCompositionSchemas(
        api: OpenApi3,
        documentUrl: String,
    ) {
        if (ModelCodeGenOptionType.SHARED_COMPOSITION_CONTRACTS !in options) return
        compositionSchemas.putAll(api.schemas.values.associateBy { it.jsonReference })
        val pending = ArrayDeque(api.schemas.values)
        val visited = mutableSetOf<String>()
        while (pending.isNotEmpty()) {
            val schema = pending.removeFirst()
            if (!schema.isPresent || !visited.add(schema.jsonReference)) continue
            val resolvedDocument =
                try {
                    URI(schema.jsonReference.substringBefore('#')).normalize()
                } catch (_: URISyntaxException) {
                    warnUnresolvedCompositionDocument(schema)
                    continue
                }
            if (resolvedDocument != URI(documentUrl).normalize() && (schema.isNamedComponent() || schema.isSourceDocumentRoot())) {
                val target =
                    try {
                        resolvedDocument.toURL()
                    } catch (_: MalformedURLException) {
                        warnUnresolvedCompositionDocument(schema)
                        continue
                    }
                val name =
                    if (schema.isSourceDocumentRoot()) {
                        compositionSchemas[schema.jsonReference] = schema
                        externalCompositionRoots.getOrPut(target.toExternalForm(), ::mutableSetOf).add(schema.jsonReference)
                        target.file
                            .substringAfterLast('/')
                            .substringBeforeLast('.')
                            .toModelClassName()
                    } else {
                        schema.componentKey()
                    }
                externalApiSchemas.getOrPut(target.toExternalForm(), ::mutableSetOf).add(name)
            }
            pending.addAll(schema.allOfSchemas + schema.oneOfSchemas)
        }
    }

    private fun warnUnresolvedCompositionDocument(schema: Schema) {
        logger.warning(
            "Skipping the external shared contract for '${schema.jsonReference}': its document could not be resolved. " +
                "Use a resolvable file or HTTP(S) reference for this schema.",
        )
    }

    private fun createModels(
        api: OpenApi3,
        schemas: List<SchemaInfo>,
    ): MutableSet<TypeSpec> {
        val candidateSchemas = schemas.map { it.schema }
        return schemas
            .map { if (direction == null) it else SchemaInfo(it.name, it.schema, direction) }
            .filterNot { it.schema.isSimpleType() && !it.schema.isNamedEnumUnion() }
            .onEach { schemaInfo ->
                val custom = schemaInfo.typeInfo as? KotlinTypeInfo.Custom
                if (ModelCodeGenOptionType.SHARED_COMPOSITION_CONTRACTS in options && custom?.isObject == true) {
                    mappedCompositionSchemas[schemaInfo.schema.jsonReference] = api to schemaInfo
                }
            }.filterNot { it.typeInfo is KotlinTypeInfo.Custom }
            .filterNot { it.schema.isOneOfWhereAllTypesInheritFromACommonAllOfSuperType() && it.schema.hasNoDiscriminator() }
            .flatMap { schemaInfo ->
                val properties =
                    schemaInfo.schema.topLevelProperties(
                        propertySettings,
                        api,
                        schemaInfo.schema,
                    )
                when {
                    properties.isNotEmpty() ||
                        (
                            (propertySettings.excludeReadOnly || propertySettings.excludeWriteOnly) &&
                                schemaInfo.schema
                                    .topLevelProperties(
                                        propertySettings.copy(excludeReadOnly = false, excludeWriteOnly = false),
                                        api,
                                        schemaInfo.schema,
                                    ).isNotEmpty()
                        ) ||
                        schemaInfo.typeInfo is KotlinTypeInfo.Enum ||
                        schemaInfo.schema.findOneOfSuperInterface(candidateSchemas).isNotEmpty() -> {
                        val primaryModel = buildPrimaryModel(api, schemaInfo, properties, schemas, candidateSchemas)
                        if (ModelCodeGenOptionType.SHARED_COMPOSITION_CONTRACTS in options ||
                            MutableSettings.serializationLibrary.isJackson
                        ) {
                            primaryModels[schemaInfo.schema.jsonReference] = primaryModel
                        }
                        val inlinedModels =
                            buildInLinedModels(properties, schemaInfo.schema, schemaInfo.schema.getDocumentUrl())
                        listOf(primaryModel) + inlinedModels
                    }

                    schemaInfo.typeInfo is KotlinTypeInfo.Array -> {
                        buildInlinedListDefinition(
                            schema = schemaInfo.schema,
                            schemaName = schemaInfo.schema.safeName(),
                            enclosingSchema = schemaInfo.schema,
                            apiDocUrl = schemaInfo.schema.getDocumentUrl(),
                        )
                    }

                    else -> {
                        emptyList()
                    }
                }
            }.toMutableSet()
    }

    private fun addMappedCompositionContracts(models: MutableSet<TypeSpec>) {
        SchemaCompositionRelationships(compositionSchemas.values).contractComponents().forEach { ancestor ->
            if (ancestor.jsonReference in mappedContractModels) return@forEach
            val (api, schemaInfo) = mappedCompositionSchemas[ancestor.jsonReference] ?: return@forEach
            val properties = ancestor.topLevelProperties(propertySettings, api, ancestor)
            mappedContractModels[ancestor.jsonReference] =
                standardDataClass(
                    ModelNameRegistry.getOrRegister(schemaInfo, direction = direction),
                    schemaInfo.schema.componentKey(),
                    properties,
                    ancestor,
                    emptyList(),
                )
            models.addAll(buildInLinedModels(properties, ancestor, ancestor.getDocumentUrl()))
        }
    }

    private fun buildPrimaryModel(
        api: OpenApi3,
        schemaInfo: SchemaInfo,
        properties: Collection<PropertyInfo>,
        allSchemas: List<SchemaInfo>,
        candidateSchemas: List<Schema> = allSchemas.map { it.schema },
    ): TypeSpec {
        val modelName = ModelNameRegistry.getOrRegister(schemaInfo, direction = direction)
        val schemaName = schemaInfo.schema.componentKey()
        return when {
            schemaInfo.typeInfo is KotlinTypeInfo.Enum -> buildEnumClass(schemaInfo.schema, schemaInfo.typeInfo)

            schemaInfo.schema.isOneOfSuperInterface() ->
                oneOfSuperInterface(
                    schema = schemaInfo.schema,
                    modelName = modelName,
                    discriminator = schemaInfo.schema.discriminator,
                    allSchemas = allSchemas,
                    members = schemaInfo.schema.oneOfSchemas,
                    oneOfSuperInterfaces = schemaInfo.schema.findOneOfSuperInterface(candidateSchemas),
                    isSubTypeDeductionEnabled = schemaInfo.schema.isSubTypeDeductionEnabled(),
                )

            schemaInfo.schema.isPolymorphicSuperType() && schemaInfo.schema.isPolymorphicSubType(api) ->
                polymorphicSuperSubType(
                    api.allOfDescendants(schemaInfo.schema, candidateSchemas),
                    modelName,
                    schemaName,
                    properties,
                    checkNotNull(schemaInfo.schema.getDiscriminatorForInlinedObjectUnderAllOf()),
                    schemaInfo.schema.getSuperType(api)!!.let { SchemaInfo(it.name!!, it) },
                    schemaInfo.schema.extensions,
                    schemaInfo.schema.findOneOfSuperInterface(candidateSchemas),
                    allSchemas,
                ).toBuilder().addDeprecation(schemaInfo.schema).build()

            schemaInfo.schema.isPolymorphicSuperType() ->
                polymorphicSuperType(
                    api.allOfDescendants(schemaInfo.schema, candidateSchemas),
                    modelName,
                    schemaName,
                    properties,
                    schemaInfo.schema.discriminator,
                    schemaInfo.schema.extensions,
                    schemaInfo.schema.findOneOfSuperInterface(candidateSchemas),
                    allSchemas,
                ).toBuilder().addDeprecation(schemaInfo.schema).build()

            schemaInfo.schema.isPolymorphicSubType(api) ->
                polymorphicSubType(
                    modelName,
                    schemaName,
                    properties,
                    schemaInfo.schema.getSuperType(api)!!.let { SchemaInfo(it.name!!, it) },
                    schemaInfo.schema.extensions,
                    schemaInfo.schema.findOneOfSuperInterface(candidateSchemas),
                ).toBuilder().addDeprecation(schemaInfo.schema).build()

            else ->
                standardDataClass(
                    modelName = modelName,
                    schemaName = schemaName,
                    properties = properties,
                    schema = schemaInfo.schema,
                    oneOfInterfaces = schemaInfo.schema.findOneOfSuperInterface(candidateSchemas),
                    allSchemas = allSchemas,
                )
        }
    }

    private fun buildInLinedModels(
        topLevelProperties: Collection<PropertyInfo>,
        enclosingSchema: Schema,
        apiDocUrl: String,
    ): List<TypeSpec> =
        topLevelProperties.flatMap {
            if (it.schema.isInExternalDocument(apiDocUrl)) {
                it.schema.captureMissingExternalSchemas(apiDocUrl)
                emptySet()
            } else {
                when (it) {
                    is PropertyInfo.ObjectInlinedField -> {
                        when {
                            it.isInherited -> {
                                emptySet() // Rely on the parent definition
                            }

                            it.schema.isOneOfSuperInterface() -> {
                                setOf(
                                    oneOfSuperInterface(
                                        schema = it.schema,
                                        modelName = ModelNameRegistry.getOrRegister(it.schema, enclosingSchema, direction = direction),
                                        discriminator = it.schema.discriminator,
                                        allSchemas = sourceApi.allSchemas,
                                        members = it.schema.oneOfSchemas,
                                        oneOfSuperInterfaces = it.schema.findOneOfSuperInterface(sourceApiSchemas),
                                        isSubTypeDeductionEnabled = it.schema.isSubTypeDeductionEnabled(),
                                    ),
                                )
                            }

                            else -> {
                                val props =
                                    it.schema.topLevelProperties(
                                        propertySettings,
                                        sourceApi.openApi3,
                                        enclosingSchema,
                                    )
                                val currentModel =
                                    standardDataClass(
                                        ModelNameRegistry.getOrRegister(it.schema, enclosingSchema, direction = direction),
                                        it.name,
                                        props,
                                        it.schema,
                                        oneOfInterfaces = emptyList(),
                                    ).also { model -> registerCompositionModel(it.schema, model) }
                                val inlinedModels = buildInLinedModels(props, enclosingSchema, apiDocUrl)
                                inlinedModels + currentModel
                            }
                        }
                    }

                    is PropertyInfo.ObjectRefField -> emptySet() // Not an inlined definition, so do nothing

                    is PropertyInfo.OneOfInlinedField ->
                        if (it.isInherited) {
                            emptySet() // Rely on the parent definition
                        } else {
                            setOf(
                                oneOfSuperInterface(
                                    schema = it.schema,
                                    modelName = ModelNameRegistry.getOrRegister(it.schema, enclosingSchema, direction = direction),
                                    discriminator = it.schema.discriminator,
                                    allSchemas = sourceApi.allSchemas,
                                    members = it.schema.oneOfSchemas,
                                    oneOfSuperInterfaces = it.schema.findOneOfSuperInterface(sourceApiSchemas),
                                    isSubTypeDeductionEnabled = it.schema.isSubTypeDeductionEnabled(),
                                ),
                            )
                        }

                    is PropertyInfo.UninhabitableField -> emptySet()
                    is PropertyInfo.MapField -> buildMapModel(it, enclosingSchema, apiDocUrl)

                    is PropertyInfo.AdditionalProperties ->
                        if (it.schema.isComplexTypedAdditionalProperties("additionalProperties")) {
                            val props = it.schema.topLevelProperties(propertySettings, sourceApi.openApi3, enclosingSchema)
                            val currentModel =
                                standardDataClass(
                                    modelName =
                                        ModelNameRegistry.getOrRegister(
                                            it.schema,
                                            valueSuffix = it.schema.isInlinedTypedAdditionalProperties(),
                                            direction = direction,
                                        ),
                                    schemaName = it.name,
                                    properties = props,
                                    schema = it.schema,
                                    oneOfInterfaces = emptyList(),
                                ).also { model -> registerCompositionModel(it.schema, model) }
                            buildInLinedModels(props, enclosingSchema, apiDocUrl) + currentModel
                        } else {
                            emptySet()
                        }

                    is PropertyInfo.Field ->
                        if (it.typeInfo is KotlinTypeInfo.Enum && !it.isInherited) {
                            setOf(buildEnumClass(it.schema.singleAggregatedEnumAliasSchema() ?: it.schema, it.typeInfo))
                        } else if (!it.isInherited && it.schema.isInlinedOneOfSuperInterface()) {
                            setOf(
                                oneOfSuperInterface(
                                    schema = it.schema,
                                    modelName = ModelNameRegistry.getOrRegister(it.schema, enclosingSchema, direction = direction),
                                    discriminator = it.schema.discriminator,
                                    allSchemas = sourceApi.allSchemas,
                                    members = it.schema.oneOfSchemas,
                                    oneOfSuperInterfaces = it.schema.findOneOfSuperInterface(sourceApiSchemas),
                                    isSubTypeDeductionEnabled = it.schema.isSubTypeDeductionEnabled(),
                                ),
                            )
                        } else {
                            emptySet()
                        }

                    is PropertyInfo.ListField ->
                        if (it.isInherited || it.schema.hasInlinedItemsSchemaWithOneOf() || it.schema.hasInlinedItemsSchemaOfTypeObject()) {
                            emptySet() // Top-level array interfaces/classes are generated by createModels()
                        } else {
                            buildInlinedListDefinition(it.schema, it.name, enclosingSchema, apiDocUrl)
                        }

                    is PropertyInfo.OneOfAny ->
                        if (it.schema.isInlinedOneOfSuperInterface()) {
                            setOf(
                                oneOfSuperInterface(
                                    schema = it.schema,
                                    modelName = ModelNameRegistry.getOrRegister(it.schema, enclosingSchema, direction = direction),
                                    discriminator = it.schema.discriminator,
                                    allSchemas = sourceApi.allSchemas,
                                    members = it.schema.oneOfSchemas,
                                    oneOfSuperInterfaces = it.schema.findOneOfSuperInterface(sourceApiSchemas),
                                    isSubTypeDeductionEnabled = it.schema.isSubTypeDeductionEnabled(),
                                ),
                            )
                        } else {
                            emptySet()
                        }
                }
            }
        }

    private fun buildInlinedListDefinition(
        schema: Schema,
        schemaName: String,
        enclosingSchema: Schema,
        apiDocUrl: String,
        seenArraySchemas: Set<String> = emptySet(),
    ): Collection<TypeSpec> =
        schema.itemsSchema.let { items ->
            when {
                items.isInlinedObjectDefinition() || items.isInlinedObjectDefinitionUnderTopLevelArrayDefinition() ->
                    items
                        .topLevelProperties(
                            propertySettings,
                            sourceApi.openApi3,
                            enclosingSchema,
                        ).let { props ->
                            buildInLinedModels(
                                topLevelProperties = props,
                                enclosingSchema = enclosingSchema,
                                apiDocUrl = apiDocUrl,
                            ) +
                                standardDataClass(
                                    modelName = ModelNameRegistry.getOrRegister(schema, enclosingSchema, direction = direction),
                                    schemaName = schemaName,
                                    properties = props,
                                    schema = schema,
                                    oneOfInterfaces = emptyList(),
                                ).also { registerCompositionModel(items, it) }
                        }

                items.isInlinedEnumDefinition() ->
                    setOf(
                        buildEnumClass(
                            items,
                            KotlinTypeInfo.from(items, "items", enclosingSchema, direction = direction) as KotlinTypeInfo.Enum,
                        ),
                    )

                items.isInlinedOneOfSuperInterface() || items.isInlinedOneOfUnderTopLevelArrayDefinition() ->
                    setOf(
                        oneOfSuperInterface(
                            schema = items,
                            modelName = ModelNameRegistry.getOrRegister(schema, enclosingSchema, direction = direction),
                            discriminator = items.discriminator,
                            allSchemas = sourceApi.allSchemas,
                            members = items.oneOfSchemas,
                            oneOfSuperInterfaces = items.findOneOfSuperInterface(sourceApiSchemas),
                            isSubTypeDeductionEnabled = items.isSubTypeDeductionEnabled(),
                        ),
                    )

                items.type == OasType.Array.type && items.name != null && items.name in seenArraySchemas -> emptySet()

                items.type == OasType.Array.type ->
                    buildInlinedListDefinition(
                        items,
                        items.safeName(),
                        enclosingSchema,
                        apiDocUrl,
                        schema.name?.let { seenArraySchemas + it } ?: seenArraySchemas,
                    )

                else -> emptySet()
            }
        }

    private fun captureExternalResponseSchemas() {
        val documentUrl = sourceApi.baseUri.toURL().toExternalForm()
        val visited = mutableSetOf<String>()
        sourceApi.openApi3.paths.values
            .asSequence()
            .flatMap { it.operations.values }
            .flatMap { it.responses.values }
            .flatMap { it.contentMediaTypes.values }
            .map { it.schema }
            .filter { it.isPresent && it.documentUrl?.let { url -> url != documentUrl } == true }
            .forEach { it.captureMissingExternalSchemas(documentUrl, visited, namedComponentsOnly = true) }
    }

    private fun Schema.captureMissingExternalSchemas(apiDocUrl: String) {
        captureMissingExternalSchemas(apiDocUrl, mutableSetOf())
    }

    private fun Schema.captureMissingExternalSchemas(
        apiDocUrl: String,
        visited: MutableSet<String>,
        namedComponentsOnly: Boolean = false,
    ) {
        if (!visited.add("${getDocumentUrl()}#${name ?: jsonPathFromRoot}")) return
        nestedSchemas().forEach { schema ->
            val docUrl = if (namedComponentsOnly) schema.documentUrl else schema.getDocumentUrl()
            if (docUrl != null && docUrl != apiDocUrl && (!namedComponentsOnly || schema.isNamedComponent())) {
                try {
                    val name = if (namedComponentsOnly) schema.componentKey() else schema.safeName()
                    externalApiSchemas.getOrPut(docUrl) { mutableSetOf() }.add(name)
                } catch (_: MalformedURLException) {
                    // skip
                }
            }
            schema.captureMissingExternalSchemas(apiDocUrl, visited, namedComponentsOnly)
        }
    }

    private fun Schema.isInExternalDocument(apiDocUrl: String): Boolean {
        val docUrl = getDocumentUrl()
        return docUrl != apiDocUrl
    }

    private fun Schema.getDocumentUrl(): String = documentUrl ?: "Not Found"

    private fun Schema.nestedSchemas() =
        (
            allOfSchemas + anyOfSchemas + oneOfSchemas + itemsSchema + additionalPropertiesSchema +
                this + this.properties.map { it.value }
        ).filter { it.isPresent }

    private fun buildEnumClass(
        schema: Schema,
        enum: KotlinTypeInfo.Enum,
    ): TypeSpec {
        val enumType = generatedType(packages.base, enum.enumClassName)
        val isFaultTolerant =
            enum.isFaultTolerant ||
                options.contains(ModelCodeGenOptionType.FAULT_TOLERANT_ENUMS) ||
                schema.isOpenEnumDefinition()

        val classBuilder =
            TypeSpec
                .enumBuilder(enumType)
                .addDeprecation(schema)
                .apply { schema.toKDoc()?.let { addKdoc(it) } }
                .primaryConstructor(
                    FunSpec
                        .constructorBuilder()
                        .addParameter("value", String::class)
                        .build(),
                ).addQuarkusReflectionAnnotation()
                .addMicronautIntrospectedAnnotation()
                .addMicronautReflectionAnnotation()

        enum.entries.forEach {
            val enumConstantBuilder =
                TypeSpec
                    .anonymousClassBuilder()
                    .addSuperclassConstructorParameter("%S", it)
            serializationAnnotations.addEnumConstantAnnotation(enumConstantBuilder, it)
            classBuilder.addEnumConstant(
                it.toEnumName(),
                enumConstantBuilder.build(),
            )
        }

        // Add UNRECOGNIZED fallback entry for fault-tolerant enums
        if (isFaultTolerant) {
            val unrecognizedConstantBuilder =
                TypeSpec
                    .anonymousClassBuilder()
                    .addSuperclassConstructorParameter("%S", "UNRECOGNIZED")
            serializationAnnotations.addEnumConstantAnnotation(unrecognizedConstantBuilder, "UNRECOGNIZED")
            serializationAnnotations.addEnumDefaultAnnotation(unrecognizedConstantBuilder, "UNRECOGNIZED")
            classBuilder.addEnumConstant(
                "UNRECOGNIZED",
                unrecognizedConstantBuilder.build(),
            )
        }

        val valuePropSpecBuilder = PropertySpec.builder("value", String::class).initializer("value")
        serializationAnnotations.addEnumPropertyAnnotation(valuePropSpecBuilder)
        classBuilder.addProperty(valuePropSpecBuilder.build())

        // Add toString() override that returns the value property
        val toStringBuilder =
            FunSpec
                .builder("toString")
                .addModifiers(KModifier.OVERRIDE)
                .returns(String::class)
                .addStatement("return value")

        classBuilder.addFunction(toStringBuilder.build())

        val companionBuilder =
            TypeSpec
                .companionObjectBuilder()
                .addProperty(
                    PropertySpec
                        .builder("mapping", createMapOfStringToNonNullType(enumType))
                        .initializer("entries.associateBy(%T::value)", enumType)
                        .addModifiers(KModifier.PRIVATE)
                        .build(),
                )

        // Modify fromValue to return UNRECOGNIZED for fault-tolerant enums, or nullable for regular enums
        if (isFaultTolerant) {
            companionBuilder.addFunction(
                FunSpec
                    .builder("fromValue")
                    .addParameter(ParameterSpec.builder("value", String::class).build())
                    .returns(enumType)
                    .addStatement("return mapping[value] ?: UNRECOGNIZED")
                    .build(),
            )
        } else {
            companionBuilder.addFunction(
                FunSpec
                    .builder("fromValue")
                    .addParameter(ParameterSpec.builder("value", String::class).build())
                    .returns(enumType.copy(nullable = true))
                    .addStatement("return mapping[value]")
                    .build(),
            )
        }

        val companion = companionBuilder.build()

        if (isFaultTolerant) {
            serializationAnnotations.addFaultTolerantEnumSerializer(classBuilder, enumType)
        }

        // Only Micronaut Serde needs @Serdeable on enums; Jackson and kotlinx don't need it
        if (options.contains(ModelCodeGenOptionType.MICRONAUT_SERDEABLE)) {
            serializationAnnotations.addClassAnnotation(classBuilder)
        }

        return classBuilder.addType(companion).build()
    }

    private fun buildMapModel(
        mapField: PropertyInfo.MapField,
        enclosingSchema: Schema,
        apiDocUrl: String,
    ): List<TypeSpec> {
        val schema = mapField.schema.additionalPropertiesSchema
        if (!schema.isComplexTypedAdditionalProperties("additionalProperties")) return emptyList()

        val props = schema.topLevelProperties(propertySettings, sourceApi.openApi3, enclosingSchema)
        val currentModel =
            standardDataClass(
                modelName =
                    ModelNameRegistry.getOrRegister(
                        schema,
                        valueSuffix = schema.isInlinedTypedAdditionalProperties(),
                        direction = direction,
                    ),
                schemaName = schema.safeName(),
                properties = props,
                schema = schema,
                oneOfInterfaces = emptyList(),
            ).also { registerCompositionModel(schema, it) }
        return buildInLinedModels(props, enclosingSchema, apiDocUrl) + currentModel
    }

    private fun standardDataClass(
        modelName: String,
        schemaName: String,
        properties: Collection<PropertyInfo>,
        schema: Schema,
        oneOfInterfaces: List<Schema>,
        allSchemas: List<SchemaInfo> = sourceApi.allSchemas,
    ): TypeSpec {
        val name = generatedType(packages.base, modelName)
        val generateObject = properties.isEmpty()
        val builder =
            if (generateObject) {
                TypeSpec.objectBuilder(name)
            } else {
                TypeSpec.classBuilder(name)
            }
        val classBuilder =
            builder
                .addDeprecation(schema)
                .apply { schema.toKDoc()?.let { addKdoc(it) } }
                .addSerializableInterface()
                .addQuarkusReflectionAnnotation()
                .addMicronautIntrospectedAnnotation()
                .addMicronautReflectionAnnotation()
                .addCompanionObject()
        for (oneOfInterface in oneOfInterfaces) {
            val interfaceName =
                ModelNameRegistry.getBySchema(oneOfInterface, direction = direction)
                    ?: ModelNameRegistry.getOrRegister(oneOfInterface, direction = direction)

            classBuilder
                .addSuperinterface(generatedType(packages.base, interfaceName))
        }
        val contentPolymorphicAnalyzer =
            if (serializationAnnotations.supportsContentPolymorphicSerializer && oneOfInterfaces.any { it.hasDiscriminator() }) {
                contentPolymorphicOneOfAnalyzer(allSchemas.map { it.schema })
            } else {
                null
            }
        val isContentPolymorphicMember = contentPolymorphicAnalyzer?.isContentPolymorphicMember(schema) == true
        oneOfInterfaces
            .filterNot { contentPolymorphicAnalyzer?.isContentPolymorphicUnion(it) == true }
            .mapNotNull { it.discriminator.mappingKeyForSchemaName(schemaName) }
            .distinct()
            .forEach { serializationAnnotations.addSubtypeMappingAnnotation(classBuilder, it) }

        if (!generateObject) {
            if (oneOfInterfaces.isNotEmpty()) {
                properties.addToClass(
                    schemaName = schemaName,
                    classBuilder = classBuilder,
                    classType =
                        ClassSettings(
                            polymorphyType = ClassSettings.PolymorphyType.ONE_OF,
                            extensions = schema.extensions,
                            keepDiscriminatorProperties = isContentPolymorphicMember,
                            discriminatorDefaults =
                                if (isContentPolymorphicMember) {
                                    contentPolymorphicAnalyzer.discriminatorDefaultsFor(schema)
                                } else {
                                    emptyMap()
                                },
                        ),
                )
            } else {
                properties.addToClass(
                    schemaName = schemaName,
                    classBuilder = classBuilder,
                    classType = ClassSettings(ClassSettings.PolymorphyType.NONE, schema.extensions),
                )
            }
        }

        serializationAnnotations.addClassAnnotation(classBuilder)
        classBuilder.addAdditionalPropertiesSerializer(
            modelName,
            properties,
            oneOfInterfaces.firstNotNullOfOrNull { it.discriminator.propertyName },
        )

        val classTypeSpec = classBuilder.build()

        return if (classBuilder.propertySpecs.isNotEmpty()) {
            classTypeSpec
        } else {
            // properties have been filtered out in generation process so return an object instead
            classTypeSpec.toObjectTypeSpec()
        }
    }

    private fun polymorphicSuperSubType(
        descendants: List<Schema>,
        modelName: String,
        schemaName: String,
        properties: Collection<PropertyInfo>,
        discriminator: Discriminator,
        superType: SchemaInfo,
        extensions: Map<String, Any>,
        oneOfSuperInterfaces: List<Schema>,
        allSchemas: List<SchemaInfo>,
    ): TypeSpec =
        with(FunSpec.constructorBuilder()) {
            TypeSpec
                .classBuilder(generatedType(packages.base, modelName))
                .buildPolymorphicSubType(
                    schemaName,
                    properties.filter(PropertyInfo::isInherited),
                    superType,
                    extensions,
                    oneOfSuperInterfaces,
                    this,
                ).buildPolymorphicSuperType(
                    descendants,
                    modelName,
                    schemaName,
                    properties.filterNot(PropertyInfo::isInherited),
                    discriminator,
                    extensions,
                    oneOfSuperInterfaces,
                    allSchemas,
                    this,
                ).build()
        }

    private fun oneOfSuperInterface(
        schema: Schema,
        modelName: String,
        discriminator: Discriminator?,
        allSchemas: List<SchemaInfo>,
        members: List<Schema>,
        oneOfSuperInterfaces: List<Schema>,
        isSubTypeDeductionEnabled: Boolean,
    ): TypeSpec {
        val modelType = generatedType(packages.base, modelName)
        val interfaceBuilder =
            TypeSpec
                .interfaceBuilder(modelType)
                .addDeprecation(schema)
                .addModifiers(KModifier.SEALED)

        val useContentPolymorphicSerializer =
            serializationAnnotations.supportsContentPolymorphicSerializer &&
                discriminator != null &&
                discriminator.propertyName != null &&
                contentPolymorphicOneOfAnalyzer(allSchemas.map { it.schema }).isContentPolymorphicUnion(schema)

        if (useContentPolymorphicSerializer) {
            val mappings = getFlattenedDiscriminatorMappings(discriminator, members, allSchemas, modelName)
            val kotlinMappings =
                mappings.mapValues { (_, memberSchema) ->
                    toModelType(
                        packages.base,
                        KotlinTypeInfo.from(memberSchema.schema, memberSchema.name, direction = direction),
                    )
                }
            serializationAnnotations.addContentPolymorphicSerializer(
                interfaceBuilder,
                modelType,
                discriminator.propertyName!!,
                kotlinMappings,
            )
        } else {
            serializationAnnotations.addClassAnnotation(interfaceBuilder)

            if (discriminator != null && discriminator.propertyName != null) {
                serializationAnnotations.addBasePolymorphicTypeAnnotation(interfaceBuilder, discriminator.propertyName!!)

                val mappings = getFlattenedDiscriminatorMappings(discriminator, members, allSchemas, modelName)

                val kotlinMappings =
                    mappings.mapValues { (_, schema) ->
                        toModelType(
                            packages.base,
                            KotlinTypeInfo.from(schema.schema, schema.name, direction = direction),
                        )
                    }
                serializationAnnotations.addPolymorphicSubTypesAnnotation(interfaceBuilder, kotlinMappings)
            } else if (isSubTypeDeductionEnabled) {
                val subTypeNames =
                    members.map { member ->
                        toModelType(packages.base, KotlinTypeInfo.from(member, member.safeName(), direction = direction))
                    }
                serializationAnnotations.addPolymorphicSubTypeDeductionAnnotation(interfaceBuilder, subTypeNames)
            }
        }

        for (oneOfSuperInterface in oneOfSuperInterfaces) {
            val interfaceName =
                ModelNameRegistry.getBySchema(oneOfSuperInterface, direction = direction)
                    ?: ModelNameRegistry.getOrRegister(oneOfSuperInterface, direction = direction)

            interfaceBuilder.addSuperinterface(generatedType(packages.base, interfaceName))
        }

        interfaceBuilder
            .addQuarkusReflectionAnnotation()
            .addMicronautIntrospectedAnnotation()
            .addMicronautReflectionAnnotation()

        return interfaceBuilder.build().also { registerCompositionModel(schema, it) }
    }

    private fun getFlattenedDiscriminatorMappings(
        discriminator: Discriminator,
        members: List<Schema>,
        allSchemas: List<SchemaInfo>,
        modelName: String,
    ): Map<String, SchemaInfo> {
        val directMappings = getDiscriminatorMappingsOrDefault(discriminator, members, allSchemas, modelName)

        // Expand mappings for members that are themselves oneOf sealed interfaces
        val expandedMappings =
            directMappings
                .flatMap { (key, schemaInfo) ->
                    val schema = schemaInfo.schema
                    if (schema.isOneOfSuperInterface() &&
                        schema.discriminator.propertyName != null &&
                        schema.discriminator.propertyName == discriminator.propertyName
                    ) {
                        val nestedMappings =
                            getDiscriminatorMappingsOrDefault(
                                discriminator = schema.discriminator,
                                members = schema.oneOfSchemas,
                                allSchemas = allSchemas,
                                modelName = schema.name!!,
                            )
                        nestedMappings.entries.map { (nestedKey, nestedSchema) ->
                            nestedKey to nestedSchema
                        }
                    } else {
                        listOf(key to schemaInfo)
                    }
                }.toMap()

        return expandedMappings
    }

    private fun getDiscriminatorMappingsOrDefault(
        discriminator: Discriminator,
        members: List<Schema>,
        allSchemas: List<SchemaInfo>,
        modelName: String,
    ): Map<String, SchemaInfo> {
        val mappings =
            if (discriminator.mappings.isEmpty()) {
                // No explicit mappings: default to schema name matching
                members
                    .mapNotNull { member ->
                        val schema = allSchemas.find { it.name == member.name }
                        if (schema == null) {
                            logger.warning("Could not find schema for member ${member.name} in oneOf super interface $modelName!")
                            null
                        } else {
                            member.name!! to schema // Key by member name
                        }
                    }.toMap()
            } else {
                // Explicit mappings present: key by the mapping key (discriminator value)
                discriminator.mappings
                    .mapNotNull { (mappingKey, ref) ->
                        val schema = allSchemas.find { ref.endsWith("/${it.name}") }
                        if (schema == null) {
                            logger.warning("Mapping $mappingKey -> $ref does not match any schema in oneOf super interface $modelName!")
                            null
                        } else {
                            mappingKey to schema // Key by mapping key (not by schema name)
                        }
                    }.toMap()
            }
        return mappings
    }

    private fun polymorphicSuperType(
        descendants: List<Schema>,
        modelName: String,
        schemaName: String,
        properties: Collection<PropertyInfo>,
        discriminator: Discriminator,
        extensions: Map<String, Any>,
        oneOfSuperInterfaces: List<Schema>,
        allSchemas: List<SchemaInfo>,
    ): TypeSpec =
        TypeSpec
            .classBuilder(generatedType(packages.base, modelName))
            .buildPolymorphicSuperType(
                descendants = descendants,
                modelName = modelName,
                schemaName = schemaName,
                properties = properties,
                discriminator = discriminator,
                extensions = extensions,
                oneOfSuperInterfaces = oneOfSuperInterfaces,
                allSchemas = allSchemas,
            ).build()

    private fun TypeSpec.Builder.buildPolymorphicSuperType(
        descendants: List<Schema>,
        modelName: String,
        schemaName: String,
        properties: Collection<PropertyInfo>,
        discriminator: Discriminator,
        extensions: Map<String, Any>,
        oneOfSuperInterfaces: List<Schema>,
        allSchemas: List<SchemaInfo>,
        constructorBuilder: FunSpec.Builder = FunSpec.constructorBuilder(),
    ): TypeSpec.Builder {
        this.addModifiers(if (openAllOfParents) KModifier.OPEN else KModifier.SEALED)
        serializationAnnotations.addBasePolymorphicTypeAnnotation(this, discriminator.propertyName!!)
        this.modifiers.remove(KModifier.DATA)

        for (oneOfSuperInterface in oneOfSuperInterfaces) {
            val interfaceName =
                ModelNameRegistry.getBySchema(oneOfSuperInterface, direction = direction)
                    ?: ModelNameRegistry.getOrRegister(oneOfSuperInterface, direction = direction)

            this.addSuperinterface(generatedType(packages.base, interfaceName))
        }

        val descendantRefs = descendants.map { it.jsonReference }.toSet()
        val subTypes =
            allSchemas
                .filter { it.schema.jsonReference in descendantRefs }
                .filter { model ->
                    model.schema.allOfAncestors().firstOrNull { it.isPolymorphicSuperType() }?.let { allOfRef ->
                        ModelNameRegistry.getOrRegister(allOfRef, direction = direction) == modelName &&
                            (
                                allOfRef.discriminator == discriminator ||
                                    allOfRef.allOfSchemas.any { it.discriminator == discriminator }
                            )
                    } == true
                }

        val discriminatorType = properties.firstOrNull { it.oasKey == discriminator.propertyName }?.typeInfo
        val parentTypeIds = if (openAllOfParents) discriminator.parentTypeIds(schemaName, discriminatorType) else emptyList()
        val parentMappings = parentTypeIds.associateWith { generatedType(packages.base, modelName) }
        val mappings: Map<String, TypeName> =
            subTypes
                .map { schemaInfo ->
                    discriminator.getDiscriminatorMappings(schemaInfo)
                }.toMapList()
                .firstValueMap() + parentMappings

        val maybeEnumDiscriminator =
            properties
                .firstOrNull { if (openAllOfParents) it.oasKey == discriminator.propertyName else it.name == discriminator.propertyName }
                ?.typeInfo as? KotlinTypeInfo.Enum

        serializationAnnotations.addPolymorphicSubTypesAnnotation(this, mappings, maybeEnumDiscriminator)
        this
            .addQuarkusReflectionAnnotation()
            .addMicronautIntrospectedAnnotation()
            .addMicronautReflectionAnnotation()

        properties.addToClass(
            schemaName,
            constructorBuilder,
            this,
            ClassSettings(
                ClassSettings.PolymorphyType.SUPER,
                extensions,
                isOpenSuperType = openAllOfParents,
                parentDiscriminatorValue = parentTypeIds.firstOrNull(),
            ),
        )

        if (openAllOfParents) addParentValueMethods(modelName)

        serializationAnnotations.addClassAnnotation(this)
        return this
    }

    private fun polymorphicSubType(
        modelName: String,
        schemaName: String,
        properties: Collection<PropertyInfo>,
        superType: SchemaInfo,
        extensions: Map<String, Any>,
        oneOfSuperInterfaces: List<Schema>,
    ): TypeSpec =
        TypeSpec
            .classBuilder(generatedType(packages.base, modelName))
            .buildPolymorphicSubType(schemaName, properties, superType, extensions, oneOfSuperInterfaces)
            .also {
                val discriminator =
                    superType.schema.discriminator
                        .takeIf { it.propertyName != null }
                        ?.propertyName
                        ?: superType.schema.getDiscriminatorForInlinedObjectUnderAllOf()?.propertyName
                it.addAdditionalPropertiesSerializer(modelName, properties, discriminator)
            }.build()

    private fun TypeSpec.Builder.buildPolymorphicSubType(
        schemaName: String,
        allProperties: Collection<PropertyInfo>,
        superType: SchemaInfo,
        extensions: Map<String, Any>,
        oneOfSuperInterfaces: List<Schema>,
        constructorBuilder: FunSpec.Builder = FunSpec.constructorBuilder(),
    ): TypeSpec.Builder {
        this
            .addSerializableInterface()
            .addQuarkusReflectionAnnotation()
            .addMicronautIntrospectedAnnotation()
            .addMicronautReflectionAnnotation()
            .addCompanionObject()
            .superclass(
                toModelType(
                    packages.base,
                    KotlinTypeInfo.from(superType.schema, superType.name, direction = direction),
                ),
            )

        for (oneOfSuperInterface in oneOfSuperInterfaces) {
            val interfaceName =
                ModelNameRegistry.getBySchema(oneOfSuperInterface, direction = direction)
                    ?: ModelNameRegistry.getOrRegister(oneOfSuperInterface, direction = direction)
            this.addSuperinterface(generatedType(packages.base, interfaceName))
        }

        val superTypeDiscriminator =
            superType.schema.discriminator.takeIf { it.propertyName != null }
                ?: superType.schema.getDiscriminatorForInlinedObjectUnderAllOf()
        superTypeDiscriminator?.let { discriminator ->
            val mappingKey = discriminator.mappingKeyForSchemaName(schemaName) ?: schemaName
            serializationAnnotations.addSubtypeMappingAnnotation(this, mappingKey)
        }

        val properties =
            superType.schema.getDiscriminatorForInlinedObjectUnderAllOf()?.let { discriminator ->
                allProperties.filterNot {
                    when (it) {
                        is PropertyInfo.Field ->
                            it.isPolymorphicDiscriminator && it.name != discriminator.propertyName

                        else -> false
                    }
                }
            } ?: allProperties

        properties.addToClass(
            schemaName,
            constructorBuilder,
            this,
            ClassSettings(
                ClassSettings.PolymorphyType.SUB,
                extensions,
                hasOpenSuperType = openAllOfParents && superTypeDiscriminator != null,
            ),
        )

        serializationAnnotations.addClassAnnotation(this)
        return this
    }

    private fun Collection<PropertyInfo>.addToClass(
        schemaName: String,
        constructorBuilder: FunSpec.Builder = FunSpec.constructorBuilder(),
        classBuilder: TypeSpec.Builder,
        classType: ClassSettings,
    ): TypeSpec.Builder {
        // Sealed supertype properties carry no validation annotations (see PropertyUtils.addToClass),
        // so the container element annotation must be suppressed there too.
        this.forEach { property ->
            val propertyValidationAnnotations =
                validationAnnotations.takeIf {
                    (classType.polymorphyType != ClassSettings.PolymorphyType.SUPER || classType.isOpenSuperType) &&
                        !classType.inheritsCascadedValidation(property)
                }
            val propertyType =
                if (property is PropertyInfo.AdditionalProperties &&
                    property.typeInfo is KotlinTypeInfo.Object &&
                    MutableSettings.serializationLibrary.isJackson
                ) {
                    KotlinTypeInfo.GeneratedTypedAdditionalProperties(checkNotNull(property.typeInfo.generatedModelClassName))
                } else {
                    property.typeInfo
                }
            property.addToClass(
                schemaName = schemaName,
                type =
                    toModelType(
                        packages.base,
                        propertyType,
                        property.isNullable(classType),
                        propertyValidationAnnotations,
                        property.schema,
                    ),
                parameterizedType =
                    toClassName(
                        packages.base,
                        propertyType,
                    ),
                classBuilder = classBuilder,
                constructorBuilder = constructorBuilder,
                classSettings = classType,
                validationAnnotations = validationAnnotations,
                serializationAnnotations = serializationAnnotations,
                jacksonNullabilityMode = jacksonNullabilityMode,
            )
        }
        if (constructorBuilder.parameters.isNotEmpty() && classBuilder.modifiers.isEmpty()) {
            classBuilder.addModifiers(
                KModifier.DATA,
            )
        }
        sortConstructorParameters(constructorBuilder, classType)
        return classBuilder.primaryConstructor(constructorBuilder.build())
    }

    private fun sortConstructorParameters(
        constructorBuilder: FunSpec.Builder,
        classType: ClassSettings,
    ) {
        if (classType.polymorphyType != ClassSettings.PolymorphyType.NONE) {
            constructorBuilder.parameters.sortBy { it.defaultValue?.toString() != "null" && it.defaultValue != null }
        }
    }

    private fun Discriminator.getDiscriminatorMappings(schemaInfo: SchemaInfo): Map<String, TypeName> =
        JacksonMetadata.discriminatorMappings(
            this,
            schemaInfo.schema,
            toModelType(packages.base, KotlinTypeInfo.from(schemaInfo.schema, schemaInfo.name, direction = direction)),
        )

    private fun Discriminator.parentTypeIds(
        schemaName: String,
        type: KotlinTypeInfo?,
    ): List<String> {
        val explicit = mappings.filterValues { it.substringAfterLast('/') == schemaName }.keys
        val candidates = explicit.ifEmpty { setOf(schemaName) }
        return candidates.filter { value ->
            val problem =
                when {
                    explicit.isEmpty() && value in mappings -> "the discriminator value '$value' is mapped to another schema"
                    type is KotlinTypeInfo.Enum && value !in type.entries -> "the discriminator enum has no member '$value'"
                    type != null && type !is KotlinTypeInfo.Enum && type != KotlinTypeInfo.Text ->
                        "the discriminator is not a string or string enum"
                    else -> null
                }
            if (problem != null) {
                logger.warning(
                    "Not registering open parent '$schemaName': $problem. " +
                        "Use a string discriminator with a matching self-mapping/enum value, or use SEALED_CLASSES_FOR_ALL_OF.",
                )
            }
            problem == null
        }
    }

    private fun TypeSpec.Builder.addParentValueMethods(modelName: String) {
        val properties = propertySpecs.toList()
        val values = properties.map { CodeBlock.of("this.%N", it) }.joinToCode(", ")
        val equality =
            properties
                .map { CodeBlock.of("%T.deepEquals(this.%N, other.%N)", java.util.Objects::class, it, it) }
                .joinToCode(" && ")
                .takeUnless { properties.isEmpty() } ?: CodeBlock.of("true")
        addFunction(
            FunSpec
                .builder("equals")
                .addModifiers(KModifier.OVERRIDE)
                .addParameter("other", Any::class.asTypeName().copy(nullable = true))
                .returns(Boolean::class)
                .addStatement("if (this === other) return true")
                .addStatement("if (other == null || this::class != other::class) return false")
                .addStatement("other as %T", generatedType(packages.base, modelName))
                .addStatement("return %L", equality)
                .build(),
        )
        addFunction(
            FunSpec
                .builder("hashCode")
                .addModifiers(KModifier.OVERRIDE)
                .returns(Int::class)
                .addStatement(
                    "return %T.deepHashCode(arrayOf<%T>(%L))",
                    java.util.Arrays::class,
                    Any::class.asTypeName().copy(nullable = true),
                    values,
                ).build(),
        )
        val text = CodeBlock.builder().add("%S", "$modelName(")
        properties.forEachIndexed { index, property ->
            text.add(" + %S + this.%N", "${if (index == 0) "" else ", "}${property.name}=", property)
            val rawType = property.type.copy(nullable = false)
            if (rawType is ClassName && rawType.packageName == "kotlin" && rawType.simpleName.endsWith("Array")) {
                text.add(if (property.type.isNullable) "?.contentToString()" else ".contentToString()")
            }
        }
        text.add(" + %S", ")")
        addFunction(
            FunSpec
                .builder(
                    "toString",
                ).addModifiers(KModifier.OVERRIDE)
                .returns(String::class)
                .addStatement("return %L", text.build())
                .build(),
        )
    }

    private fun <K, V> List<Map<K, V>>.toMapList(): Map<K, List<V>> =
        asSequence()
            .flatMap {
                it.asSequence()
            }.groupBy({ it.key }, { it.value })

    private fun <K, V> Map<K, List<V>>.firstValueMap(): Map<K, V> = map { it.key to it.value.first() }.toMap()

    private fun TypeSpec.Builder.addSerializableInterface(): TypeSpec.Builder {
        if (options.any { it == ModelCodeGenOptionType.JAVA_SERIALIZATION }) {
            this.addSuperinterface(Serializable::class)
        }
        return this
    }

    private fun TypeSpec.Builder.addQuarkusReflectionAnnotation(): TypeSpec.Builder =
        this.addOptionalAnnotation(
            ModelCodeGenOptionType.QUARKUS_REFLECTION,
            "RegisterForReflection".toClassName("io.quarkus.runtime.annotations"),
        )

    private fun TypeSpec.Builder.addMicronautIntrospectedAnnotation(): TypeSpec.Builder =
        this.addOptionalAnnotation(
            ModelCodeGenOptionType.MICRONAUT_INTROSPECTION,
            "Introspected".toClassName("io.micronaut.core.annotation"),
        )

    private fun TypeSpec.Builder.addMicronautReflectionAnnotation(): TypeSpec.Builder =
        this.addOptionalAnnotation(
            ModelCodeGenOptionType.MICRONAUT_REFLECTION,
            "ReflectiveAccess".toClassName("io.micronaut.core.annotation"),
        )

    private fun TypeSpec.Builder.addCompanionObject(): TypeSpec.Builder {
        if (options.any { it == ModelCodeGenOptionType.INCLUDE_COMPANION_OBJECT }) {
            this.addType(TypeSpec.companionObjectBuilder().build())
        }
        return this
    }

    private fun TypeSpec.Builder.addAdditionalPropertiesSerializer(
        modelName: String,
        properties: Collection<PropertyInfo>,
        discriminator: String?,
    ) {
        if (MutableSettings.serializationLibrary != SerializationLibrary.KOTLINX_SERIALIZATION) return
        val openMap = properties.filterIsInstance<PropertyInfo.AdditionalProperties>().firstOrNull { !it.closed } ?: return
        KotlinxAdditionalProperties.addSerializer(
            this,
            generatedType(packages.base, modelName),
            modelsUtilsPackage(packages.base),
            openMap.name,
            discriminator,
        )
    }

    private fun TypeSpec.Builder.addOptionalAnnotation(
        optionType: ModelCodeGenOptionType,
        type: ClassName,
    ): TypeSpec.Builder {
        if (options.any { it == optionType }) {
            this.addAnnotation(
                AnnotationSpec.builder(type).build(),
            )
        }
        return this
    }

    private fun List<SchemaInfo>.filterByExternalRefResolutionMode(externalReferences: Map.Entry<String, MutableSet<String>>) =
        when (externalRefResolutionMode) {
            ExternalReferencesResolutionMode.TARGETED ->
                this.filter { apiSchema ->
                    externalReferences.value.contains(
                        apiSchema.name,
                    )
                }

            else -> this
        }
}
