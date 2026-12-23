package com.cjbooms.fabrikt.util

import com.cjbooms.fabrikt.cli.AdditionalPropertiesMode
import com.cjbooms.fabrikt.cli.ModelCodeGenOptionType
import com.cjbooms.fabrikt.generators.MutableSettings
import com.cjbooms.fabrikt.model.OasType
import com.cjbooms.fabrikt.model.PropertyInfo
import com.cjbooms.fabrikt.util.NormalisedString.toEnumName
import com.cjbooms.fabrikt.util.NormalisedString.toModelClassName
import java.net.URI
import com.cjbooms.fabrikt.model.OpenApi3Document as OpenApi3
import com.cjbooms.fabrikt.model.OpenApiDiscriminator as Discriminator
import com.cjbooms.fabrikt.model.OpenApiPath as Path
import com.cjbooms.fabrikt.model.OpenApiSchema as Schema

enum class GroupingStrategy {
    BY_FIRST_TAG,
    BY_FIRST_PATH_SEGMENT,
}

object SchemaParserExtensions {
    private val componentSchemaPath = Regex("/components/schemas/[^/]+")
    private val invalidNames =
        listOf(
            "anyOf",
            "oneOf",
            "allOf",
            "items",
            "schema",
            "application~1json",
            "content",
            "additionalProperties",
            "properties",
        )
    private val simpleTypes =
        listOf(
            OasType.Text.type,
            OasType.Number.type,
            OasType.Integer.type,
            OasType.Boolean.type,
        )

    private const val EXTENSIBLE_ENUM_KEY = "x-extensible-enum"

    fun Schema.isPolymorphicSuperType(): Boolean =
        !isSchemaLess() &&
            (
                discriminator.propertyName != null ||
                    getDiscriminatorForInlinedObjectUnderAllOf()?.propertyName != null
            )

    fun Schema.schemaLocation(): String = jsonPathFromRoot

    private fun Schema.sourceDocumentUrl(): String? = documentUrl

    fun Schema.isSourceDocumentRoot(): Boolean = jsonPathFromRoot.isEmpty()

    fun Schema.isNamedComponent(): Boolean = componentSchemaPath.matches(jsonReference.substringAfter('#', ""))

    private fun Schema.sourceDocumentName(): String? =
        sourceDocumentUrl()
            ?.substringAfterLast('/')
            ?.substringBeforeLast('.')
            ?.toModelClassName()

    fun Schema.isUnsupportedComplexInlinedDefinition() =
        jsonPathFromRoot.contains("paths") &&
            name == null &&
            (isObjectType() || isAggregatedObject())

    fun Schema.isInlinedObjectDefinition() = (isObjectType() || isAggregatedObject()) && !isSchemaLess() && isInlinedPropertySchema()

    private fun Schema.isAggregatedObject(): Boolean = combinedAnyOfAndAllOfSchemas().size > 1

    fun Schema.isInlinedTypedAdditionalProperties() = isObjectType() && !isSchemaLess() && jsonPathFromRoot.contains("additionalProperties")

    fun Schema.isInlinedEnumDefinition() =
        isEnumDefinition() &&
            !isSchemaLess() &&
            (
                jsonPathFromRoot.contains("properties") ||
                    jsonPathFromRoot.contains("items")
            )

    fun Schema.isInlinedArrayDefinition() = isArrayType() && !isSchemaLess() && this.itemsSchema.isInlinedObjectDefinition()

    /** All schemas reached by following `itemsSchema` through nested `array` items, outermost
     *  first, excluding the array schema itself. Stops when an item repeats a schema already seen,
     *  so a list whose items lead back to itself terminates. */
    fun Schema.nestedArrayItems(): List<Schema> {
        val items = mutableListOf<Schema>()
        val seen = mutableSetOf<String>()
        var current = this
        while (current.type == OasType.Array.type) {
            val next = current.itemsSchema
            if (next.isSchemaAbsent()) break
            if (!seen.add(next.name ?: next.jsonPathFromRoot)) break
            items.add(next)
            current = next
        }
        return items
    }

    fun Schema.isSchemaLess() =
        isObjectType() &&
            properties.isEmpty() &&
            (
                oneOfSchemas.isEmpty() &&
                    allOfSchemas.isEmpty() &&
                    anyOfSchemas.isEmpty()
            )

