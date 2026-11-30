package com.cjbooms.fabrikt.generators

import com.beust.jcommander.ParameterException
import com.cjbooms.fabrikt.cli.AdditionalPropertiesMode
import com.cjbooms.fabrikt.cli.ClientCodeGenTargetType
import com.cjbooms.fabrikt.cli.CodeGenTypeOverride
import com.cjbooms.fabrikt.cli.CodeGenerationType
import com.cjbooms.fabrikt.cli.CodeGenerator
import com.cjbooms.fabrikt.cli.ControllerCodeGenTargetType
import com.cjbooms.fabrikt.cli.CustomTypeMapping
import com.cjbooms.fabrikt.cli.JacksonNullabilityMode
import com.cjbooms.fabrikt.cli.ModelCodeGenOptionType
import com.cjbooms.fabrikt.cli.OutputOptionType
import com.cjbooms.fabrikt.cli.SerializationLibrary
import com.cjbooms.fabrikt.cli.ValidationLibrary
import com.cjbooms.fabrikt.configurations.Packages
import com.cjbooms.fabrikt.generators.model.ModelGenerator
import com.cjbooms.fabrikt.model.KotlinSourceSet
import com.cjbooms.fabrikt.model.Models
import com.cjbooms.fabrikt.model.SchemaConversionOptions
import com.cjbooms.fabrikt.model.SourceApi
import com.cjbooms.fabrikt.util.GeneratedCodeAsserter.Companion.assertThatExpectedFiles
import com.cjbooms.fabrikt.util.GeneratedCodeAsserter.Companion.assertThatGenerated
import com.cjbooms.fabrikt.util.GeneratedCodeAsserter.Companion.failGenerated
import com.cjbooms.fabrikt.util.Linter
import com.cjbooms.fabrikt.util.ModelNameRegistry
import com.cjbooms.fabrikt.util.ResourceHelper.getFileNamesInFolder
import com.cjbooms.fabrikt.util.ResourceHelper.readFolder
import com.cjbooms.fabrikt.util.ResourceHelper.readTextResource
import com.cjbooms.fabrikt.util.YamlObjectMapper
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ObjectNode
import com.squareup.kotlinpoet.FileSpec
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.ValueSource
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ModelGeneratorTest {
    @Suppress("unused")
    private fun testCases(): Stream<String> =
        Stream.of(
            "allOfParentOrder",
            "singletonHierarchyUnion",
            "redundantHierarchyUnion",
            "sharedCompositionContracts",
            "sharedCompositionUnions",
            "sharedCompositionExternal",
            "sharedCompositionRefinements",
            "sharedCompositionRequestProjection",
            "sharedCompositionResponseProjection",
            "sharedCompositionMappedContracts",
            "namedOneOfDeduction",
            "composedOneOf",
            "additionalModelAnnotations",
            "additionalProperties",
            "arrays",
            "anyOfOneOfAllOf",
            "deepNestedSharingReferences",
            "boundedModelNameCollisions",
            "defaultValues",
            "deprecatedModels",
            "duplicatePropertyHandling",
            "enumExamples",
            "enumPolymorphicDiscriminator",
            "externalReferences/targeted",
            "externalReferences/relativeSchemaDocument",
            "externalPolymorphicDiscriminator",
            "faultTolerantEnums",
            "githubApi",
            "inLinedObject",
            "customExtensions",
            "mapExamples",
            "mapExamplesNonNullValues",
            "mixingCamelSnakeLispCase",
            "mixedTypeUnion",
            "oneOfPolymorphicModels",
            "optionalVsRequired",
            "polymorphicModels",
            "nestedPolymorphicModels",
            "requiredReadOnly",
            "validationAnnotations",
            "stringConstraints",
            "customObjectMapping",
            "wildCardTypes",
            "singleAllOf",
            "inlinedAggregatedObjects",
            "responsesSchema",
            "webhook",
            "instantDateTime",
            "discriminatedOneOf",
            "openapi310",
            "binary",
            "oneOfMarkerInterface",
            "untypedObject",
            "primitiveTypes",
            "leadingUnderscoreProperty",
            "inlinedEnumParameter",
            "inlineResponseObject",
            "inlineErrorResponses",
            "unsupportedInlinedDefinitions",
            "requestBodiesSchema",
            "normalizedNameConflation",
            "openEnum",
        )

    @BeforeEach
    fun init() {
        MutableSettings.updateSettings(
            genTypes = setOf(CodeGenerationType.HTTP_MODELS),
        )
        ModelNameRegistry.clear()
    }

    @Test
    fun `debug single test`() = `correct models are generated for different OpenApi Specifications`("discriminatedOneOf")

    @Test
    fun `undeclared additional properties open in UNLESS_EXPLICITLY_DISABLED mode`() {
        MutableSettings.updateSettings(additionalProperties = AdditionalPropertiesMode.UNLESS_EXPLICITLY_DISABLED)
        val models =
            ModelGenerator(
                Packages("examples.additionalProperties"),
                SourceApi(readTextResource("/examples/additionalProperties/api.yaml")),
            ).generate()
        val files = models.files.associate { it.name to it.toString() }

        assertThatGenerated(files.getValue("Result"))
            .isEqualTo("/examples/additionalProperties/models/unless_explicitly_disabled/Result.kt")
        assertThatGenerated(files.getValue("ResultWithoutAdditionalProperties"))
            .isEqualTo("/examples/additionalProperties/models/unless_explicitly_disabled/ResultWithoutAdditionalProperties.kt")
        assertThatGenerated(files.getValue("ResultWithImplicitAdditionalProperties"))
            .isEqualTo("/examples/additionalProperties/models/unless_explicitly_disabled/ResultWithImplicitAdditionalProperties.kt")
    }

    @ParameterizedTest
    @EnumSource(value = SerializationLibrary::class, names = ["JACKSON_2", "JACKSON_3", "KOTLINX_SERIALIZATION"])
    fun `preserves distinct top level schemas whose names normalize to the same Kotlin name`(library: SerializationLibrary) {
        MutableSettings.updateSettings(serializationLibrary = library)
        val files =
            ModelGenerator(Packages("example"), SourceApi(readTextResource("/examples/boundedModelNameCollisions/api.yaml")))
                .generate()
                .files
                .associate { it.name to it.toString() }

        assertThat(files.keys).contains("FooBar", "FooBarExtra", "NameCollisionHolder")
        assertThat(files.getValue("FooBar")).contains("val size: Int")
        assertThat(files.getValue("FooBarExtra")).contains("val name: String")
        assertThat(files.getValue("NameCollisionHolder")).contains("val first: FooBar", "val second: FooBarExtra")
    }

    @ParameterizedTest
    @EnumSource(SerializationLibrary::class)
    fun `intermediate transport contracts are restricted to Jackson`(library: SerializationLibrary) {
        MutableSettings.updateSettings(serializationLibrary = library)
        val tree = YamlObjectMapper.instance.readTree(readTextResource("/examples/singletonHierarchyUnion/api.yaml"))
        (tree.at("/components/schemas/Holder/properties") as ObjectNode).remove("bag")
        (tree.at("/components/schemas") as ObjectNode).remove("MiddleBag")
        val spec = YamlObjectMapper.instance.writeValueAsString(tree)
        val files = ModelGenerator(Packages("example"), SourceApi(spec)).generate().files.associate { it.name to it.toString() }
        if (library.isJackson) {
            assertThat(files).containsKey("MiddleContract")
            assertThat(files.getValue("Holder")).contains("val direct: MiddleContract?")
        } else {
            assertThat(files).doesNotContainKey("MiddleContract")
            assertThat(files.getValue("Holder")).contains("val direct: Middle?")
        }
    }

    @ParameterizedTest
    @EnumSource(ClientCodeGenTargetType::class)
    fun `body response and parameter references use the same contracts`(target: ClientCodeGenTargetType) {
        MutableSettings.updateSettings(genTypes = setOf(CodeGenerationType.CLIENT), clientTarget = target)
        val mapper = YamlObjectMapper.instance
        val tree = mapper.readTree(readTextResource("/examples/singletonHierarchyUnion/api.yaml"))
        (tree.at("/components/schemas/Holder/properties") as ObjectNode).remove(listOf("direct", "directValues", "directMap", "bag"))
        (tree.at("/components/schemas") as ObjectNode).remove("MiddleBag")
        val files =
            CodeGenerator(Packages("example"), SourceApi(mapper.writeValueAsString(tree)), Paths.get(""), Paths.get(""))
                .generate()
                .filterIsInstance<KotlinSourceSet>()
                .flatMap { it.files }
        val client = files.filter { it.packageName == "example.client" }.joinToString("\n")
        assertThat(client).contains("filter: MiddleContract?")
        assertThat(client).containsPattern("\\w+: MiddleContract[\\s,)]")
        assertThat(client).doesNotContain("import example.models.Middle\n")
        assertThat(files.map { it.name }).contains("MiddleContract")
    }

    @ParameterizedTest
    @EnumSource(ControllerCodeGenTargetType::class)
    fun `controller bodies and parameters share contract resolution`(target: ControllerCodeGenTargetType) {
        MutableSettings.updateSettings(genTypes = setOf(CodeGenerationType.CONTROLLERS), controllerTarget = target)
        val source = SourceApi(readTextResource("/examples/singletonHierarchyUnion/api.yaml"))
        val files =
            CodeGenerator(Packages("example"), source, Paths.get(""), Paths.get(""))
                .generate()
                .filterIsInstance<KotlinSourceSet>()
                .flatMap { it.files }
        val controllers = files.filter { it.packageName == "example.controllers" }.joinToString("\n")
        assertThat(controllers).contains("filter: MiddleContract?")
        assertThat(controllers).containsPattern("\\w+: MiddleContract[\\s,)]")
        assertThat(controllers).doesNotContain("import example.models.Middle\n")
    }

    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `only the named schema can close an intermediate`(inline: Boolean) {
        val mapper = YamlObjectMapper.instance
        val tree = mapper.readTree(readTextResource("/examples/singletonHierarchyUnion/api.yaml"))
        val location = if (inline) "/components/schemas/Middle/allOf/1" else "/components/schemas/Middle"
        (tree.at(location) as ObjectNode).put("additionalProperties", false)
        val files =
            ModelGenerator(Packages("example"), SourceApi(mapper.writeValueAsString(tree))).generate().files.associate {
                it.name to
                    it.toString()
            }
        if (inline) {
            assertThat(files).containsKey("MiddleContract")
            assertThat(files.getValue("Holder")).contains("val direct: MiddleContract?")
        } else {
            assertThat(files).doesNotContainKey("MiddleContract")
            assertThat(files.getValue("Holder")).contains("val direct: Middle?")
            assertThat(files.getValue("MiddleBag")).contains("MutableMap<String, Middle?>", "Map<String, Middle?>")
        }
    }

    @Test
    fun `oneOf and inheritance alone do not emit intermediate contracts`() {
        val mapper = YamlObjectMapper.instance
        val tree = mapper.readTree(readTextResource("/examples/singletonHierarchyUnion/api.yaml"))
        (tree.at("/components/schemas/Holder/properties") as ObjectNode).remove(listOf("direct", "directValues", "directMap", "bag"))
        (tree.at("/components/schemas") as ObjectNode).remove("MiddleBag")
        (tree as ObjectNode).set<JsonNode>("paths", mapper.createObjectNode())
        val files =
            ModelGenerator(Packages("example"), SourceApi(mapper.writeValueAsString(tree))).generate().files.associate {
                it.name to
                    it.toString()
            }
        assertThat(files).doesNotContainKey("MiddleContract")
        assertThat(files.getValue("Holder")).contains("val middle: Base?")
    }

    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `intermediate contract naming reserves real models before contracts`(reverse: Boolean) {
        val spec =
            readTextResource("/examples/singletonHierarchyUnion/api.yaml") +
                "    MiddleContract:\n      type: object\n      properties:\n        marker:\n          type: string\n"
        val mapper = YamlObjectMapper.instance
        val tree = mapper.readTree(spec)
        if (reverse) {
            val schemas = tree.at("/components/schemas") as ObjectNode
            val entries =
                schemas
                    .fields()
                    .asSequence()
                    .toList()
                    .reversed()
            schemas.removeAll()
            entries.forEach { schemas.set<JsonNode>(it.key, it.value) }
        }
        val files =
            ModelGenerator(Packages("example"), SourceApi(mapper.writeValueAsString(tree))).generate().files.associate {
                it.name to
                    it.toString()
            }
        assertThat(files.getValue("MiddleContract")).contains("val marker: String?")
        assertThat(files.getValue("MiddleContractExtra")).contains("sealed interface MiddleContractExtra")
        assertThat(files.getValue("Holder")).contains("val direct: MiddleContractExtra?")
    }

    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `intermediate contracts do not rename existing inline models`(inherited: Boolean) {
        val mapper = YamlObjectMapper.instance
        val tree = mapper.readTree(readTextResource("/examples/singletonHierarchyUnion/api.yaml"))
        (tree.at("/components/schemas/Middle/allOf/1/properties") as ObjectNode).set<JsonNode>(
            "contract",
            mapper.readTree("""{"type":"object","properties":{"value":{"type":"string"}}}"""),
        )
        if (inherited) {
            val contract = (tree.at("/components/schemas/Middle/allOf/1/properties") as ObjectNode).remove("contract")
            val ancestor = mapper.createObjectNode()
            val composition = ancestor.putArray("allOf")
            composition.addObject().put("\$ref", "#/components/schemas/Base")
            composition
                .addObject()
                .put("type", "object")
                .putObject("properties")
                .set<JsonNode>("contract", contract)
            (tree.at("/components/schemas") as ObjectNode).set<JsonNode>("MidAncestor", ancestor)
            (tree.at("/components/schemas/Middle/allOf/0") as ObjectNode).put("\$ref", "#/components/schemas/MidAncestor")
        }
        val files =
            ModelGenerator(Packages("example"), SourceApi(mapper.writeValueAsString(tree))).generate().files.associate {
                it.name to
                    it.toString()
            }
        assertThat(files.getValue("MiddleContract")).contains("data class MiddleContract")
        assertThat(files.getValue("MiddleContractExtra")).contains("sealed interface MiddleContractExtra")
        assertThat(files.getValue("Holder")).contains("val direct: MiddleContractExtra?")
    }

    @Test
    fun `existing discriminator parents keep their concrete reference type`() {
        val mapper = YamlObjectMapper.instance
        val tree = mapper.readTree(readTextResource("/examples/singletonHierarchyUnion/api.yaml"))
        (tree.at("/components/schemas/Middle/allOf/1") as ObjectNode)
            .set<JsonNode>("discriminator", tree.at("/components/schemas/Base/discriminator"))
        val files =
            ModelGenerator(Packages("example"), SourceApi(mapper.writeValueAsString(tree))).generate().files.associate {
                it.name to
                    it.toString()
            }
        assertThat(files).doesNotContainKey("MiddleContract")
        assertThat(files.getValue("Holder")).contains("val direct: Middle?")
    }

    @Test
    fun `intermediate contracts retain implicit names alongside explicit mappings`() {
        val mapper = YamlObjectMapper.instance
        val tree = mapper.readTree(readTextResource("/examples/singletonHierarchyUnion/api.yaml"))
        (tree.at("/components/schemas/Base/discriminator/mapping") as ObjectNode).remove("middle")
        val files =
            ModelGenerator(Packages("example"), SourceApi(mapper.writeValueAsString(tree))).generate().files.associate {
                it.name to it.toString()
            }
        assertThat(files.getValue("MiddleContract")).contains("Middle::class", "name = \"Middle\"", "Child::class", "name = \"child\"")
        assertThat(files.getValue("Base")).doesNotContain("Middle::class")
    }

    @Test
    fun `incompatible descendants are omitted from intermediate contracts`() {
        val mapper = YamlObjectMapper.instance
        val tree = mapper.readTree(readTextResource("/examples/singletonHierarchyUnion/api.yaml"))
        (tree.at("/components/schemas/Child/allOf/1/properties") as ObjectNode)
            .set<JsonNode>("middle", mapper.createObjectNode().put("type", "integer"))
        val composition = tree.at("/components/schemas/Child/allOf") as com.fasterxml.jackson.databind.node.ArrayNode
        val declarations = composition.toList().reversed()
        composition.removeAll()
        declarations.forEach { composition.add(it) }
        val files =
            ModelGenerator(Packages("example"), SourceApi(mapper.writeValueAsString(tree))).generate().files.associate {
                it.name to
                    it.toString()
            }
        assertThat(files.getValue("MiddleContract")).contains("Middle::class").doesNotContain("Child::class")
        assertThat(files.getValue("Child")).contains("val middle: Int?").doesNotContain("MiddleContract")
    }

    @ParameterizedTest
    @MethodSource("testCases")
    fun `correct models are generated for different OpenApi Specifications`(testCaseName: String) {
        print("Testcase: $testCaseName")
        if (testCaseName == "polymorphicModels") {
            MutableSettings.addOption(ModelCodeGenOptionType.OPEN_CLASSES_FOR_ALL_OF)
        }
        if (testCaseName.startsWith("sharedComposition")) {
            MutableSettings.addOption(ModelCodeGenOptionType.SHARED_COMPOSITION_CONTRACTS)
        }
        if (testCaseName == "sharedCompositionRequestProjection") {
            MutableSettings.addOption(ModelCodeGenOptionType.EXCLUDE_READ_ONLY)
        }
        if (testCaseName == "sharedCompositionResponseProjection") {
            MutableSettings.addOption(ModelCodeGenOptionType.EXCLUDE_WRITE_ONLY)
        }
        MutableSettings.addOption(ModelCodeGenOptionType.X_EXTENSIBLE_ENUMS)
        if (testCaseName == "instantDateTime") {
            MutableSettings.addOption(CodeGenTypeOverride.DATETIME_AS_INSTANT)
        }
        if (testCaseName == "primitiveTypes") {
            // Explicitly select the default types; the goldens must remain unchanged.
            MutableSettings.addOption(CodeGenTypeOverride.BYTE_AS_BYTEARRAY)
            MutableSettings.addOption(CodeGenTypeOverride.BINARY_AS_BYTEARRAY)
            MutableSettings.addOption(CodeGenTypeOverride.UUID_AS_UUID)
            MutableSettings.addOption(CodeGenTypeOverride.URI_AS_URI)
            MutableSettings.addOption(CodeGenTypeOverride.DATE_AS_LOCALDATE)
            MutableSettings.addOption(CodeGenTypeOverride.ANY_AS_ANY)
        }
        if (testCaseName == "mapExamplesNonNullValues") {
            MutableSettings.addOption(ModelCodeGenOptionType.NON_NULL_MAP_VALUES)
        }
        if (testCaseName == "byteArrayStream") {
            MutableSettings.addOption(CodeGenTypeOverride.BYTEARRAY_AS_INPUTSTREAM)
        }
        if (testCaseName == "faultTolerantEnums") {
            MutableSettings.addOption(ModelCodeGenOptionType.FAULT_TOLERANT_ENUMS)
        }
        if (testCaseName == "openEnum") {
            MutableSettings.addOption(ModelCodeGenOptionType.FAULT_TOLERANT_OPEN_ENUMS)
        }
        if (testCaseName == "additionalModelAnnotations") {
            MutableSettings.updateSettings(
                modelAdditionalAnnotations = listOf("example.annotations.First", "example.annotations.Second"),
            )
        }
        if (testCaseName == "defaultValues") {
            MutableSettings.addOption(JacksonNullabilityMode.ENFORCE_OPTIONAL_NON_NULL)
        }
        if (testCaseName == "arrays") {
            MutableSettings.addOption(JacksonNullabilityMode.ENFORCE_REQUIRED_NULLABLE)
        }
        if (testCaseName == "customExtensions") {
            MutableSettings.updateSettings(
                genTypes = setOf(CodeGenerationType.HTTP_MODELS),
                validationLibrary = ValidationLibrary.JAVAX_VALIDATION,
            )
            MutableSettings.addOption(JacksonNullabilityMode.ENFORCE_REQUIRED_NULLABLE)
        }
        if (testCaseName == "optionalVsRequired" || testCaseName == "openapi310") {
            MutableSettings.addOption(JacksonNullabilityMode.STRICT)
        }
        if (testCaseName == "stringConstraints") {
            MutableSettings.updateSettings(
                genTypes = setOf(CodeGenerationType.HTTP_MODELS),
                customTypeMappings = listOf(CustomTypeMapping.parse("string:foo-id=examples.stringConstraints.FooId")),
            )
        }
        if (testCaseName == "customObjectMapping") {
            MutableSettings.updateSettings(
                genTypes = setOf(CodeGenerationType.HTTP_MODELS),
                customTypeMappings = listOf(CustomTypeMapping.parse("object:money=examples.customObjectMapping.Money")),
            )
        }
        if (testCaseName == "sharedCompositionMappedContracts") {
            MutableSettings.updateSettings(
                genTypes = setOf(CodeGenerationType.HTTP_MODELS),
                modelOptions = setOf(ModelCodeGenOptionType.SHARED_COMPOSITION_CONTRACTS),
                customTypeMappings = listOf(CustomTypeMapping.parse("object:custom-record=external.CustomRecord")),
            )
        }
        val basePackage = "examples.${testCaseName.replace("/", ".")}"
        val apiLocation = javaClass.getResource("/examples/$testCaseName/api.yaml")!!
        val sourceApi = SourceApi(apiLocation.readText(), baseUri = apiLocation.toURI())
        val expectedModelsPath = "/examples/$testCaseName/models/"
        val expectedModels = getFileNamesInFolder(Path.of("src/test/resources$expectedModelsPath"))

        val models =
            ModelGenerator(
                Packages(basePackage),
                sourceApi,
            ).generate()

        val sourceSet = setOf(KotlinSourceSet(models.files, Paths.get("")))
        val tempDirectory = Files.createTempDirectory("model_generator_test_${testCaseName.replace("/", ".")}")
        sourceSet.forEach {
            it.writeFileTo(tempDirectory.toFile())
        }
        val tempFolderContents =
            tempDirectory
                .resolve(basePackage.replace(".", File.separator))
                .resolve("models")
                .takeIf { Files.exists(it) && Files.isDirectory(it) }
                ?.let(::readFolder)
                ?: emptyMap()
        tempFolderContents.forEach {
            if (expectedModels.contains(it.key)) {
                assertThatGenerated(it.value)
                    .isEqualTo("$expectedModelsPath${it.key}")
            } else {
                failGenerated(it.value).asFileNotFound(
                    "$expectedModelsPath${it.key}",
                    "File not found in expected models",
                )
            }
        }
        assertThatExpectedFiles(Path.of("src/test/resources$expectedModelsPath"))
            .areContainedInGenerated(tempFolderContents)

        tempDirectory.toFile().deleteRecursively()
    }

    @ParameterizedTest
    @ValueSource(strings = ["3.0.3", "3.1.2", "3.2.0"])
    fun `generates a named model for an inline operation response object`(openApiVersion: String) {
        val sourceApi =
            SourceApi(
                """
                openapi: $openApiVersion
                info:
                  title: Inline response object
                  version: 1.0.0
                paths:
                  /widgets:
                    get:
                      operationId: getWidget
                      responses:
                        '200':
                          description: A widget
                          content:
                            application/json:
                              schema:
                                type: object
                                required: [id]
                                properties:
                                  id:
                                    type: string
                """.trimIndent(),
            )

        val models = ModelGenerator(Packages("examples.inlineResponseObject"), sourceApi).generate()

        assertThat(models.files.map { it.name }).containsExactly("GetWidgetResponse")
        assertThat(models.files.single().toString()).contains("public val id: String")
    }

    @ParameterizedTest
    @ValueSource(strings = ["3.0.3", "3.1.2", "3.2.0"])
    fun `generates models for inline error responses`(openApiVersion: String) {
        val spec = readTextResource("/examples/inlineErrorResponses/api.yaml").replace("3.0.3", openApiVersion)
        val models = ModelGenerator(Packages("examples.inlineErrorResponses"), SourceApi(spec)).generate()

        assertThat(models.files.map { it.name })
            .containsExactlyInAnyOrder(
                "GetWidgetResponse",
                "GetWidgetResponse404",
                "GetWidgetResponse422Item",
                "FallbackProblem",
            )
        assertThat(models.files.single { it.name == "GetWidgetResponse404" }.toString())
            .contains("public val code: String")
        assertThat(models.files.single { it.name == "GetWidgetResponse422Item" }.toString())
            .contains("public val reason: String")
    }

    @ParameterizedTest
    @ValueSource(strings = ["3.0.3", "3.1.2", "3.2.0"])
    fun `generates models for inline operation parameters request bodies and response items`(openApiVersion: String) {
        val sourceApi =
            SourceApi(
                """
                openapi: $openApiVersion
                info:
                  title: Inline operation models
                  version: 1.0.0
                paths:
                  /widgets:
                    get:
                      operationId: getWidgets
                      parameters:
                        - name: filter
                          in: query
                          schema:
                            type: object
                            properties:
                              term:
                                type: string
                      responses:
                        '200':
                          description: Widgets
                          content:
                            application/json:
                              schema:
                                type: array
                                items:
                                  type: object
                                  properties:
                                    id:
                                      type: string
                    post:
                      operationId: createWidget
                      requestBody:
                        required: true
                        content:
                          application/json:
                            schema:
                              allOf:
                                - type: object
                                  required: [name]
                                  properties:
                                    name:
                                      type: string
                                - type: object
                                  properties:
                                    priority:
                                      type: integer
                      responses:
                        '204':
                          description: Created
                """.trimIndent(),
            )

        val models = ModelGenerator(Packages("examples.inlineOperationModels"), sourceApi).generate()

        assertThat(models.files.map { it.name })
            .containsExactlyInAnyOrder("GetWidgetsResponseItem", "CreateWidgetRequest", "Filter")
        assertThat(models.files.single { it.name == "CreateWidgetRequest" }.toString())
            .contains("public val name: String", "public val priority: Int?")
    }

    @Test
    fun `open enum behaviour is unchanged when only FAULT_TOLERANT_ENUMS is enabled`() {
        // Without FAULT_TOLERANT_OPEN_ENUMS, the open enum anyOf pattern must keep its
        // current behaviour: it is not detected as an enum and collapses to a plain String.
        MutableSettings.addOption(ModelCodeGenOptionType.FAULT_TOLERANT_ENUMS)
        val basePackage = "examples.openEnum"
        val apiLocation = javaClass.getResource("/examples/openEnum/api.yaml")!!
        val sourceApi = SourceApi(apiLocation.readText(), baseUri = apiLocation.toURI())

        val models =
            ModelGenerator(
                Packages(basePackage),
                sourceApi,
            ).generate()

        val sourceSet = setOf(KotlinSourceSet(models.files, Paths.get("")))
        val tempDirectory = Files.createTempDirectory("model_generator_test_openEnum_fault_tolerant")
        sourceSet.forEach { it.writeFileTo(tempDirectory.toFile()) }
        val generated =
            readFolder(
                tempDirectory.resolve(basePackage.replace(".", File.separator)).resolve("models"),
            )

        // The open enum anyOf is NOT converted: no OpenEnum model is emitted ...
        assertThat(generated).doesNotContainKey("OpenEnum.kt")
        // ... and the property still collapses to a plain String
        assertThat(generated["SomeObj.kt"]).contains("public val openEnum: String? = null")
        // The regular (closed) enum is still generated, and gets the UNRECOGNIZED fault-tolerant fallback
        assertThat(generated["CloseEnum.kt"]).contains("UNRECOGNIZED")

        tempDirectory.toFile().deleteRecursively()
    }

    @Test
    fun `generates models from a JSON Schema fragment embedded in a Nakadi EventType manifest`() {
        MutableSettings.addOption(ModelCodeGenOptionType.X_EXTENSIBLE_ENUMS)
        val basePackage = "examples.jsonSchemaConversion.eventType"
        val apiLocation = javaClass.getResource("/examples/jsonSchemaConversion/eventType/event-type.yaml")!!
        val sourceApi =
            SourceApi(
                apiLocation.readText(),
                baseUri = apiLocation.toURI(),
                schemaConversion = SchemaConversionOptions("/spec/schemaObject", "OffersConfig"),
            )
        val expectedModelsPath = "/examples/jsonSchemaConversion/eventType/models/"
        val expectedModels = getFileNamesInFolder(Path.of("src/test/resources$expectedModelsPath"))

        val models =
            ModelGenerator(
                Packages(basePackage),
                sourceApi,
            ).generate()

        val sourceSet = setOf(KotlinSourceSet(models.files, Paths.get("")))
        val tempDirectory = Files.createTempDirectory("model_generator_test_jsonSchemaConversion")
        sourceSet.forEach {
            it.writeFileTo(tempDirectory.toFile())
        }
        val tempFolderContents =
            tempDirectory
                .resolve(basePackage.replace(".", File.separator))
                .resolve("models")
                .takeIf { Files.exists(it) && Files.isDirectory(it) }
                ?.let(::readFolder)
                ?: emptyMap()
        tempFolderContents.forEach {
            if (expectedModels.contains(it.key)) {
                assertThatGenerated(it.value)
                    .isEqualTo("$expectedModelsPath${it.key}")
            } else {
                failGenerated(it.value).asFileNotFound(
                    "$expectedModelsPath${it.key}",
                    "File not found in expected models",
                )
            }
        }
        assertThatExpectedFiles(Path.of("src/test/resources$expectedModelsPath"))
            .areContainedInGenerated(tempFolderContents)

        tempDirectory.toFile().deleteRecursively()
    }

    @Test
    fun `an api-fragment's components schemas are reachable from a converted JSON Schema document`() {
        val basePackage = "examples.jsonSchemaConversionWithFragment"
        val baseApi =
            """
            spec:
              schemaObject:
                properties:
                  total:
                    ${"\$"}ref: '#/components/schemas/Money'
                required: [total]
            """.trimIndent()
        val fragment =
            """
            components:
              schemas:
                Money:
                  type: object
                  properties:
                    amount:
                      type: number
                  required: [amount]
            """.trimIndent()
        val sourceApi =
            SourceApi.create(
                baseApi,
                listOf(fragment),
                schemaConversion = SchemaConversionOptions("/spec/schemaObject", "Root"),
            )

        val models = ModelGenerator(Packages(basePackage), sourceApi).generate()

        assertThat(models.files.map { it.name }).contains("Root", "Money")
        val money = models.files.first { it.name == "Money" }
        assertThat(money.toString()).contains("public val amount: BigDecimal")
    }

    @Test
    fun `generate models with suffix`() {
        MutableSettings.updateSettings(
            genTypes = setOf(CodeGenerationType.HTTP_MODELS),
            modelSuffix = "Dto",
        )
        val basePackage = "examples.modelSuffix"
        val apiLocation = javaClass.getResource("/examples/modelSuffix/api.yaml")!!
        val sourceApi = SourceApi(apiLocation.readText(), baseUri = apiLocation.toURI())
        val expectedModelsPath = "/examples/modelSuffix/models/"

        val models =
            ModelGenerator(
                Packages(basePackage),
                sourceApi,
            ).generate()

        models.files.forEach { file ->
            val key = "${file.name}.kt"
            val content = file.toString()
            assertThatGenerated(content).isEqualTo("$expectedModelsPath$key")
        }
    }

    @Test
    fun `generate models with file comment`() {
        MutableSettings.updateSettings(
            genTypes = setOf(CodeGenerationType.HTTP_MODELS),
            outputOptions = setOf(OutputOptionType.ADD_FILE_DISCLAIMER),
        )
        val basePackage = "examples.fileComment"
        val apiLocation = javaClass.getResource("/examples/fileComment/api.yaml")!!
        val sourceApi = SourceApi(apiLocation.readText(), baseUri = apiLocation.toURI())
        val expectedModelsPath = "/examples/fileComment/models/"

        val models =
            ModelGenerator(
                Packages(basePackage),
                sourceApi,
            ).generate()

        models.files.forEach { file ->
            val key = "${file.name}.kt"
            val content = file.toString()
            assertThatGenerated(content).isEqualTo("$expectedModelsPath$key")
        }
    }

    @Test
    fun `generate models using jakarta validation`() {
        val basePackage = "examples.jakartaValidationAnnotations"
        val spec = readTextResource("/examples/jakartaValidationAnnotations/api.yaml")
        val expectedJakartaModel = "/examples/jakartaValidationAnnotations/models/Models.kt"
        MutableSettings.updateSettings(
            genTypes = setOf(CodeGenerationType.HTTP_MODELS),
            validationLibrary = ValidationLibrary.JAKARTA_VALIDATION,
        )
        val models =
            ModelGenerator(
                Packages(basePackage),
                SourceApi(spec),
            ).generate()

        assertThat(models.files.size).isEqualTo(4)
        val validationAnnotationsModel = models.files.first { it.name == "ValidationAnnotations" }
        assertThat(validationAnnotationsModel).isNotNull
        assertThatGenerated(Linter.lintString(validationAnnotationsModel.toString())).isEqualTo(expectedJakartaModel)
    }

    @Test
    fun `generate models using no validation annotations`() {
        val basePackage = "examples.noValidationAnnotations"
        val spec = readTextResource("/examples/noValidationAnnotations/api.yaml")
        val expectedJakartaModel = "/examples/noValidationAnnotations/models/Models.kt"
        MutableSettings.updateSettings(
            genTypes = setOf(CodeGenerationType.HTTP_MODELS),
            validationLibrary = ValidationLibrary.NO_VALIDATION,
        )
        val models =
            ModelGenerator(
                Packages(basePackage),
                SourceApi(spec),
            ).generate()

        assertThat(models.files.size).isEqualTo(4)
        val validationAnnotationsModel = models.files.first { it.name == "ValidationAnnotations" }
        assertThat(validationAnnotationsModel).isNotNull
        assertThatGenerated(Linter.lintString(validationAnnotationsModel.toString())).isEqualTo(expectedJakartaModel)
    }

    @Test
    fun `serializable models are generated from a full API definition when the java-serialized option is set`() {
        val basePackage = "examples.javaSerializableModels"
        val spec = readTextResource("/examples/javaSerializableModels/api.yaml")
        val expectedModels = "/examples/javaSerializableModels/models/Models.kt"
        MutableSettings.updateSettings(
            modelOptions =
                setOf(
                    ModelCodeGenOptionType.JAVA_SERIALIZATION,
                ),
        )
        val models =
            ModelGenerator(
                Packages(basePackage),
                SourceApi(spec),
            ).generate()
                .toSingleFile()

        assertThatGenerated(models).isEqualTo(expectedModels)
    }

    @Test
    fun `missing object reference throws constructive message`() =
        assertExceptionWithMessage(
            "/badInput/ErrorMissingRefObject.yaml",
            "Property 'propB' cannot be parsed to a Schema. Check your input",
        )

    @Test
    fun `sibling properties beside allOf generate the same models as an explicit allOf member`() {
        assertSiblingMatchesExplicit(
            sibling =
                """
                allOf: [{${'$'}ref: '#/components/schemas/Parent'}]
                required: [mode]
                properties: {mode: {type: string}}
                """,
            explicit =
                """
                allOf:
                  - ${'$'}ref: '#/components/schemas/Parent'
                  - {type: object, required: [mode], properties: {mode: {type: string}}}
                """,
        )
    }

    @Test
    fun `sibling property redefining an allOf member property generates the same models as the explicit form`() {
        assertSiblingMatchesExplicit(
            sibling =
                """
                allOf: [{${'$'}ref: '#/components/schemas/Parent'}]
                required: [name]
                properties: {name: {type: integer}}
                """,
            explicit =
                """
                allOf:
                  - ${'$'}ref: '#/components/schemas/Parent'
                  - {type: object, required: [name], properties: {name: {type: integer}}}
                """,
        )
    }

    @ParameterizedTest
    @ValueSource(strings = ["oneOf", "anyOf"])
    fun `sibling properties beside a union generate the same models as an outer allOf`(union: String) {
        assertSiblingMatchesExplicit(
            sibling =
                """
                required: [id]
                properties: {id: {type: string}}
                $union: [{${'$'}ref: '#/components/schemas/A'}, {${'$'}ref: '#/components/schemas/B'}]
                """,
            explicit =
                """
                allOf:
                  - {type: object, required: [id], properties: {id: {type: string}}}
                  - $union: [{${'$'}ref: '#/components/schemas/A'}, {${'$'}ref: '#/components/schemas/B'}]
                """,
        )
    }

    private fun assertSiblingMatchesExplicit(
        sibling: String,
        explicit: String,
    ) {
        fun generate(child: String): Map<String, String> =
            ModelGenerator(
                Packages("blah"),
                SourceApi(
                    """
                    openapi: 3.0.3
                    info: {title: t, version: '1'}
                    paths: {}
                    components:
                      schemas:
                        Parent: {type: object, required: [name], properties: {name: {type: string}}}
                        A: {type: object, required: [a], properties: {a: {type: string}}}
                        B: {type: object, required: [b], properties: {b: {type: integer}}}
                        Child:
                          type: object
                    """.trimIndent() + "\n" + child.trimIndent().prependIndent("      "),
                ),
            ).generate().files.associate { it.name to it.toString() }

        val siblingModels = generate(sibling)

        assertThat(siblingModels).containsKey("Child").isEqualTo(generate(explicit))
    }

    @Test
    fun `sibling properties beside a union of primitive variants are rejected`() {
        val spec =
            """
            openapi: 3.0.3
            info: {title: t, version: '1'}
            paths: {}
            components:
              schemas:
                Mixed:
                  type: object
                  properties: {id: {type: string}}
                  oneOf: [{type: string}, {type: integer}]
            """.trimIndent()

        val exception = assertThrows<ParameterException> { SourceApi(spec) }

        assertThat(exception.message).contains("'Mixed' schema contains an invalid combination of properties")
    }

    @Test
    fun `sibling properties are rejected when another schema references a path inside the schema`() {
        val spec =
            """
            openapi: 3.0.3
            info: {title: t, version: '1'}
            paths: {}
            components:
              schemas:
                Parent: {type: object, properties: {name: {type: string}}}
                Child:
                  type: object
                  allOf: [{${'$'}ref: '#/components/schemas/Parent'}]
                  properties: {mode: {type: string}}
                Holder:
                  type: object
                  properties:
                    mode: {${'$'}ref: '#/components/schemas/Child/properties/mode'}
            """.trimIndent()

        val exception = assertThrows<ParameterException> { SourceApi(spec) }

        assertThat(exception.message).contains("'Child' schema contains an invalid combination of properties")
    }

    private fun assertExceptionWithMessage(
        path: String,
        expectedMessage: String,
    ) {
        val spec = readTextResource(path)
        val exception =
            assertThrows<ParameterException> {
                ModelGenerator(Packages("blah"), SourceApi(spec))
                    .generate()
                    .toSingleFile()
            }
        assertThat(exception.message).contains(expectedMessage)
    }

    @Test
    fun `quarkus reflection models are generated from a full API definition when the quarkus-reflection option is set`() {
        val basePackage = "examples.quarkusReflectionModels"
        val spec = readTextResource("/examples/quarkusReflectionModels/api.yaml")
        val expectedModels = "/examples/quarkusReflectionModels/models/Models.kt"
        MutableSettings.updateSettings(
            modelOptions =
                setOf(
                    ModelCodeGenOptionType.QUARKUS_REFLECTION,
                ),
        )

        val models =
            ModelGenerator(
                Packages(basePackage),
                SourceApi(spec),
            ).generate()
                .toSingleFile()

        assertThatGenerated(models).isEqualTo(expectedModels)
    }

    @Test
    fun `micronaut introspected models are generated from a full API definition when the micronaut-introspection option is set`() {
        val basePackage = "examples.micronautIntrospectedModels"
        val spec = readTextResource("/examples/micronautIntrospectedModels/api.yaml")
        val expectedModels = "/examples/micronautIntrospectedModels/models/Models.kt"
        MutableSettings.updateSettings(
            modelOptions =
                setOf(
                    ModelCodeGenOptionType.MICRONAUT_INTROSPECTION,
                ),
        )

        val models =
            ModelGenerator(
                Packages(basePackage),
                SourceApi(spec),
            ).generate()
                .toSingleFile()

        assertThatGenerated(models).isEqualTo(expectedModels)
    }

    @Test
    fun `micronaut serde models are generated from a full API definition when the micronaut-serde option is set`() {
        val basePackage = "examples.micronautSerdeModels"
        val spec = readTextResource("/examples/micronautSerdeModels/api.yaml")
        val expectedModels = "/examples/micronautSerdeModels/models/Models.kt"
        MutableSettings.updateSettings(
            modelOptions =
                setOf(
                    ModelCodeGenOptionType.MICRONAUT_SERDEABLE,
                ),
        )

        val models =
            ModelGenerator(
                Packages(basePackage),
                SourceApi(spec),
            ).generate()
                .toSingleFile()

        assertThatGenerated(models).isEqualTo(expectedModels)
    }

    @Test
    fun `micronaut reflection models are generated from a full API definition when the micronaut-reflection option is set`() {
        val basePackage = "examples.micronautReflectionModels"
        val spec = readTextResource("/examples/micronautReflectionModels/api.yaml")
        val expectedModels = "/examples/micronautReflectionModels/models/Models.kt"
        MutableSettings.updateSettings(
            modelOptions =
                setOf(
                    ModelCodeGenOptionType.MICRONAUT_REFLECTION,
                ),
        )

        val models =
            ModelGenerator(
                Packages(basePackage),
                SourceApi(spec),
            ).generate()
                .toSingleFile()

        assertThatGenerated(models).isEqualTo(expectedModels)
    }

    @Test
    fun `companion object is added to models when generated from a full API definition when the companion object option is set`() {
        val basePackage = "examples.companionObject"
        val spec = readTextResource("/examples/companionObject/api.yaml")
        val expectedModels = "/examples/companionObject/models/Models.kt"
        MutableSettings.updateSettings(
            modelOptions = setOf(ModelCodeGenOptionType.INCLUDE_COMPANION_OBJECT),
        )

        val models =
            ModelGenerator(
                Packages(basePackage),
                SourceApi(spec),
            ).generate()
                .toSingleFile()

        assertThatGenerated(models).isEqualTo(expectedModels)
    }

    @Test
    fun `kdoc is added to models correctly when the description contains percentage sign`() {
        val basePackage = "examples.kdoc"
        val spec = readTextResource("/examples/kdoc/api.yaml")
        val expectedModels = "/examples/kdoc/models/Models.kt"
        MutableSettings.updateSettings(
            genTypes = setOf(CodeGenerationType.HTTP_MODELS),
            validationLibrary = ValidationLibrary.NO_VALIDATION,
        )

        val models =
            ModelGenerator(
                Packages(basePackage),
                SourceApi(spec),
            ).generate()
                .toSingleFile()

        assertThatGenerated(models).isEqualTo(expectedModels)
    }

    @Test
    fun `relative schema document does not crash with empty path from root`() {
        val basePackage = "examples.externalReferences.relativeSchemaDocument"
        val apiLocation = javaClass.getResource("/examples/externalReferences/relativeSchemaDocument/api.yaml")!!
        val sourceApi = SourceApi(apiLocation.readText(), baseUri = apiLocation.toURI())

        val models =
            assertDoesNotThrow {
                ModelGenerator(
                    Packages(basePackage),
                    sourceApi,
                ).generate()
            }

        assertThat(models.models.map { it.spec.name }).contains("RelativeSchema")
    }

    @Test
    fun `false schema properties use best effort generation`() {
        val spec =
            """
            openapi: 3.1.0
            info:
              title: False schema properties
              version: "1.0"
            paths: {}
            components:
              schemas:
                Subject:
                  type: object
                  required: [requiredImpossible, requiredReference]
                  properties:
                    optionalImpossible: false
                    requiredImpossible: false
                    requiredReference:
                      ${'$'}ref: '#/components/schemas/Never'
                Never: false
            """.trimIndent()

        val generated = ModelGenerator(Packages("examples.falseSchemas"), SourceApi(spec)).generate().toSingleFile()

        assertThat(generated)
            .contains("public val requiredImpossible: Any?")
            .contains("public val requiredReference: Any?")
            .contains("The OpenAPI schema for this required property cannot accept any value")
            .doesNotContain("class Never")
            .doesNotContain("optionalImpossible")
    }

    @Test
    fun `false schema properties in an externally referenced document use best effort generation`() {
        val basePackage = "examples.externalReferences.uninhabitableSchema"
        val apiLocation = javaClass.getResource("/examples/externalReferences/uninhabitableSchema/api.yaml")!!
        val sourceApi = SourceApi(apiLocation.readText(), baseUri = apiLocation.toURI())

        val generated = ModelGenerator(Packages(basePackage), sourceApi).generate().toSingleFile()

        assertThat(generated)
            .contains("public val requiredImpossible: Any?")
            .contains("public val requiredReference: Any?")
            .contains("The OpenAPI schema for this required property cannot accept any value")
            .doesNotContain("class Never")
            .doesNotContain("optionalImpossible")
    }

    @Test
    fun `a list whose items lead back to itself degrades to Any instead of overflowing the stack`() {
        val spec =
            """
            openapi: 3.0.0
            info:
              title: Recursive list
              version: "1.0"
            paths: {}
            components:
              schemas:
                Tree:
                  type: object
                  required: [children]
                  properties:
                    children:
                      ${'$'}ref: '#/components/schemas/TreeList'
                TreeList:
                  type: array
                  items:
                    ${'$'}ref: '#/components/schemas/TreeList'
            """.trimIndent()

        val generated = ModelGenerator(Packages("examples.recursiveList"), SourceApi(spec)).generate().toSingleFile()

        assertThat(generated)
            .contains("public val children: List<Any>")
            .doesNotContain("class TreeList")
    }

    @Test
    fun `mutually recursive lists terminate`() {
        val spec =
            """
            openapi: 3.0.0
            info:
              title: Mutually recursive lists
              version: "1.0"
            paths: {}
            components:
              schemas:
                Alpha:
                  type: object
                  required: [betas]
                  properties:
                    betas:
                      ${'$'}ref: '#/components/schemas/BetaList'
                BetaList:
                  type: array
                  items:
                    ${'$'}ref: '#/components/schemas/AlphaList'
                AlphaList:
                  type: array
                  items:
                    ${'$'}ref: '#/components/schemas/BetaList'
            """.trimIndent()

        val generated =
            ModelGenerator(Packages("examples.mutuallyRecursiveLists"), SourceApi(spec)).generate().toSingleFile()

        assertThat(generated)
            .contains("public data class Alpha(")
            .contains("List<Any>")
            .doesNotContain("class BetaList")
            .doesNotContain("class AlphaList")
    }

    @Test
    fun `inline list items nested deeper than ten levels keep the same type name`() {
        val spec =
            """
            openapi: 3.0.0
            info:
              title: Deeply nested inline list
              version: "1.0"
            paths: {}
            components:
              schemas:
                Deep:
                  type: object
                  required: [value]
                  properties:
                    value:
                      type: array
                      items:
                        type: array
                        items:
                          type: array
                          items:
                            type: array
                            items:
                              type: array
                              items:
                                type: array
                                items:
                                  type: array
                                  items:
                                    type: array
                                    items:
                                      type: array
                                      items:
                                        type: array
                                        items:
                                          type: array
                                          items:
                                            type: object
                                            required: [name]
                                            properties:
                                              name:
                                                type: string
            """.trimIndent()

        val generated =
            ModelGenerator(Packages("examples.deeplyNestedInlineList"), SourceApi(spec)).generate().toSingleFile()

        assertThat(generated)
            .contains("public data class DeepValue(")
            .contains("@Valid DeepValue>")
    }

    private fun Models.toSingleFile(): String {
        val destPackage = if (models.isNotEmpty()) models.first().destinationPackage else ""
        val singleFileBuilder = FileSpec.builder(destPackage, "dummyFilename")
        models
            .sortedBy { it.spec.name }
            .forEach {
                val builder =
                    singleFileBuilder
                        .addType(it.spec)
                builder.build()
            }
        return Linter.lintString(singleFileBuilder.build().toString())
    }
}
