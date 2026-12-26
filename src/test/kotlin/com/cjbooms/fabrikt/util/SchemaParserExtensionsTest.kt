package com.cjbooms.fabrikt.util

import com.cjbooms.fabrikt.generators.MutableSettings
import com.cjbooms.fabrikt.model.OpenApi3Document
import com.cjbooms.fabrikt.model.OpenApiSchema
import com.cjbooms.fabrikt.model.SourceApi
import com.cjbooms.fabrikt.parser.OpenApiDocumentParser
import com.cjbooms.fabrikt.parser.toGeneratorSchemaDocument
import com.cjbooms.fabrikt.util.ResourceHelper.readTextResource
import com.cjbooms.fabrikt.util.SchemaParserExtensions.basePath
import com.cjbooms.fabrikt.util.SchemaParserExtensions.findOneOfSuperInterface
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isDiscriminatorProperty
import com.cjbooms.fabrikt.util.SchemaParserExtensions.isNamedEnumUnion
import com.cjbooms.fabrikt.util.SchemaParserExtensions.mappingKeyForSchemaName
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Test

class SchemaParserExtensionsTest {
    @Test
    fun `repeated discriminator queries do not rescan the document`() {
        MutableSettings.updateSettings()
        ModelNameRegistry.clear()
        val parsed = OpenApiDocumentParser.parse(readTextResource("/examples/discriminatedOneOf/api.yaml"))
        val semantics = parsed.toGeneratorSchemaDocument()
        var classifications = 0
        val api =
            OpenApi3Document(
                parsed.kaizenModel,
                schemaSemanticsAt = {
                    classifications++
                    semantics.schemaSemanticsAt(it)
                },
            )
        val member = api.schemas.getValue("SomeObj")
        val property = member.properties.entries.first { it.key == "arrayOfStates" }

        assertThat(member.isDiscriminatorProperty(api, property)).isFalse()
        val initialClassifications = classifications
        assertThat(initialClassifications).isPositive()
        repeat(20) {
            assertThat(member.isDiscriminatorProperty(api, property)).isFalse()
        }
        assertThat(classifications).isEqualTo(initialClassifications)
        ModelNameRegistry.clear()
    }

    @Test
    fun `finds unions inside nested inline objects and array objects without following component cycles`() {
        MutableSettings.updateSettings()
        ModelNameRegistry.clear()
        val spec = readTextResource("/examples/discriminatedOneOf/api.yaml")
        val api = SourceApi(spec).openApi3
        val schemas = api.schemas.values.toList()
        val member = schemas.first { it.name == "OneObject" }
        val interfaces = member.findOneOfSuperInterface(api)

        assertThat(interfaces.map { ModelNameRegistry.getBySchema(it) })
            .contains("NestedInlineContainerValue", "NestedInlineContainerSelection")
        assertThat(interfaces.map { it.jsonReference }).doesNotHaveDuplicates()
        ModelNameRegistry.clear()
        val cached = member.findOneOfSuperInterface(api)
        assertThat(cached.map { ModelNameRegistry.getBySchema(it) })
            .contains("NestedInlineContainerValue", "NestedInlineContainerSelection")
        assertThat(cached.map { it.jsonReference }).containsExactlyElementsOf(interfaces.map { it.jsonReference })

        val otherApi = SourceApi(spec.replace("/OneObject", "/TwoObject")).openApi3
        assertThat(otherApi.schemas.getValue("OneObject").findOneOfSuperInterface(otherApi)).isEmpty()
        assertThat(OneOfSuperInterfaceCache(listOf(member)).find(member)).isEmpty()
        ModelNameRegistry.clear()
    }

    @Test
    fun `finds top-level, inline, and named-array oneOf super-interfaces in order`() {
        MutableSettings.updateSettings()
        ModelNameRegistry.clear()
        val spec =
            """
            |openapi: 3.0.0
            |info:
            |  title: test
            |  version: 1.0.0
            |paths: {}
            |components:
            |  schemas:
            |    NamedArrayUnion:
            |      type: array
            |      items:
            |        oneOf:
            |          - ${'$'}ref: '#/components/schemas/Member'
            |          - ${'$'}ref: '#/components/schemas/Other'
            |    InlineHolder:
            |      type: object
            |      properties:
            |        inlineUnion:
            |          oneOf:
            |            - ${'$'}ref: '#/components/schemas/Member'
            |            - ${'$'}ref: '#/components/schemas/Other'
            |    TopLevelUnion:
            |      oneOf:
            |        - ${'$'}ref: '#/components/schemas/Member'
            |        - ${'$'}ref: '#/components/schemas/Other'
            |    Member:
            |      type: object
            |      properties:
            |        id:
            |          type: string
            |    Other:
            |      type: object
            |      properties:
            |        name:
            |          type: string
            """.trimMargin()
        val api = SourceApi(spec).openApi3
        val member = api.schemas.getValue("Member")

        val expectedPaths =
            listOf(
                "/components/schemas/TopLevelUnion",
                "/components/schemas/InlineHolder/properties/inlineUnion",
                "/components/schemas/NamedArrayUnion",
            )

        val interfaces = member.findOneOfSuperInterface(api)
        assertThat(interfaces.map { it.jsonPathFromRoot }).containsExactlyElementsOf(expectedPaths)
        assertThat(ModelNameRegistry.getBySchema(interfaces[1])).isEqualTo("InlineHolderInlineUnion")

        ModelNameRegistry.clear()
        val fromList = member.findOneOfSuperInterface(api.schemas.values.toList())
        assertThat(fromList.map { it.jsonPathFromRoot }).containsExactlyElementsOf(expectedPaths)
        assertThat(ModelNameRegistry.getBySchema(fromList[1])).isEqualTo("InlineHolderInlineUnion")
        ModelNameRegistry.clear()
    }