    fun Schema.isSet(): Boolean = isArrayType() && this.isUniqueItems

    fun Schema.isSimpleMapDefinition() =
        hasAdditionalProperties() && properties.isEmpty() && allOfAncestors().none { it.properties.isNotEmpty() }

    fun Schema.isSimpleOneOfAnyDefinition() =
        oneOfSchemas.isNotEmpty() &&
            !isOneOfWhereAllTypesInheritFromACommonAllOfSuperType() &&
            anyOfSchemas.isEmpty() &&
            allOfSchemas.isEmpty() &&
            properties.isEmpty()

    fun Schema.isNamedEnumUnion(): Boolean {
        if (!isNamedComponent() || oneOfSchemas.isEmpty()) return false
        if (!oneOfSchemas.all { it.isEnumDefinition() }) return false
        val values = oneOfSchemas.flatMap { it.getEnumValues() }
        return values.map { it.toEnumName() }.distinct().size == values.size
    }

    fun Schema.isExtensibleEnumDefinition(): Boolean =
        this.type == OasType.Text.type &&
            !this.hasEnums() &&
            MutableSettings.modelOptions.contains(ModelCodeGenOptionType.X_EXTENSIBLE_ENUMS) &&
            extensions.containsKey(EXTENSIBLE_ENUM_KEY)

    fun Schema.isEnumDefinition(): Boolean =
        this.type == OasType.Text.type &&
            (
                this.hasEnums() ||
                    (
                        MutableSettings.modelOptions.contains(ModelCodeGenOptionType.X_EXTENSIBLE_ENUMS) &&
                            extensions.containsKey(EXTENSIBLE_ENUM_KEY)
                    )
            )

    fun Schema.isStringDefinitionWithFormat(format: String): Boolean =
        this.type == OasType.Text.type && (this.format?.equals(format, ignoreCase = true) == true)

    @Suppress("UNCHECKED_CAST")
    fun Schema.getEnumValues(): List<String> =
        when {
            this.hasEnums() ->
                this.enums
                    .filterNotNull()
                    .map { it.toString() }
                    .filterNot { it.isBlank() }
            this.isOpenEnumDefinition() -> this.getOpenEnumValues()
            !MutableSettings.modelOptions.contains(ModelCodeGenOptionType.X_EXTENSIBLE_ENUMS) -> emptyList()
            else ->
                extensions[EXTENSIBLE_ENUM_KEY]
                    ?.let { it as List<String?> }
                    ?.filterNotNull()
                    ?.filterNot { it.isBlank() } ?: emptyList()
        }

    /**
     * Detects the "open enum" pattern: an `anyOf` combining a string enum with an open `type: string`, e.g.
     * ```yaml
     * anyOf:
     *   - type: string
     *     enum: [foo, bar, baz]
     *   - type: string
     * ```
     * Only recognised when the [ModelCodeGenOptionType.FAULT_TOLERANT_OPEN_ENUMS] option is enabled.
     */
    fun Schema.isOpenEnumDefinition(): Boolean {
        if (!MutableSettings.modelOptions.contains(ModelCodeGenOptionType.FAULT_TOLERANT_OPEN_ENUMS)) return false
        val branches = anyOfSchemas
        if (oneOfSchemas.isNotEmpty() || allOfSchemas.isNotEmpty()) return false
        if (properties.isNotEmpty()) return false
        if (!branches.all { it.type == OasType.Text.type }) return false
        return branches.any { it.hasEnums() } && branches.any { !it.hasEnums() }
    }

    private fun Schema.getOpenEnumValues(): List<String> = anyOfSchemas.filter { it.hasEnums() }.flatMap { it.getEnumValues() }.distinct()

    fun Schema.isAdditionalPropertiesBooleanFlagEnabled(): Boolean =
        when {
            additionalProperties == true -> true
            additionalProperties == false -> false
            else -> isObjectType() && MutableSettings.additionalProperties == AdditionalPropertiesMode.UNLESS_EXPLICITLY_DISABLED
        }

    fun Schema.hasAdditionalProperties(): Boolean =
        (additionalPropertiesSchema.isPresent && additionalProperties != false) ||
            isAdditionalPropertiesBooleanFlagEnabled()

