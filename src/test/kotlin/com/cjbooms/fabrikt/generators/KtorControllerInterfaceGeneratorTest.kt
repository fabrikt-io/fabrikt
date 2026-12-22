package com.cjbooms.fabrikt.generators

import com.cjbooms.fabrikt.cli.CodeGenTypeOverride
import com.cjbooms.fabrikt.cli.CodeGenerationType
import com.cjbooms.fabrikt.cli.ControllerCodeGenOptionType
import com.cjbooms.fabrikt.cli.ControllerCodeGenTargetType
import com.cjbooms.fabrikt.cli.OutputOptionType
import com.cjbooms.fabrikt.configurations.Packages
import com.cjbooms.fabrikt.generators.controller.KtorControllerInterfaceGenerator
import com.cjbooms.fabrikt.model.ControllerLibraryType
import com.cjbooms.fabrikt.model.Destinations.controllersPackage
import com.cjbooms.fabrikt.model.SourceApi
import com.cjbooms.fabrikt.model.toFileSpec
import com.cjbooms.fabrikt.util.GeneratedCodeAsserter.Companion.assertThatGenerated
import com.cjbooms.fabrikt.util.Linter
import com.cjbooms.fabrikt.util.ModelNameRegistry
import com.cjbooms.fabrikt.util.ResourceHelper.readTextResource
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.TypeSpec
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class KtorControllerInterfaceGeneratorTest {
    private val basePackage = "ie.zalando"
    private lateinit var generated: Collection<FileSpec>

    @Suppress("unused")
    private fun testCases(): Stream<String> =
        Stream.of(
            "queryOperation",
            "multipleRequestMediaTypes",
            "githubApi",
            "singleAllOf",
            "pathLevelParameters",
            "parameterNameClash",
            "requestBodyAsArray",
            "jakartaValidationAnnotations",
            "modelSuffix",
            "queryParameters",
            "pathParameters",
            "tagGrouping",
            "cookieParameters",
        )

    private fun setupGithubApiTestEnv() {
        val api = SourceApi(readTextResource("/examples/githubApi/api.yaml"))
        generated =
            KtorControllerInterfaceGenerator(
                Packages(basePackage),
                api,
            ).generate().files
    }

    @BeforeEach
    fun init() {
        MutableSettings.updateSettings(
            genTypes = setOf(CodeGenerationType.CONTROLLERS),
            controllerTarget = ControllerCodeGenTargetType.KTOR,
        )
        ModelNameRegistry.clear()
    }

    // @Test
    // fun `debug single test`() = `correct controllers are generated for different OpenApi Specifications`("insert testcase here")

    @ParameterizedTest
    @MethodSource("testCases")
    fun `correct controllers are generated for different OpenApi Specifications`(testCaseName: String) {
        val basePackage = "examples.$testCaseName"
        val api = SourceApi(readTextResource("/examples/$testCaseName/api.yaml"))
        val expectedPath = "/examples/$testCaseName/controllers/ktor/Controllers.kt"

        if (testCaseName == "modelSuffix") {
            MutableSettings.updateSettings(modelSuffix = "Dto")
        }

        val options = if (testCaseName == "tagGrouping") setOf(ControllerCodeGenOptionType.GROUP_BY_TAG) else emptySet()

        val ktorControllers =
            KtorControllerInterfaceGenerator(
                Packages(basePackage),
                api,
                options,
            )

        val library = ktorControllers.generateLibrary()
        val controllers = ktorControllers.generate().toSingleFile(library)

        assertThatGenerated(controllers).isEqualTo(expectedPath)
    }

    @Test
    fun `correct controllers are generated for ControllerCodeGenOptionType_AUTHENTICATION`() {
        val basePackage = "examples.authentication"
        val api = SourceApi(readTextResource("/examples/authentication/api.yaml"))
        val expectedPath = "/examples/authentication/controllers/ktor/Controllers.kt"

        val generator =
            KtorControllerInterfaceGenerator(
                Packages(basePackage),
                api,
                setOf(ControllerCodeGenOptionType.AUTHENTICATION),
            )
        val library = generator.generateLibrary()
        val controllers = generator.generate().toSingleFile(library)

        assertThatGenerated(controllers).isEqualTo(expectedPath)
    }

    @Test
    fun `should contain correct number of controller classes`() {
        setupGithubApiTestEnv()
        assertThat(generated.size).isEqualTo(6)
    }

    @Test
    fun `the correct controllers are generated`() {
        setupGithubApiTestEnv()
        assertThat(generated.map { it.name })
            .containsOnly(
                "InternalEventsController",
                "ContributorsController",
                "OrganisationsController",
                "OrganisationsContributorsController",
                "RepositoriesController",
                "RepositoriesPullRequestsController",
            )
    }

    @Test
    fun `ensure package is correct`() {
        setupGithubApiTestEnv()
        assertThat(generated.map { it.packageName }.distinct())
            .containsOnly(controllersPackage(basePackage))
    }

    @Test
    fun `ensure that subresource specific controllers are created`() {
        val api = SourceApi(readTextResource("/examples/githubApi/api.yaml"))
        val controllers =
            KtorControllerInterfaceGenerator(
                Packages(basePackage),
                api,
            ).generate()

        assertThat(controllers.files).size().isEqualTo(6)
        assertThat(controllers.files.map { it.name }).containsAll(
            listOf(
                "ContributorsController",
                "OrganisationsController",
                "OrganisationsContributorsController",
                "RepositoriesController",
                "RepositoriesPullRequestsController",
            ),
        )

        val linkedFunctionNames =
            controllers.files
                .filter { it.name == "OrganisationsContributorsController" }
                .flatMap { it.members }
                .flatMap { (it as TypeSpec).funSpecs.map { t -> t.name } }
        val ownedFunctionNames =
            controllers.files
                .filter { it.name == "RepositoriesPullRequestsController" }
                .flatMap { it.members }
                .flatMap { (it as TypeSpec).funSpecs.map { t -> t.name } }
        assertThat(linkedFunctionNames).containsExactlyInAnyOrder(
            "get",
            "getById",
            "putById",
            "deleteById",
        )
        assertThat(ownedFunctionNames).containsExactlyInAnyOrder(
            "get",
            "getById",
            "post",
            "putById",
        )
    }

    @Test
    fun `ensure controller methods has the suspend modifier`() {
        val api = SourceApi(readTextResource("/examples/githubApi/api.yaml"))
        val controllers =
            KtorControllerInterfaceGenerator(
                Packages(basePackage),
                api,
            ).generate()

        assertThat(controllers.files).size().isEqualTo(6)
        assertThat(
            controllers.files
                .flatMap { file -> file.members }
                .flatMap { (it as TypeSpec).funSpecs.map(FunSpec::modifiers) }
                .all { it.contains(KModifier.SUSPEND) },
        ).isTrue()
    }

    @Test
    fun `adds disclaimer as comment to files if enabled`() {
        MutableSettings.updateSettings(
            outputOptions = setOf(OutputOptionType.ADD_FILE_DISCLAIMER),
        )
        val api = SourceApi(readTextResource("/examples/fileComment/api.yaml"))
        val generator =
            KtorControllerInterfaceGenerator(
                Packages("examples.fileComment"),
                api,
            )

        val controllers = generator.generate()
        val lib = generator.generateLibrary()

        val files = controllers.files + lib.toFileSpec()

        files.forEach { file ->
            assertThatGenerated(file.toString()).isEqualTo("/examples/fileComment/controllers/ktor/${file.name}.kt")
        }
    }

    private fun KtorControllerInterfaceGenerator.KtorControllers.toSingleFile(extraSpecs: Collection<ControllerLibraryType>): String {
        val destPackage = if (controllers.isNotEmpty()) controllers.first().destinationPackage else ""
        val singleFileBuilder = FileSpec.builder(destPackage, "dummyFilename")

        controllers.forEach {
            singleFileBuilder.addType(it.spec)
        }

        extraSpecs.forEach {
            singleFileBuilder.addType(it.spec)
            it.properties.forEach(singleFileBuilder::addProperty)
        }

        val singleFileString = singleFileBuilder.build().toString()

        return Linter.lintString(singleFileString)
    }

    @Test
    fun `ensure generates ByteArray body parameter and response for string with format binary`() {
        val api = SourceApi(readTextResource("/examples/binary/api.yaml"))
        val generator =
            KtorControllerInterfaceGenerator(
                Packages(basePackage),
                api,
            )
        val controllers = generator.generate()
        val lib = generator.generateLibrary()

        val fileStr = controllers.toSingleFile(lib)

        assertThatGenerated(fileStr.trim()).isEqualTo("/examples/binary/controllers/ktor/Controllers.kt")
    }

    @Test
    fun `ensure generates ByteArrayStream body parameter and response for string with format binary`() {
        MutableSettings.addOption(CodeGenTypeOverride.BYTEARRAY_AS_INPUTSTREAM)
        val api = SourceApi(readTextResource("/examples/binary/api.yaml"))
        val generator =
            KtorControllerInterfaceGenerator(
                Packages(basePackage),
                api,
            )
        val controllers = generator.generate()
        val lib = generator.generateLibrary()

        val fileStr = controllers.toSingleFile(lib)
        val expectedControllers = "/examples/binary/bytearray_as_inputstream/controllers/ktor/Controllers.kt"

        assertThatGenerated(fileStr).isEqualTo(expectedControllers)
    }

    @Test
    fun `correct controllers are generated for ControllerCodeGenOptionType_KTOR_OPERATION_METADATA_ON`() {
        val basePackage = "examples.authentication"
        val api = SourceApi(readTextResource("/examples/authentication/api.yaml"))
        val expectedPath = "/examples/authentication/ktor_operation_metadata_on/controllers/ktor/Controllers.kt"

        val generator =
            KtorControllerInterfaceGenerator(
                Packages(basePackage),
                api,
                setOf(ControllerCodeGenOptionType.KTOR_OPERATION_METADATA_ON),
            )
        val library = generator.generateLibrary()
        val controllers = generator.generate().toSingleFile(library)

        assertThatGenerated(controllers).isEqualTo(expectedPath)
    }

    @Test
    fun `correct controllers are generated for ControllerCodeGenOptionType_KTOR_WRAP_ROUTE_ON`() {
        val basePackage = "examples.authentication"
        val api = SourceApi(readTextResource("/examples/authentication/api.yaml"))
        val expectedPath = "/examples/authentication/ktor_wrap_route_on/controllers/ktor/Controllers.kt"

        val generator =
            KtorControllerInterfaceGenerator(
                Packages(basePackage),
                api,
                setOf(ControllerCodeGenOptionType.KTOR_WRAP_ROUTE_ON),
            )
        val library = generator.generateLibrary()
        val controllers = generator.generate().toSingleFile(library)

        assertThatGenerated(controllers).isEqualTo(expectedPath)
    }

    @Test
    fun `disambiguates metadata property names for overloaded controller methods with KTOR_OPERATION_METADATA_ON`() {
        val basePackage = "examples.ktorOperationMetadata"
        val api = SourceApi(readTextResource("/examples/ktorOperationMetadata/api.yaml"))
        val expectedPath = "/examples/ktorOperationMetadata/ktor_operation_metadata_on/controllers/ktor/Controllers.kt"

        val generator =
            KtorControllerInterfaceGenerator(
                Packages(basePackage),
                api,
                setOf(
                    ControllerCodeGenOptionType.GROUP_BY_TAG,
                    ControllerCodeGenOptionType.KTOR_OPERATION_METADATA_ON,
                ),
            )
        val library = generator.generateLibrary()
        val controllers = generator.generate().toSingleFile(library)

        assertThatGenerated(controllers).isEqualTo(expectedPath)
    }

    @Test
    fun `disambiguates metadata property names for overloaded controller methods with KTOR_WRAP_ROUTE_ON`() {
        val basePackage = "examples.ktorOperationMetadata"
        val api = SourceApi(readTextResource("/examples/ktorOperationMetadata/api.yaml"))
        val expectedPath = "/examples/ktorOperationMetadata/ktor_wrap_route_on/controllers/ktor/Controllers.kt"

        val generator =
            KtorControllerInterfaceGenerator(
                Packages(basePackage),
                api,
                setOf(
                    ControllerCodeGenOptionType.GROUP_BY_TAG,
                    ControllerCodeGenOptionType.KTOR_WRAP_ROUTE_ON,
                ),
            )
        val library = generator.generateLibrary()
        val controllers = generator.generate().toSingleFile(library)

        assertThatGenerated(controllers).isEqualTo(expectedPath)
    }

    @Test
    fun `generates OperationMetadata library type, OperationMetadataKey, and ApplicationCall accessor when enabled`() {
        val api = SourceApi(readTextResource("/examples/tagGrouping/api.yaml"))
        val generator =
            KtorControllerInterfaceGenerator(
                Packages(basePackage),
                api,
                setOf(ControllerCodeGenOptionType.KTOR_OPERATION_METADATA_ON),
            )

        val libraryFiles = generator.generateLibrary().toFileSpec()
        val metadataFile = libraryFiles.find { it.name == "OperationMetadata" }

        assertThat(metadataFile).isNotNull()
        val content = Linter.lintString(metadataFile.toString())
        assertThat(content).contains("public data class OperationMetadata(")
        assertThat(content).contains("public val operationId: String?,")
        assertThat(content).contains("public val path: String,")
        assertThat(content).contains("public val method: HttpMethod,")
        assertThat(content).contains("public val security: List<Map<String, List<String>>>,")
        assertThat(content).contains("public val extensions: Map<String, Any?>,")
        assertThat(content).contains(
            "public val OperationMetadataKey: AttributeKey<OperationMetadata> =\n    AttributeKey(\"OperationMetadata\")",
        )
        assertThat(content).contains("public val ApplicationCall.operationMetadata: OperationMetadata?")
        assertThat(content).contains("is RoutingCall -> route.attributes.getOrNull(OperationMetadataKey)")
        assertThat(content).contains("is RoutingPipelineCall -> route.attributes.getOrNull(OperationMetadataKey)")
    }

    @Test
    fun `omits OperationMetadata and wrapRoute by default`() {
        val api = SourceApi(readTextResource("/examples/tagGrouping/api.yaml"))
        val generator = KtorControllerInterfaceGenerator(Packages(basePackage), api)

        val libraryFiles = generator.generateLibrary().toFileSpec()
        assertThat(libraryFiles.map { it.name }).containsExactly("TypedApplicationCall")

        val generated = generator.generate().toSingleFile(generator.generateLibrary())
        assertThat(generated).doesNotContain("OperationMetadata")
        assertThat(generated).doesNotContain("wrapRoute")
        assertThat(generated).doesNotContain("attributes.put")
    }

    @Test
    fun `attaches OperationMetadata with resolved security and vendor extensions to routes`() {
        val spec =
            """
            openapi: 3.0.3
            info:
              title: Pet Store API
              version: 1.0.0
            security:
              - globalAuth: [read:all]
            paths:
              /pets:
                get:
                  tags: [pets]
                  operationId: listPets
                  security:
                    - userAuth: []
                    - adminAuth: [pets:write]
                      tenantHeader: []
                  x-token-verification: offline
                  x-rate-limit: 100
                  x-enabled: true
                  x-ratio: 0.75
                  x-nullable: null
                  x-roles: [reader, writer]
                  x-nested:
                    key: value
                    nestedFlag: false
                  responses:
                    '200':
                      description: OK
                post:
                  tags: [pets]
                  responses:
                    '201':
                      description: Created
              /pets/public:
                get:
                  tags: [pets]
                  operationId: publicPets
                  security: []
                  responses:
                    '200':
                      description: OK
              /pets/prohibited:
                get:
                  tags: [pets]
                  operationId: prohibitedPets
                  security:
                    - {}
                  responses:
                    '200':
                      description: OK
            """.trimIndent()

        val generator =
            KtorControllerInterfaceGenerator(
                Packages(basePackage),
                SourceApi(spec),
                setOf(
                    ControllerCodeGenOptionType.GROUP_BY_TAG,
                    ControllerCodeGenOptionType.KTOR_OPERATION_METADATA_ON,
                ),
            )
        val generated = generator.generate().toSingleFile(generator.generateLibrary())

        // Operation with multi-scheme OR + AND security, scopes, and rich x-* extensions
        assertThat(generated).contains("private val listPetsMeta: OperationMetadata =")
        assertThat(generated).contains("operationId = \"listPets\",")
        assertThat(generated).contains("path = \"/pets\",")
        assertThat(generated).contains("method = HttpMethod.Get,")
        assertThat(generated).contains("\"userAuth\" to emptyList()")
        assertThat(generated).contains("\"adminAuth\" to listOf(\"pets:write\")")
        assertThat(generated).contains("\"tenantHeader\" to emptyList()")
        assertThat(generated).contains("\"x-token-verification\" to \"offline\"")
        assertThat(generated).contains("\"x-rate-limit\" to 100")
        assertThat(generated).contains("\"x-enabled\" to true")
        assertThat(generated).contains("\"x-ratio\" to 0.75")
        assertThat(generated).contains("\"x-nullable\" to null")
        assertThat(generated).contains("\"x-roles\" to listOf(\"reader\", \"writer\")")
        assertThat(generated).contains("\"x-nested\" to mapOf(\"key\" to \"value\", \"nestedFlag\" to false)")
        assertThat(generated).contains("}.attributes.put(OperationMetadataKey, listPetsMeta)")
        assertThat(generated).doesNotContain("wrapRoute")

        // Omitted operationId inherits global security and has empty extensions
        assertThat(generated).contains("private val postMeta: OperationMetadata =")
        assertThat(generated).contains("operationId = null,")
        assertThat(generated).contains("method = HttpMethod.Post,")
        assertThat(generated).contains("\"globalAuth\" to listOf(\"read:all\")")
        assertThat(generated).contains("extensions = emptyMap(),")
        assertThat(generated).contains("}.attributes.put(OperationMetadataKey, postMeta)")

        // Explicit security: [] clears global security
        assertThat(generated).contains("private val publicPetsMeta: OperationMetadata =")
        assertThat(generated).contains("security = emptyList(),")
        assertThat(generated).contains("}.attributes.put(OperationMetadataKey, publicPetsMeta)")

        // Explicit security: [{}] yields listOf(emptyMap())
        assertThat(generated).contains("private val prohibitedPetsMeta: OperationMetadata =")
        assertThat(generated).contains("security = listOf(emptyMap()),")
        assertThat(generated).contains("}.attributes.put(OperationMetadataKey, prohibitedPetsMeta)")
    }

    @Test
    fun `wraps routes with wrapRoute for QUERY and contentType blocks when KTOR_WRAP_ROUTE_ON is set`() {
        val queryApi = SourceApi(readTextResource("/examples/queryOperation/api.yaml"))
        val queryGen =
            KtorControllerInterfaceGenerator(
                Packages(basePackage),
                queryApi,
                setOf(ControllerCodeGenOptionType.KTOR_WRAP_ROUTE_ON),
            )
        val queryCode = queryGen.generate().toSingleFile(queryGen.generateLibrary())

        assertThat(queryCode).contains(
            "wrapRoute: Route.(OperationMetadata, Route.() -> Unit) -> Unit = { _, build -> build() },",
        )
        assertThat(queryCode).contains("method = HttpMethod(\"QUERY\"),")
        assertThat(queryCode).contains(
            """
            |            wrapRoute(searchMeta) {
            |                route("/search", HttpMethod("QUERY")) {
            |                    handle {
            |                        val searchRequest = call.receive<SearchRequest>()
            |                        controller.search(searchRequest, TypedApplicationCall(call))
            |                    }
            |                }.attributes.put(OperationMetadataKey, searchMeta)
            |            }
            """.trimMargin(),
        )

        val mediaApi = SourceApi(readTextResource("/examples/multipleRequestMediaTypes/api.yaml"))
        val mediaGen =
            KtorControllerInterfaceGenerator(
                Packages(basePackage),
                mediaApi,
                setOf(ControllerCodeGenOptionType.KTOR_WRAP_ROUTE_ON),
            )
        val mediaCode = mediaGen.generate().toSingleFile(mediaGen.generateLibrary())

        assertThat(mediaCode).contains(
            """
            |            wrapRoute(createDetailsMeta) {
            |                contentType(ContentType.parse("application/json")) {
            |                    post("/distinct") {
            |                        val session = call.request.cookies["session"]
            |                        val requestsDetailsRequest = call.receive<RequestsDetailsRequest>()
            |                        controller.createDetails(session, requestsDetailsRequest, call)
            |                    }.attributes.put(OperationMetadataKey, createDetailsMeta)
            |                }
            |            }
            """.trimMargin(),
        )
    }

    @Test
    fun `resolves conflicting Ktor metadata and wrapRoute options safely`() {
        val api = SourceApi(readTextResource("/examples/authentication/api.yaml"))

        // OFF takes precedence over ON for metadata
        val metadataConflictGen =
            KtorControllerInterfaceGenerator(
                Packages(basePackage),
                api,
                setOf(
                    ControllerCodeGenOptionType.KTOR_OPERATION_METADATA_ON,
                    ControllerCodeGenOptionType.KTOR_OPERATION_METADATA_OFF,
                ),
            )
        val metadataConflictCode = metadataConflictGen.generate().toSingleFile(metadataConflictGen.generateLibrary())
        assertThat(metadataConflictCode).doesNotContain("OperationMetadata")

        // OFF takes precedence over ON for wrapRoute
        val wrapConflictGen =
            KtorControllerInterfaceGenerator(
                Packages(basePackage),
                api,
                setOf(
                    ControllerCodeGenOptionType.KTOR_WRAP_ROUTE_ON,
                    ControllerCodeGenOptionType.KTOR_WRAP_ROUTE_OFF,
                ),
            )
        val wrapConflictCode = wrapConflictGen.generate().toSingleFile(wrapConflictGen.generateLibrary())
        assertThat(wrapConflictCode).doesNotContain("wrapRoute")
        assertThat(wrapConflictCode).doesNotContain("OperationMetadata")

        // KTOR_WRAP_ROUTE_ON implies metadata even if KTOR_OPERATION_METADATA_OFF is also set
        val wrapImpliesMetaGen =
            KtorControllerInterfaceGenerator(
                Packages(basePackage),
                api,
                setOf(
                    ControllerCodeGenOptionType.KTOR_WRAP_ROUTE_ON,
                    ControllerCodeGenOptionType.KTOR_OPERATION_METADATA_OFF,
                ),
            )
        val wrapImpliesMetaCode = wrapImpliesMetaGen.generate().toSingleFile(wrapImpliesMetaGen.generateLibrary())
        assertThat(wrapImpliesMetaCode).contains("wrapRoute")
        assertThat(wrapImpliesMetaCode).contains("OperationMetadata")

        // AUTHENTICATION takes precedence over KTOR_WRAP_ROUTE_ON
        val authConflictGen =
            KtorControllerInterfaceGenerator(
                Packages(basePackage),
                api,
                setOf(
                    ControllerCodeGenOptionType.AUTHENTICATION,
                    ControllerCodeGenOptionType.KTOR_WRAP_ROUTE_ON,
                ),
            )
        val authConflictCode = authConflictGen.generate().toSingleFile(authConflictGen.generateLibrary())
        assertThat(authConflictCode).contains("authenticate(\"BasicAuth\", \"BearerAuth\", optional = false)")
        assertThat(authConflictCode).doesNotContain("wrapRoute")
    }
}
