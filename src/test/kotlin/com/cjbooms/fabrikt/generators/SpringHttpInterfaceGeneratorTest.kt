package com.cjbooms.fabrikt.generators

import com.cjbooms.fabrikt.cli.ClientCodeGenOptionType
import com.cjbooms.fabrikt.cli.ClientCodeGenTargetType
import com.cjbooms.fabrikt.cli.CodeGenerationType
import com.cjbooms.fabrikt.cli.ModelCodeGenOptionType
import com.cjbooms.fabrikt.cli.OutputOptionType
import com.cjbooms.fabrikt.configurations.Packages
import com.cjbooms.fabrikt.generators.client.SpringHttpInterfaceGenerator
import com.cjbooms.fabrikt.generators.model.ModelGenerator
import com.cjbooms.fabrikt.model.ClientType
import com.cjbooms.fabrikt.model.Models
import com.cjbooms.fabrikt.model.SourceApi
import com.cjbooms.fabrikt.util.GeneratedCodeAsserter.Companion.assertThatGenerated
import com.cjbooms.fabrikt.util.Linter
import com.cjbooms.fabrikt.util.ModelNameRegistry
import com.cjbooms.fabrikt.util.ResourceHelper.readTextResource
import com.squareup.kotlinpoet.FileSpec
import com.sun.net.httpserver.HttpServer
import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.kotlin.cli.common.ExitCode
import org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.web.client.RestClient
import org.springframework.web.client.support.RestClientAdapter
import org.springframework.web.service.invoker.HttpServiceProxyFactory
import org.springframework.web.util.DefaultUriBuilderFactory
import org.springframework.web.util.UriBuilderFactory
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.net.InetSocketAddress
import java.net.URLClassLoader
import java.nio.file.Path
import java.util.stream.Stream
import kotlin.io.path.writeText

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SpringHttpInterfaceGeneratorTest {
    @Suppress("unused")
    private fun fullApiTestCases(): Stream<String> =
        Stream.of(
            "queryOperation",
            "multipleRequestMediaTypes",
            "springHttpInterfaceClient",
            "multiMediaType",
            "pathLevelParameters",
            "parameterNameClash",
            "tagGrouping",
            "cookieParameters",
            "deprecatedOperations",
            "multipartClientParts",
        )

    @BeforeEach
    fun init() {
        MutableSettings.updateSettings(
            genTypes = setOf(CodeGenerationType.CLIENT),
            clientTarget = ClientCodeGenTargetType.SPRING_HTTP_INTERFACE,
            modelOptions = setOf(ModelCodeGenOptionType.X_EXTENSIBLE_ENUMS),
        )
        ModelNameRegistry.clear()
    }

    @ParameterizedTest
    @MethodSource("fullApiTestCases")
    fun `correct Spring HTTP Interface clients are generated from a full API definition`(testCaseName: String) {
        runTestCase(testCaseName, options = optionsFor(testCaseName))
    }

    @Test
    fun `correct Spring HTTP Interface clients are generated with suspend modifier`() {
        runTestCase(
            "springHttpInterfaceClient",
            clientFileName = "SuspendableSpringHttpInterfaceClient.kt",
            options = setOf(ClientCodeGenOptionType.SUSPEND_MODIFIER),
        )
    }

    @Test
    fun `correct Spring HTTP Interface clients are generated with response entity wrapper and spring annotation`() {
        runTestCase(
            "springHttpInterfaceClient",
            clientFileName = "SpringHttpInterfaceClientWithResponseEntity.kt",
            options =
                setOf(
                    ClientCodeGenOptionType.SPRING_RESPONSE_ENTITY_WRAPPER,
                ),
        )
    }

    @Test
    fun `one typed function per response media type is generated for the Spring HTTP Interface client`() {
        val packages = Packages("examples.multiMediaType")
        val sourceApi = SourceApi(readTextResource("/examples/multiMediaType/api.yaml"))

        val clientCode =
            SpringHttpInterfaceGenerator(packages, sourceApi)
                .generate(setOf(ClientCodeGenOptionType.RESPONSE_MEDIA_TYPE_FUNCTIONS))
                .clients
                .toSingleFile()

        assertThatGenerated(clientCode).isEqualTo("/examples/multiMediaType/client/responseMediaTypeFunctions/SpringHttpInterfaceClient.kt")
    }

    @ParameterizedTest
    @ValueSource(strings = ["3.0.3", "3.1.2", "3.2.0"])
    fun `request body media type is used as content type`(openApiVersion: String) {
        val sourceApi =
            SourceApi(
                """
                openapi: $openApiVersion
                info:
                  title: Content type test
                  version: "1.0"
                paths:
                  /messages:
                    post:
                      requestBody:
                        content:
                          application/vnd.example+json:
                            schema:
                              type: string
                          application/json:
                            schema:
                              type: string
                      responses:
                        "204":
                          description: Accepted
                """.trimIndent(),
            )

        val clientCode =
            SpringHttpInterfaceGenerator(Packages("examples.contentType"), sourceApi)
                .generate(emptySet())
                .clients
                .toSingleFile()

        assertThat(clientCode).contains("contentType = \"application/vnd.example+json\"")
    }

    @Test
    fun `inline response object is used as the client return type`() {
        val sourceApi = SourceApi(readTextResource("/examples/inlineResponseObject/api.yaml"))

        val clientCode =
            SpringHttpInterfaceGenerator(Packages("examples.inlineResponseObject"), sourceApi)
                .generate(emptySet())
                .clients
                .toSingleFile()

        assertThat(clientCode).contains("import examples.inlineResponseObject.models.WidgetResponse")
        assertThat(clientCode).contains("): WidgetResponse")
    }

    @Test
    fun `URI builder factory changes the destination while retaining path and query parameters`(
        @TempDir directory: Path,
    ) {
        val api =
            SourceApi(
                """
                openapi: 3.0.3
                info: { title: Items, version: '1' }
                paths:
                  /items/{id}:
                    get:
                      operationId: getItem
                      parameters:
                        - { name: id, in: path, required: true, schema: { type: string } }
                        - { name: uriBuilderFactory, in: query, required: true, schema: { type: string } }
                      responses:
                        '200':
                          description: Item
                          content:
                            text/plain:
                              schema: { type: string }
                """.trimIndent(),
            )
        val clientSource =
            SpringHttpInterfaceGenerator(Packages("examples.dynamicBaseUrl"), api)
                .generate(setOf(ClientCodeGenOptionType.SPRING_URI_BUILDER_FACTORY))
                .files
                .single()
        val source = directory.resolve("ItemsClient.kt").apply { writeText(clientSource.toString()) }
        val output = directory.resolve("classes")
        val classpath =
            listOf(Unit::class.java, UriBuilderFactory::class.java).joinToString(File.pathSeparator) {
                Path
                    .of(
                        it.protectionDomain.codeSource.location
                            .toURI(),
                    ).toString()
            }
        val diagnostics = ByteArrayOutputStream()
        val result =
            K2JVMCompiler().exec(
                PrintStream(diagnostics),
                "-no-stdlib",
                "-no-reflect",
                "-jvm-target",
                "17",
                "-classpath",
                classpath,
                "-d",
                output.toString(),
                source.toString(),
            )
        assertThat(result).withFailMessage(diagnostics.toString()).isEqualTo(ExitCode.OK)

        URLClassLoader(arrayOf(output.toUri().toURL()), javaClass.classLoader).use { loader ->
            val type = loader.loadClass("examples.dynamicBaseUrl.client.ItemsClient")
            val proxy = HttpServiceProxyFactory.builderFor(RestClientAdapter.create(RestClient.create())).build().createClient(type)
            val getItem =
                type.getMethod(
                    "getItem",
                    String::class.java,
                    String::class.java,
                    UriBuilderFactory::class.java,
                    Map::class.java,
                    Map::class.java,
                )
            for (backend in listOf("first", "second")) {
                val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
                server.createContext("/backend/items/item-1") { exchange ->
                    val response = "$backend ${exchange.requestURI}".toByteArray()
                    exchange.responseHeaders.set("Content-Type", "text/plain")
                    exchange.sendResponseHeaders(200, response.size.toLong())
                    exchange.responseBody.use { it.write(response) }
                }
                server.start()
                try {
                    val uriFactory = DefaultUriBuilderFactory("http://127.0.0.1:${server.address.port}/backend")
                    val response = getItem.invoke(proxy, "item-1", "query", uriFactory, emptyMap<String, Any>(), emptyMap<String, Any>())
                    assertThat(response).isEqualTo("$backend /backend/items/item-1?uriBuilderFactory=query")
                } finally {
                    server.stop(0)
                }
            }
        }
    }

    private fun runTestCase(
        testCaseName: String,
        clientFileName: String = "SpringHttpInterfaceClient.kt",
        options: Set<ClientCodeGenOptionType> = emptySet(),
    ) {
        val packages = Packages("examples.$testCaseName")
        val sourceApi = SourceApi(readTextResource("/examples/$testCaseName/api.yaml"))

        val expectedModel = "/examples/$testCaseName/models/ClientModels.kt"
        val expectedClient = expectedClientPath(testCaseName, clientFileName)

        val models =
            ModelGenerator(
                packages,
                sourceApi,
            ).generate().toSingleFile()
        val clientCode =
            SpringHttpInterfaceGenerator(
                packages,
                sourceApi,
            ).generate(options)
                .clients
                .toSingleFile()

        assertThatGenerated(clientCode).isEqualTo(expectedClient)
        if (testCaseName != "tagGrouping") {
            assertThatGenerated(models).isEqualTo(expectedModel)
        }
    }

    private fun optionsFor(testCaseName: String): Set<ClientCodeGenOptionType> =
        if (testCaseName == "tagGrouping") setOf(ClientCodeGenOptionType.GROUP_BY_TAG) else emptySet()

    private fun expectedClientPath(
        testCaseName: String,
        fileName: String,
    ): String =
        if (testCaseName == "tagGrouping") {
            "/examples/$testCaseName/client/grouped/$fileName"
        } else {
            "/examples/$testCaseName/client/$fileName"
        }

    @Test
    fun `adds disclaimer as comment to files if enabled`() {
        MutableSettings.updateSettings(
            outputOptions = setOf(OutputOptionType.ADD_FILE_DISCLAIMER),
        )
        val api = SourceApi(readTextResource("/examples/fileComment/api.yaml"))
        val generator =
            SpringHttpInterfaceGenerator(
                Packages("examples.fileComment"),
                api,
            )
        val clientFiles = generator.generate(emptySet()).files

        clientFiles.forEach { file ->
            assertThatGenerated(file.toString()).isEqualTo("/examples/fileComment/client/spring/${file.name}.kt")
        }
    }

    private fun Collection<ClientType>.toSingleFile(): String {
        val destPackage = if (this.isNotEmpty()) first().destinationPackage else ""
        val singleFileBuilder = FileSpec.builder(destPackage, "dummyFilename")
        this.forEach {
            val builder =
                singleFileBuilder
                    .addType(it.spec)
            builder.build()
        }
        return Linter.lintString(singleFileBuilder.build().toString())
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