    fun Schema.isUnknownAdditionalProperties(oasKey: String) =
        type == null &&
            (getSchemaNameInParent() ?: oasKey) == "additionalProperties" &&
            properties.isEmpty()

    fun Schema.isUntypedAdditionalProperties(oasKey: String) =
        type == OasType.Object.type &&
            (getSchemaNameInParent() ?: oasKey) == "additionalProperties" &&
            properties.isEmpty()

    fun Schema.isTypedAdditionalProperties(oasKey: String) =
        type == OasType.Object.type &&
            (getSchemaNameInParent() == "additionalProperties" || oasKey == "additionalProperties") &&
            properties.isNotEmpty()

    fun Schema.isSimpleTypedAdditionalProperties(oasKey: String) =
        isSimpleType() &&
            (getSchemaNameInParent() == "additionalProperties" || oasKey == "additionalProperties") &&
            properties.isEmpty()

    fun Schema.isMapTypeAdditionalProperties(oasKey: String) =
        type == OasType.Object.type &&
            (oasKey == "additionalProperties") &&
            properties.isEmpty() &&
            hasAdditionalProperties()

    fun Schema.isComplexTypedAdditionalProperties(oasKey: String) =
        (getSchemaNameInParent() ?: oasKey) ==
            "additionalProperties" &&
            properties.isNotEmpty() &&
            !isSimpleType()

    fun Schema.isSimpleType(): Boolean =
        !isOneOfSuperInterface() &&
            ((simpleTypes.contains(type) && !isEnumDefinition()) || isSimpleMapDefinition() || isSimpleOneOfAnyDefinition())

    private fun Schema.isObjectType() = OasType.Object.type == type || properties.isNotEmpty()

    private fun Schema.isArrayType() = OasType.Array.type == type

    fun Schema.isSchemaAbsent() =
        !isPresent &&
            type == null &&
            !(hasAllOfSchemas() || hasOneOfSchemas() || hasAnyOfSchemas())

    private fun Schema.getSchemaNameInParent(): String? = jsonPathInParent

    fun Schema.isPolymorphicSubType(api: OpenApi3): Boolean = getSuperType(api) != null

    fun Schema.getSuperType(api: OpenApi3): Schema? =
        getEnclosingSchema(api)?.let { schema ->
            schema.allOfAncestors().firstOrNull { it.isPolymorphicSuperType() }
        }

    internal fun Schema.discriminatedRoot(): Schema? = allOfAncestors().firstOrNull { it.isPolymorphicSuperType() }

    internal fun Schema.isHierarchyIntermediate(): Boolean =
        isNamedComponent() &&
            !isPolymorphicSuperType() &&
            !forbidsAdditionalProperties &&
            discriminatedRoot() != null &&
            hasAllOfDescendants()

    internal fun Schema.allOfAncestors(): List<Schema> = compositionAncestors { it.allOfSchemas }

    internal fun Schema.allOfOrAnyOfAncestors(): List<Schema> = compositionAncestors { it.allOfSchemas + it.anyOfSchemas }

    private inline fun Schema.compositionAncestors(members: (Schema) -> List<Schema>): List<Schema> {
        val ancestors = mutableListOf<Schema>()
        val visited = mutableSetOf(jsonReference)
        val pending = ArrayDeque(members(this))
        while (pending.isNotEmpty()) {
            val ancestor = pending.removeFirst()
            if (!visited.add(ancestor.jsonReference)) continue
            ancestors.add(ancestor)
            pending.addAll(members(ancestor))
        }
        return ancestors
    }

    fun Schema.getDiscriminatorForInlinedObjectUnderAllOf(): Discriminator? =
        this.allOfSchemas.firstOrNull { it.isInlinedObjectUnderAllOf() }?.discriminator

    private fun Schema.getEnclosingSchema(api: OpenApi3): Schema? =
        api.schemas.values.firstOrNull {
            it.name ==
                safeName()
        }

    fun Schema.isRequired(
        api: OpenApi3,
        prop: Map.Entry<String, Schema>,
        markReadWriteOnlyOptional: Boolean,
        markAllOptional: Boolean,
        additionalRequiredFields: Collection<String> = emptySet(),
    ): Boolean =
        if (markAllOptional ||
            (prop.value.isReadOnly && markReadWriteOnlyOptional) ||
            (prop.value.isWriteOnly && markReadWriteOnlyOptional)
        ) {
            false
        } else {
            requiredFields.contains(prop.key) ||
                additionalRequiredFields.contains(prop.key) ||
                isDiscriminatorProperty(api, prop) // A discriminator property should be required
        }

