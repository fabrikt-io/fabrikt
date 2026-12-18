package com.cjbooms.fabrikt.generators

import com.cjbooms.fabrikt.cli.CodeGenTypeOverride
import com.cjbooms.fabrikt.cli.CodeGenerationType
import com.cjbooms.fabrikt.cli.ControllerCodeGenOptionType
import com.cjbooms.fabrikt.cli.CustomTypeMapping
import com.cjbooms.fabrikt.cli.OutputOptionType
import com.cjbooms.fabrikt.cli.SchemaTypeMapping
import com.cjbooms.fabrikt.cli.ValidationLibrary
import com.cjbooms.fabrikt.configurations.Packages
import com.cjbooms.fabrikt.generators.controller.SpringControllerInterfaceGenerator
import com.cjbooms.fabrikt.generators.controller.SpringControllers
import com.cjbooms.fabrikt.generators.controller.metadata.SpringImports
import com.cjbooms.fabrikt.model.Destinations.controllersPackage
import com.cjbooms.fabrikt.model.SourceApi
import com.cjbooms.fabrikt.model.toFileSpec
import com.cjbooms.fabrikt.util.GeneratedCodeAsserter.Companion.assertThatGenerated
import com.cjbooms.fabrikt.util.Linter
import com.cjbooms.fabrikt.util.ModelNameRegistry
import com.cjbooms.fabrikt.util.ResourceHelper.readFolder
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
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.MethodSource
import java.nio.file.Path
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SpringControllerGeneratorTest {
    private val basePackage = "ie.zalando"
    private lateinit var generated: Collection<FileSpec>

    @Suppress("unused")
    private fun testCases(): Stream<String> =
        Stream.of(
            "queryOperation",
            "multipleRequestMediaTypes",
            "arrays",
            "boundedModelNameCollisions",
            "githubApi",
            "singleAllOf",
            "pathLevelParameters",
            "parameterNameClash",
            "jakartaValidationAnnotations",
            "modelSuffix",
            "unsupportedInlinedDefinitions",
            "httpStatusCodeRangeDefinition",
            "multiMediaType",
            "inlinedEnumParameter",
            "inlineResponseObject",
            "tagGrouping",
            "requestBodiesSchema",
            "responsesSchema",
            "multipartUpload",
            "validationAnnotations",
            "stringConstraints",
            "customObjectMapping",
            "cookieParameters",
        )

    private fun setupGithubApiTestEnv(annotations: ValidationAnnotations = JavaxValidationAnnotations) {
        val api = SourceApi(readTextResource("/examples/githubApi/api.yaml"))
        generated = SpringControllerInterfaceGenerator(Packages(basePackage), api, annotations).generate().files
    }

    @BeforeEach
    fun init() {
        MutableSettings.updateSettings(genTypes = setOf(CodeGenerationType.CONTROLLERS))
        ModelNameRegistry.clear()
    }

    // @Test
    // fun `debug single test`() = `correct models are generated for different OpenApi Specifications`("singleAllOf")

    @ParameterizedTest
    @MethodSource("testCases")
    fun `correct models are generated for different OpenApi Specifications`(testCaseName: String) {
        val basePackage = "examples.$testCaseName"
        val api = SourceApi(readTextResource("/examples/$testCaseName/api.yaml"))
        val expectedControllers = "/examples/$testCaseName/controllers/spring/Controllers.kt"

        if (testCaseName == "modelSuffix") {
            MutableSettings.updateSettings(modelSuffix = "Dto")
        }
        if (testCaseName == "stringConstraints") {
            MutableSettings.updateSettings(
                genTypes = setOf(CodeGenerationType.CONTROLLERS),
                customTypeMappings = listOf(CustomTypeMapping.parse("string:foo-id=examples.stringConstraints.FooId")),
            )
        }
        if (testCaseName == "customObjectMapping") {
            MutableSettings.updateSettings(
                genTypes = setOf(CodeGenerationType.CONTROLLERS),
                customTypeMappings = listOf(CustomTypeMapping.parse("object:money=examples.customObjectMapping.Money")),
                schemaTypeMappings =
                    listOf(
                        SchemaTypeMapping.parse("MerchantId=examples.customObjectMapping.MerchantId"),
                        SchemaTypeMapping.parse("Merchant=examples.customObjectMapping.Merchant"),
                    ),
            )
        }

        val options = if (testCaseName == "tagGrouping") setOf(ControllerCodeGenOptionType.GROUP_BY_TAG) else emptySet()

        val controllers =
            SpringControllerInterfaceGenerator(
                Packages(basePackage),
                api,
                JavaxValidationAnnotations,
                options,
            ).generate().toSingleFile()

        assertThatGenerated(controllers).isEqualTo(expectedControllers)
    }

    private fun multipartControllers(vararg options: ControllerCodeGenOptionType): String =
        SpringControllerInterfaceGenerator(
            Packages("examples.multipartUpload"),
            SourceApi(readTextResource("/examples/multipartUpload/api.yaml")),
            JavaxValidationAnnotations,
            options.toSet(),
        ).generate().toSingleFile()

    @Test
    fun `suspend WebFlux controllers use FilePart for binary multipart uploads`() {
        val controllers =
            multipartControllers(
                ControllerCodeGenOptionType.SUSPEND_MODIFIER,
                ControllerCodeGenOptionType.WEBFLUX_FILE_PARTS,
            )

        val expectedControllers = "/examples/multipartUpload/webflux_file_parts/controllers/spring/Controllers.kt"
        assertThatGenerated(controllers).isEqualTo(expectedControllers)
    }

    @Test
    fun `suspend controllers keep MultipartFile by default`() {
        val controllers = multipartControllers(ControllerCodeGenOptionType.SUSPEND_MODIFIER)

        assertThat(controllers).contains(
            "suspend fun uploadSingleFile(",
            "`file`: MultipartFile",
            "files: List<MultipartFile>",
        )
    }

    @Test
    fun `WebFlux file parts do not require suspend functions`() {
        val controllers = multipartControllers(ControllerCodeGenOptionType.WEBFLUX_FILE_PARTS)

        assertThat(controllers).contains(
            "public fun uploadSingleFile(",
            "`file`: FilePart",
            "files: List<FilePart>",
        )
    }

    @Test
    fun `correct models are generated for ControllerCodeGenOptionType_AUTHENTICATION`() {
        val basePackage = "examples.authentication"
        val api = SourceApi(readTextResource("/examples/authentication/api.yaml"))
        val expectedControllers = "/examples/authentication/controllers/spring/Controllers.kt"

        val controllers =
            SpringControllerInterfaceGenerator(
                Packages(basePackage),
                api,
                JavaxValidationAnnotations,
                setOf(ControllerCodeGenOptionType.AUTHENTICATION),
            ).generate().toSingleFile()

        assertThatGenerated(controllers).isEqualTo(expectedControllers)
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
    fun `ensure controller has correct annotations`() {
        setupGithubApiTestEnv()
        val controllerAnnotations =
            generated
                .flatMap { it.members.flatMap { ts -> (ts as TypeSpec).annotations.map { t -> t.typeName.toString() } } }
                .distinct()

        assertThat(controllerAnnotations).containsOnly(
            "org.springframework.stereotype.Controller",
            "org.springframework.validation.`annotation`.Validated",
            "org.springframework.web.bind.`annotation`.RequestMapping",
        )
    }

    @ParameterizedTest
    @EnumSource(ValidationLibrary::class)
    fun `ensure controller method parameters have correct validation annotations`(library: ValidationLibrary) {
        setupGithubApiTestEnv(library.annotations)
        if (library == ValidationLibrary.NO_VALIDATION) return
        val desiredPackagePrefix =
            when (library) {
                ValidationLibrary.JAVAX_VALIDATION -> "javax.validation."
                ValidationLibrary.JAKARTA_VALIDATION -> "jakarta.validation."
                else -> throw IllegalArgumentException("Unknown library: $library")
            }
        val parameterValidationAnnotations =
            generated
                .flatMap { it.members }
                .filterIsInstance<TypeSpec>()
                .flatMap { it.funSpecs }
                .flatMap { it.parameters }
                .flatMap { it.annotations }
                .map { it.typeName.toString() }
                .filter { ".validation." in it }
                .distinct()

        assertThat(parameterValidationAnnotations).isNotEmpty
        assertThat(parameterValidationAnnotations).allMatch { it.startsWith(desiredPackagePrefix) }
    }

    @Test
    fun `ensure that subresource specific controllers are created`() {
        val api = SourceApi(readTextResource("/examples/githubApi/api.yaml"))
        val controllers =
            SpringControllerInterfaceGenerator(Packages(basePackage), api, JavaxValidationAnnotations).generate()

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
    fun `ensure controller methods has the correct modifiers`() {
        val api = SourceApi(readTextResource("/examples/githubApi/api.yaml"))
        val controllers =
            SpringControllerInterfaceGenerator(
                Packages(basePackage),
                api,
                JavaxValidationAnnotations,
                setOf(ControllerCodeGenOptionType.SUSPEND_MODIFIER),
            ).generate()

        assertThat(controllers.files).size().isEqualTo(6)
        assertThat(
            controllers.files
                .flatMap { file -> file.members }
                .flatMap { (it as TypeSpec).funSpecs.map(FunSpec::modifiers) }
                .all { it.contains(KModifier.SUSPEND) },
        ).isTrue()
    }

    private fun SpringControllers.toSingleFile(): String {
        val destPackage = if (controllers.isNotEmpty()) controllers.first().destinationPackage else ""
        val singleFileBuilder = FileSpec.builder(destPackage, "dummyFilename")
        controllers.forEach {
            val builder =
                singleFileBuilder
                    .addImport(SpringImports.Static.REQUEST_METHOD.first, SpringImports.Static.REQUEST_METHOD.second)
                    .addImport(
                        SpringImports.Static.RESPONSE_STATUS.first,
                        SpringImports.Static.RESPONSE_STATUS.second,
                    ).addType(it.spec)
            builder.build()
        }
        return Linter.lintString(singleFileBuilder.build().toString())
    }

    @Test
    fun `controller parameters should have spring DateTimeFormat annotations`() {
        val api = SourceApi(readTextResource("/examples/springFormatDateAndDateTime/api.yaml"))
        val controllers =
            SpringControllerInterfaceGenerator(Packages(basePackage), api, JavaxValidationAnnotations)
                .generate()
                .toSingleFile()
        val expectedControllers = "/examples/springFormatDateAndDateTime/controllers/Controllers.kt"

        assertThatGenerated(controllers.trim()).isEqualTo(expectedControllers)
    }

    @Test
    fun `ensure generates ByteArray body parameter and response for string with format binary`() {
        val api = SourceApi(readTextResource("/examples/binary/api.yaml"))
        val controllers =
            SpringControllerInterfaceGenerator(Packages(basePackage), api, JavaxValidationAnnotations)
                .generate()
                .toSingleFile()
        val expectedControllers = "/examples/binary/controllers/spring/Controllers.kt"

        assertThatGenerated(controllers.trim()).isEqualTo(expectedControllers)
    }

    @Test
    fun `ensure generates ByteArrayStream body parameter and response for string with format binary`() {
        MutableSettings.addOption(CodeGenTypeOverride.BYTEARRAY_AS_INPUTSTREAM)
        val api = SourceApi(readTextResource("/examples/binary/api.yaml"))
        val controllers =
            SpringControllerInterfaceGenerator(Packages(basePackage), api, JavaxValidationAnnotations)
                .generate()
                .toSingleFile()
        val expectedControllers = "/examples/binary/bytearray_as_inputstream/controllers/spring/Controllers.kt"

        assertThatGenerated(controllers.trim()).isEqualTo(expectedControllers)
    }

    @Test
    fun `controller functions with x-async-support=false extension are NOT wrapped by CompletionStage while others are`() {
        val basePackage = "examples.completionStage"
        val api = SourceApi(readTextResource("/examples/githubApi/api.yaml"))
        val expectedControllers = "/examples/githubApi/controllers/spring-completion-stage/Controllers.kt"

        val controllers =
            SpringControllerInterfaceGenerator(
                Packages(basePackage),
                api,
                JavaxValidationAnnotations,
                setOf(ControllerCodeGenOptionType.COMPLETION_STAGE),
            ).generate().toSingleFile()

        assertThatGenerated(controllers).isEqualTo(expectedControllers)
    }

    @Test
    fun `sse controller functions return SseEmitter`() {
        val basePackage = "examples.sseEmitter"
        val api = SourceApi(readTextResource("/examples/springControllerSse/api.yaml"))
        val expectedControllers = "/examples/springControllerSse/controllers/Controllers.kt"

        val controllers =
            SpringControllerInterfaceGenerator(
                Packages(basePackage),
                api,
                JavaxValidationAnnotations,
                setOf(ControllerCodeGenOptionType.SSE_EMITTER),
            ).generate().toSingleFile()

        assertThatGenerated(controllers).isEqualTo(expectedControllers)
    }

    @Test
    fun `controller functions consumes multiple mime types in request body`() {
        val basePackage = "examples.sseEmitter"
        val api = SourceApi(readTextResource("/examples/springControllerMultipleConsumes/api.yaml"))
        val expectedControllers = "/examples/springControllerMultipleConsumes/controllers/Controllers.kt"

        val controllers =
            SpringControllerInterfaceGenerator(
                Packages(basePackage),
                api,
                JavaxValidationAnnotations,
            ).generate().toSingleFile()

        assertThatGenerated(controllers).isEqualTo(expectedControllers)
    }

    @Test
    fun `sse controller functions return array if disabled`() {
        val basePackage = "examples.sseEmitter"
        val api = SourceApi(readTextResource("/examples/springControllerSse/api.yaml"))
        val expectedControllers = "/examples/springControllerSse/controllers/ControllersDisabled.kt"

        val controllers =
            SpringControllerInterfaceGenerator(
                Packages(basePackage),
                api,
                JavaxValidationAnnotations,
            ).generate().toSingleFile()

        assertThatGenerated(controllers).isEqualTo(expectedControllers)
    }

    @Test
    fun `adds disclaimer as comment to files if enabled`() {
        MutableSettings.updateSettings(
            outputOptions = setOf(OutputOptionType.ADD_FILE_DISCLAIMER),
        )
        val api = SourceApi(readTextResource("/examples/fileComment/api.yaml"))
        val generator =
            SpringControllerInterfaceGenerator(
                Packages("examples.fileComment"),
                api,
                NoValidationAnnotations,
            )

        val expectedFiles = readFolder(Path.of("src/test/resources/examples/fileComment/controllers/spring"))

        val controllers = generator.generate()
        val lib = generator.generateLibrary()

        val files = controllers.files + lib.toFileSpec()

        files.forEach { file ->
            val key = "${file.name}.kt"
            val content = file.toString()
            assertThat(content).isEqualTo(expectedFiles[key])
        }
    }

    @Test
    fun `generates controllers without crashing for a templated server url with variables`() {
        // Issue #596: a server object with a templated url and a variables section caused
        // URI.create() in basePath() to throw, aborting the whole generation run.
        val spec =
            """
            openapi: 3.1.0
            info:
              title: test
              version: 1.0.0
            servers:
              - url: https://{username}.gigantic-server.com:{port}/{basePath}
                description: The production API server
                variables:
                  username:
                    default: demo
                  port:
                    enum:
                      - '8443'
                      - '443'
                    default: '8443'
                  basePath:
                    default: v2
            paths:
              /ping:
                get:
                  operationId: ping
                  responses:
                    '200':
                      description: ok
            """.trimIndent()

        val api = SourceApi(spec)
        val generated =
            SpringControllerInterfaceGenerator(Packages(basePackage), api, JavaxValidationAnnotations)
                .generate()
                .files

        assertThat(generated).isNotEmpty()
        // The templated url has no usable path, so the request mapping falls back to an empty base path.
        assertThat(generated.toString()).doesNotContain("{username}")
    }

    @Test
    fun `operationId transform strips prefix from generated controller function name`() {
        MutableSettings.updateSettings(
            genTypes = setOf(CodeGenerationType.CONTROLLERS),
            operationIdTransform = Regex(".*_") to "",
        )

        val spec =
            """
            openapi: "3.0.0"
            info:
              title: Test API
              version: "1.0"
            paths:
              /events:
                get:
                  operationId: Events_V2_GetEvents
                  responses:
                    '200':
                      description: Success
            """.trimIndent()

        val api = SourceApi(spec)
        val controllers =
            SpringControllerInterfaceGenerator(Packages(basePackage), api, JavaxValidationAnnotations)
                .generate()
                .toSingleFile()

        assertThat(controllers).contains("fun getEvents(")
        assertThat(controllers).doesNotContain("eventsV2GetEvents")
    }

    @Test
    fun `splits versioned success media types into one method per version`() {
        val controllers =
            generateControllersWithVersioningOption(VERSIONED_CONTRIBUTOR_SPEC)

        assertThat(controllers)
            .contains("fun getContributorVersion1(")
            .contains("fun getContributorVersion2(")
            .doesNotContain("fun getContributor(")
        assertThat(controllers)
            .contains("""produces = ["application/x.example.contributor+json;version=1"]""")
            .contains("""produces = ["application/x.example.contributor+json;version=2"]""")
            .contains("""version = "1"""")
            .contains("""version = "2"""")
            .contains("ResponseEntity<ContributorV1>")
            .contains("ResponseEntity<Contributor>")
    }

    @Test
    fun `does not split non-versioned multi-schema success responses`() {
        val spec =
            """
            openapi: "3.0.0"
            info:
              title: Test API
              version: "1.0"
            paths:
              /contributors/{id}:
                get:
                  operationId: getContributor
                  parameters:
                    - name: id
                      in: path
                      required: true
                      schema:
                        type: string
                  responses:
                    '200':
                      description: Success
                      content:
                        application/json:
                          schema:
                            ${'$'}ref: '#/components/schemas/Contributor'
                        application/xml:
                          schema:
                            ${'$'}ref: '#/components/schemas/ContributorXml'
            components:
              schemas:
                Contributor:
                  type: object
                  required: [id]
                  properties:
                    id:
                      type: string
                ContributorXml:
                  type: object
                  required: [name]
                  properties:
                    name:
                      type: string
            """.trimIndent()

        val controllers = generateControllersWithVersioningOption(spec)

        assertThat(controllers)
            .contains("fun getContributor(")
            .doesNotContain("Version1")
            .doesNotContain("version = ")
    }

    @Test
    fun `keeps single method when versioned and unversioned media types mix`() {
        val spec =
            """
            openapi: "3.0.0"
            info:
              title: Test API
              version: "1.0"
            paths:
              /contributors/{id}:
                get:
                  operationId: getContributor
                  parameters:
                    - name: id
                      in: path
                      required: true
                      schema:
                        type: string
                  responses:
                    '200':
                      description: Success
                      content:
                        application/x.example.contributor+json;version=1:
                          schema:
                            ${'$'}ref: '#/components/schemas/ContributorV1'
                        application/json:
                          schema:
                            ${'$'}ref: '#/components/schemas/Contributor'
            components:
              schemas:
                ContributorV1:
                  type: object
                  required: [id]
                  properties:
                    id:
                      type: string
                Contributor:
                  type: object
                  required: [name]
                  properties:
                    name:
                      type: string
            """.trimIndent()

        val controllers = generateControllersWithVersioningOption(spec)

        assertThat(controllers)
            .contains("fun getContributor(")
            .doesNotContain("Version1")
            .doesNotContain("version = ")
    }

    @Test
    fun `emits one method per version when several success codes repeat the versions`() {
        val spec =
            """
            openapi: "3.0.0"
            info:
              title: Test API
              version: "1.0"
            paths:
              /contributors/{id}:
                get:
                  operationId: getContributor
                  parameters:
                    - name: id
                      in: path
                      required: true
                      schema:
                        type: string
                  responses:
                    '200':
                      description: Success
                      content:
                        application/x.example.contributor+json;version=1:
                          schema:
                            ${'$'}ref: '#/components/schemas/ContributorV1'
                        application/x.example.contributor+json;version=2:
                          schema:
                            ${'$'}ref: '#/components/schemas/Contributor'
                    '201':
                      description: Created
                      content:
                        application/x.example.contributor+json;version=1:
                          schema:
                            ${'$'}ref: '#/components/schemas/ContributorV1'
                        application/x.example.contributor+json;version=2:
                          schema:
                            ${'$'}ref: '#/components/schemas/Contributor'
            components:
              schemas:
                ContributorV1:
                  type: object
                  required: [id]
                  properties:
                    id:
                      type: string
                Contributor:
                  type: object
                  required: [name]
                  properties:
                    name:
                      type: string
            """.trimIndent()

        val controllers = generateControllersWithVersioningOption(spec)

        assertThat(controllers)
            .containsOnlyOnce("fun getContributorVersion1(")
            .containsOnlyOnce("fun getContributorVersion2(")
    }

    @Test
    fun `emits the text of a numeric x-spring-api-version`() {
        val spec =
            """
            openapi: "3.0.0"
            info:
              title: Test API
              version: "1.0"
            paths:
              /events:
                get:
                  operationId: getEvents
                  x-spring-api-version: 2
                  responses:
                    '200':
                      description: Success
            """.trimIndent()

        val controllers =
            SpringControllerInterfaceGenerator(Packages(basePackage), SourceApi(spec), JavaxValidationAnnotations)
                .generate()
                .toSingleFile()

        assertThat(controllers).contains("version = \"2\"")
    }

    @Test
    fun `skips a non-scalar x-spring-api-version`() {
        val spec =
            """
            openapi: "3.0.0"
            info:
              title: Test API
              version: "1.0"
            paths:
              /events:
                get:
                  operationId: getEvents
                  x-spring-api-version:
                    - "1.0"
                    - "2.0"
                  responses:
                    '200':
                      description: Success
              /flags:
                get:
                  operationId: getFlags
                  x-spring-api-version: true
                  responses:
                    '200':
                      description: Success
            """.trimIndent()

        val controllers =
            SpringControllerInterfaceGenerator(Packages(basePackage), SourceApi(spec), JavaxValidationAnnotations)
                .generate()
                .toSingleFile()

        assertThat(controllers)
            .contains("fun getEvents(")
            .contains("fun getFlags(")
            .doesNotContain("version = ")
    }

    private fun generateControllersWithVersioningOption(spec: String): String =
        SpringControllerInterfaceGenerator(
            Packages(basePackage),
            SourceApi(spec),
            JavaxValidationAnnotations,
            setOf(ControllerCodeGenOptionType.RESPONSE_MEDIA_TYPE_VERSIONS),
        ).generate().toSingleFile()

    private companion object {
        private val VERSIONED_CONTRIBUTOR_SPEC =
            """
            openapi: "3.0.0"
            info:
              title: Test API
              version: "1.0"
            paths:
              /contributors/{id}:
                get:
                  operationId: getContributor
                  parameters:
                    - name: id
                      in: path
                      required: true
                      schema:
                        type: string
                  responses:
                    '200':
                      description: Success
                      content:
                        application/x.example.contributor+json;version=1:
                          schema:
                            ${'$'}ref: '#/components/schemas/ContributorV1'
                        application/x.example.contributor+json;version=2:
                          schema:
                            ${'$'}ref: '#/components/schemas/Contributor'
            components:
              schemas:
                ContributorV1:
                  type: object
                  required: [id, name]
                  properties:
                    id:
                      type: string
                    name:
                      type: string
                Contributor:
                  type: object
                  required: [id, name, role]
                  properties:
                    id:
                      type: string
                    name:
                      type: string
                    role:
                      type: string
            """.trimIndent()
    }
}