    private fun apiWithServerUrl(url: String?): OpenApi3Document {
        val serverBlock = if (url == null) "" else "servers:\n  - url: \"$url\"\n"
        val spec =
            serverBlock +
                """
            |openapi: 3.1.0
            |info:
            |  title: test
            |  version: 1.0.0
            |paths:
            |  /ping:
            |    get:
            |      operationId: ping
            |      responses:
            |        '200':
            |          description: ok
                """.trimMargin()
        return OpenApi3Document(YamlUtils.parseOpenApi(spec))
    }

    @Test
    fun `basePath returns the path portion of a normal server url`() {
        assertThat(apiWithServerUrl("https://api.example.com/v2/").basePath()).isEqualTo("/v2")
        assertThat(apiWithServerUrl("https://api.example.com/v2").basePath()).isEqualTo("/v2")
    }

    @Test
    fun `basePath returns empty when there are no servers`() {
        assertThat(apiWithServerUrl(null).basePath()).isEqualTo("")
    }

    @Test
    fun `mappingKeyForSchemaName matches the full schema name, not a suffix of another schema name`() {
        val spec =
            """
            |openapi: 3.0.0
            |info:
            |  title: test
            |  version: 1.0.0
            |paths: {}
            |components:
            |  schemas:
            |    ParentAction:
            |      type: object
            |      discriminator:
            |        propertyName: actionType
            |        mapping:
            |          XCHILD: '#/components/schemas/XChildActionA'
            |          CHILD: '#/components/schemas/ChildActionA'
            |      properties:
            |        actionType:
            |          type: string
            |      required:
            |        - actionType
            |    ChildActionA:
            |      allOf:
            |        - ${'$'}ref: '#/components/schemas/ParentAction'
            |    XChildActionA:
            |      allOf:
            |        - ${'$'}ref: '#/components/schemas/ParentAction'
            """.trimMargin()
        val discriminator = OpenApiSchema(YamlUtils.parseOpenApi(spec).schemas["ParentAction"]!!).discriminator

        assertThat(discriminator.mappingKeyForSchemaName("XChildActionA")).isEqualTo("XCHILD")
        // '#/components/schemas/XChildActionA' ends with 'ChildActionA', so a plain endsWith
        // match resolves ChildActionA to whichever mapping happens to come first.
        assertThat(discriminator.mappingKeyForSchemaName("ChildActionA")).isEqualTo("CHILD")
    }

    @Test
    fun `basePath does not throw on a templated server url and returns empty`() {
        // Templated server URLs (issue #596) contain '{' and '}', which are illegal URI characters
        // and previously made URI.create() throw, aborting the whole code generation run.
        val api = apiWithServerUrl("https://{username}.gigantic-server.com:{port}/{basePath}")
        assertDoesNotThrow { api.basePath() }
        assertThat(api.basePath()).isEqualTo("")
    }

    @Test
    fun `a named enum union is a component, an inline union is not`() {
        // Only a component union has an emitted enum to point at. Merging an inline union
        // would name an enum that the inline paths never emit.
        val spec =
            """
            |openapi: 3.0.0
            |info:
            |  title: test
            |  version: 1.0.0
            |paths: {}
            |components:
            |  schemas:
            |    Animal:
            |      oneOf:
            |        - ${'$'}ref: '#/components/schemas/Cow'
            |        - ${'$'}ref: '#/components/schemas/Sheep'
            |    Holder:
            |      type: object
            |      properties:
            |        inline:
            |          oneOf:
            |            - type: string
            |              enum: [x]
            |            - type: string
            |              enum: [y]
            |    Cow:
            |      type: string
            |      enum: [Moo]
            |    Sheep:
            |      type: string
            |      enum: [Baa]
            """.trimMargin()
        val schemas = OpenApi3Document(YamlUtils.parseOpenApi(spec)).schemas

        assertThat(schemas.getValue("Animal").isNamedEnumUnion()).isTrue()
        assertThat(
            schemas
                .getValue("Holder")
                .properties
                .getValue("inline")
                .isNamedEnumUnion(),
        ).isFalse()
    }
}