    fun Schema.componentKey() =
        jsonReference
            .split("/")
            .last()

    fun Schema.isDiscriminatorProperty(
        api: OpenApi3,
        prop: Map.Entry<String, Schema>,
    ): Boolean =
        discriminator.propertyName == prop.key ||
            findOneOfSuperInterface(api).any { oneOf ->
                oneOf.discriminator.propertyName == prop.key &&
                    oneOf.discriminator
                        .mappings
                        .values
                        .any { it.endsWith("/$name") }
            }

    fun Schema.findOneOfSuperInterface(api: OpenApi3): List<Schema> = api.oneOfSuperInterfaces(this)

    fun Schema.findOneOfSuperInterface(allSchemas: List<Schema>): List<Schema> =
        findOneOfSuperInterface(allSchemas, ModelNameRegistry::preRegisterInlineSchema)

    internal fun Schema.findOneOfSuperInterface(
        allSchemas: List<Schema>,
        registerInline: (Schema, Schema) -> Unit,
    ): List<Schema> {
        // Check top-level oneOf schemas
        val topLevelInterfaces =
            allSchemas
                .filter { it.oneOfSchemas.isNotEmpty() && it.isOneOfSuperInterface() }
                .mapNotNull { schema ->
                    if (schema.oneOfSchemas.toList().contains(this) &&
                        schema.oneOfSchemas.map { it.safeName() }.contains(this.safeName()) // Guard against identical inlined schemas
                    ) {
                        schema
                    } else {
                        null
                    }
                }

        // Check inline oneOf within properties of all schemas
        val inlineInterfaces =
            allSchemas.flatMap { enclosingSchema ->
                enclosingSchema.propertiesInInlineObjects().flatMap { property ->
                    val interfaces = mutableListOf<Schema>()

                    // Check oneOf at any array-item depth
                    property.nestedArrayItems().forEach { items ->
                        if (items.isInlinedOneOfSuperInterface() &&
                            items.oneOfSchemas.map { it.safeName() }.contains(this.safeName())
                        ) {
                            registerInline(items, enclosingSchema)
                            interfaces.add(items)
                        }
                    }

                    // Check oneOf directly on property
                    if (property.isInlinedOneOfSuperInterface() &&
                        property.oneOfSchemas.map { it.safeName() }.contains(this.safeName())
                    ) {
                        registerInline(property, enclosingSchema)
                        interfaces.add(property)
                    }

                    interfaces
                }
            }

        // Check top-level named array schemas whose items form a oneOf super interface.
        // The array schema's own name becomes the synthetic sealed interface name.
        val topLevelArrayInterfaces =
            allSchemas
                .mapNotNull { arraySchema ->
                    val items = arraySchema.itemsSchema
                    if (items.isInlinedOneOfUnderTopLevelArrayDefinition() &&
                        items.oneOfSchemas.map { it.safeName() }.contains(this.safeName())
                    ) {
                        arraySchema
                    } else {
                        null
                    }
                }

        return (topLevelInterfaces + inlineInterfaces + topLevelArrayInterfaces).distinctBy { it.jsonReference }
    }

    internal fun Schema.propertiesInInlineObjects(visited: MutableSet<String> = mutableSetOf()): List<Schema> =
        buildList {
            if (!visited.add(jsonReference)) return@buildList
            properties.values.forEach { property ->
                add(property)
                listOf(property, property.itemsSchema)
                    .filter { it.isInlinedObjectDefinition() && !it.isOneOfSuperInterface() }
                    .forEach { addAll(it.propertiesInInlineObjects(visited)) }
            }
        }

    fun Schema.oneOfDiscriminatorValues(
        api: OpenApi3,
        prop: Map.Entry<String, Schema>,
    ): Set<String> =
        findOneOfSuperInterface(api)
            .filter { it.discriminator.propertyName == prop.key }
            .flatMap { union ->
                val mappings = union.discriminator.mappings
                if (mappings.isEmpty()) {
                    listOfNotNull(name)
                } else {
                    mappings.filterValues { it.endsWith("/$name") }.keys
                }
            }.toSet()

    fun Schema.getKeyIfSingleDiscriminatorValue(
        api: OpenApi3,
        prop: Map.Entry<String, Schema>,
        enclosingSchema: Schema,
    ): Map<String, PropertyInfo.DiscriminatorKey>? =
        if (isDiscriminatorProperty(api, prop)) {
            val discriminator = findDiscriminator(api)
            discriminator!!
                .mappingKeys(enclosingSchema)
                .map {
                    if ((prop.value.singleAggregatedEnumAliasSchema() ?: prop.value).isEnumDefinition()) {
                        it.key to PropertyInfo.DiscriminatorKey.EnumKey(it.key, it.value)
                    } else {
                        it.key to PropertyInfo.DiscriminatorKey.StringKey(it.key, it.value)
                    }
                }.toMap()
        } else {
            null
        }

    private fun Schema.findDiscriminator(api: OpenApi3): Discriminator? {
        val bestDiscriminator =
            if (this.hasDiscriminator()) {
                this.discriminator
            } else {
                val oneOfDiscriminator =
                    findOneOfSuperInterface(api)
                        .firstOrNull { oneOfInterface ->
                            oneOfInterface.hasDiscriminator()
                        }?.discriminator
                oneOfDiscriminator ?: this.discriminator
            }
        return bestDiscriminator
    }

    fun Discriminator.mappingKeys(enclosingSchema: Schema): Map<String, String> {
        val discriminatorMappings = mappings.map { it.key to it.value.split("/").last() }.toMap()
        return if (discriminatorMappings.isEmpty()) {
            mapOf(enclosingSchema.name!! to enclosingSchema.safeName().toModelClassName())
        } else {
            discriminatorMappings
        }
    }

    fun Discriminator.mappingKeyForSchemaName(schemaName: String): String? =
        mappings.filter { it.value.split("/").last() == schemaName }.keys.firstOrNull()

    fun Schema.isInlinedObjectUnderAllOf(): Boolean =
        jsonPathFromRoot
            .splitToSequence("/")
            .toList()
            .let { path ->
                path[path.lastIndex].toIntOrNull() != null && (path[path.lastIndex - 1] == "allOf")
            }

    fun Schema.hasNoDiscriminator(): Boolean = this.discriminator.propertyName == null

    fun Schema.hasDiscriminator(): Boolean = !hasNoDiscriminator()

    fun Schema.safeName(): String {
        singleHierarchyAliasSchema()?.let { return it.safeName() }
        return when {
            isOneOfWhereAllTypesInheritFromACommonAllOfSuperType() && !(isOneOfSuperInterfaceWithDiscriminator()) ->
                checkNotNull(commonAllOfSuperType()).safeName()
            isInlinedAggregationOfExactlyOne() -> combinedAnyOfAndAllOfSchemas().first().safeName()
            name != null -> name!!
            else -> {
                if (isSourceDocumentRoot()) {
                    sourceDocumentName()?.let { return it }
                }
                jsonPathFromRoot
                    .splitToSequence("/")
                    .filterNot { invalidNames.contains(it) }
                    .filter { it.toIntOrNull() == null } // Ignore numeric-identifiers path-parts in: allOf / oneOf / anyOf
                    .last()
                    .replace("~1", "-") // so application~1octet-stream becomes application-octet-stream
            }
        }
    }

    fun Schema.safeType(): String? {
        if (hasMultipleNonNullTypes) return null
        // 1. Direct type is always authoritative
        if (type != null) return type

        // 2. Clear object-like cues
        if (properties.isNotEmpty()) return "object"
        if (allOfSchemas.hasAnyDefinedProperties()) return "object"
        if (oneOfSchemas.hasAnyDefinedProperties()) return "object"
        if (anyOfSchemas.hasAnyDefinedProperties()) return "object"
        if (isOneOfWhereAllTypesInheritFromACommonAllOfSuperType()) return "object"
        if (isUnknownAdditionalProperties("")) return "object"
        if (additionalPropertiesSchema.isPresent) return "object"

        // 3. All types in anyOf/oneOf are the same? Use that
        val consistentOneOfType = oneOfSchemas.consistentSchemaType()
        if (consistentOneOfType != null) return consistentOneOfType

        val consistentAnyOfType = anyOfSchemas.consistentSchemaType()
        if (consistentAnyOfType != null) return consistentAnyOfType

        val consistentAllOfType = allOfSchemas.consistentSchemaType()
        if (consistentAllOfType != null) return consistentAllOfType

        // 4. Default fallback
        return null
    }

    private fun List<Schema>?.consistentSchemaType(): String? {
        if (this.isNullOrEmpty()) return null

        val nonNullTypes = this.mapNotNull { it.type }.toSet()
        return if (nonNullTypes.size == 1) nonNullTypes.first() else null
    }

    private fun List<Schema>?.hasAnyDefinedProperties(): Boolean = this?.any { it.properties.isNotEmpty() } == true

    fun Schema.isOneOfWhereAllTypesInheritFromACommonAllOfSuperType(): Boolean = commonAllOfSuperType() != null

    private fun Schema.commonAllOfSuperType(): Schema? =
        oneOfSchemas.firstOrNull()?.let { first ->
            (listOf(first) + first.allOfAncestors()).firstOrNull { candidate ->
                candidate.hasDiscriminator() &&
                    oneOfSchemas.all { member ->
                        member.jsonReference == candidate.jsonReference ||
                            member.allOfAncestors().any { it.jsonReference == candidate.jsonReference }
                    }
            }
        }

    internal fun Schema.singleHierarchyAliasSchema(): Schema? {
        val member = oneOfSchemas.singleOrNull()?.takeIf { it.name != null } ?: return null
        if (hasDiscriminator() || allOfSchemas.isNotEmpty() || anyOfSchemas.isNotEmpty() || properties.isNotEmpty()) return null
        val ancestor = commonAllOfSuperType() ?: return null
        return member.takeIf { it.jsonReference == ancestor.jsonReference || !it.hasAllOfDescendants() }
    }

    fun Schema.isInlinedOneOfSuperInterface() = isOneOfSuperInterface() && isInlinedPropertySchema()

    fun Schema.isInlinedDiscriminatedOneOfSuperInterface() = isOneOfSuperInterfaceWithDiscriminator() && isInlinedPropertySchema()

    fun Schema.isOneOfSuperInterface(): Boolean =
        oneOfSchemas.isNotEmpty() &&
            allOfSchemas.isEmpty() &&
            anyOfSchemas.isEmpty() &&
            properties.isEmpty() &&
            oneOfSchemas.all { it.isObjectType() || it.isAggregatedObject() || it.isOneOfSuperInterface() } &&
            !usesExistingDiscriminatedHierarchy()

    private fun Schema.usesExistingDiscriminatedHierarchy(): Boolean =
        isOneOfWhereAllTypesInheritFromACommonAllOfSuperType() && hasNoDiscriminator()

    fun Schema.isOneOfSuperInterfaceWithDiscriminator() = discriminator.propertyName != null && isOneOfSuperInterface()

    /** Per-schema opt-in for Jackson DEDUCTION-style polymorphism. Subtypes must have
     *  distinguishing required fields or deserialization fails at runtime. */
    fun Schema.isSubTypeDeductionEnabled(): Boolean = extensions[X_JACKSON_SUBTYPE_DEDUCTION] as? Boolean == true

    private const val X_JACKSON_SUBTYPE_DEDUCTION = "x-jackson-subtype-deduction"

    private fun Schema.isInlinedAggregationOfExactlyOne() = combinedAnyOfAndAllOfSchemas().size == 1 && isInlinedPropertySchema()

    private fun Schema.combinedAnyOfAndAllOfSchemas(): List<Schema> = (allOfSchemas ?: emptyList()) + (anyOfSchemas ?: emptyList())

    /**
     * Returns the single named component schema this wrapper aliases, or null if it is not a
     * pure single-element `allOf`/`anyOf` alias (e.g. it owns its own object definition). OAS 3.0
     * ignores keywords beside a bare `$ref`, so `allOf: [$ref: X]` plus siblings like `nullable`
     * is idiomatic for annotating a reference; [safeName] already resolves through it for naming.
     */
    fun Schema.singleAggregatedAliasSchema(): Schema? =
        if (!isInlinedAggregationOfExactlyOne() || isInlinedObjectDefinition()) {
            null
        } else {
            combinedAnyOfAndAllOfSchemas().first().takeIf { it.name != null }
        }

    fun Schema.isSingleAggregatedInlinedObject(): Boolean =
        isInlinedAggregationOfExactlyOne() &&
            combinedAnyOfAndAllOfSchemas().first().let { it.name == null && it.isObjectType() }

    fun Schema.singleAggregatedEnumAliasSchema(): Schema? =
        singleAggregatedAliasSchema()?.takeIf {
            !hasEnums() &&
                !isEnumDefinition() &&
                oneOfSchemas.isEmpty() &&
                it.isEnumDefinition() &&
                (type == null || type == it.type)
        }

    /**
     * Recognises two inlining patterns:
     * - A direct property schema:              /properties/<name>
     * - An array item schema under a property: /properties/<name>/items
     */
    private fun Schema.isInlinedPropertySchema(): Boolean {
        val path = jsonPathFromRoot

        val isDirectProperty = Regex(".*/properties/[^/]+$").matches(path)
        val isArrayItem = Regex(".*/properties/[^/]+(/items)+$").matches(path)

        return isDirectProperty || isArrayItem
    }

    fun Schema.isInlinedItemsSchemaUnderTopLevelArrayDefinition(): Boolean =
        Regex(".*/schemas/[^/]+/items$").matches(jsonPathFromRoot) ||
            (jsonPathFromRoot.contains("/paths/") && jsonPathFromRoot.endsWith("/schema/items"))

    fun Schema.isInlinedOneOfUnderTopLevelArrayDefinition(): Boolean =
        isOneOfSuperInterface() && isInlinedItemsSchemaUnderTopLevelArrayDefinition()

    fun Schema.hasInlinedItemsSchemaWithOneOf(): Boolean = itemsSchema.isInlinedOneOfUnderTopLevelArrayDefinition()

    fun Schema.isInlinedObjectDefinitionUnderTopLevelArrayDefinition(): Boolean =
        (isObjectType() || isAggregatedObject()) && !isSchemaLess() && isInlinedItemsSchemaUnderTopLevelArrayDefinition()

    fun Schema.hasInlinedItemsSchemaOfTypeObject(): Boolean = itemsSchema.isInlinedObjectDefinitionUnderTopLevelArrayDefinition()

    fun OpenApi3.basePath(): String =
        servers
            .firstOrNull()
            ?.url
            ?.let { url -> runCatching { URI.create(url).path }.getOrNull() }
            .orEmpty()
            .removeSuffix("/")

    fun OpenApi3.groupedPaths(groupingStrategy: GroupingStrategy): Map<String, Map<String, Path>> =
        when (groupingStrategy) {
            GroupingStrategy.BY_FIRST_PATH_SEGMENT -> groupByPathSegment()
            GroupingStrategy.BY_FIRST_TAG -> routeToPathsByFirstTag()
        }

    /**
     * Returns a Map of String to list of openapi Path objects,
     * where the String is the uri, but in pascal case suitable
     * for naming classes for controllers and services.
     */
    fun OpenApi3.groupByPathSegment(): Map<String, Map<String, Path>> =
        paths
            .map { (name, path) -> name to path }
            .groupBy { it.first.uriToClassName() }
            .mapValues { it.value.toMap() }

    /**
     * Falls back to path-segment grouping for paths with no tags.
     * When operations on a path have different primary tags, the alphabetically-first verb's tag wins.
     */
    fun OpenApi3.routeToPathsByFirstTag(): Map<String, Map<String, Path>> =
        paths
            .map { (route, path) -> route to path }
            .groupBy { (route, path) ->
                path.firstOperationTagOrNull()?.toModelClassName() ?: route.uriToClassName()
            }.mapValues { (_, entries) -> entries.toMap() }

    // Alphabetical sort by verb makes grouping deterministic; Kaizen's PropertiesOverlay uses HashMap internally.
    private fun Path.firstOperationTagOrNull(): String? =
        operations.entries
            .sortedBy { (verb, _) -> verb }
            .asSequence()
            .mapNotNull { (_, op) -> op.tags?.firstOrNull() }
            .firstOrNull()

    private fun String.uriToClassName(): String = toResourceNames().joinToString("-").toModelClassName()

    private fun String.toResourceNames(): Collection<String> =
        split("/")
            .filterNot { it.isBlank() || it.matches("\\{.*}".toRegex()) }

    fun String.isSingleResource(): Boolean = count { it == '/' } % 2 == 0 && endsWith("}")
}
