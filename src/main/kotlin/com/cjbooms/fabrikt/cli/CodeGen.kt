package com.cjbooms.fabrikt.cli

import com.cjbooms.fabrikt.configurations.Packages
import com.cjbooms.fabrikt.generators.MutableSettings
import com.cjbooms.fabrikt.generators.dependencies.DependenciesFormatter
import com.cjbooms.fabrikt.generators.dependencies.DependenciesFormatter.Notation
import com.cjbooms.fabrikt.generators.dependencies.DependenciesResolver
import com.cjbooms.fabrikt.model.SchemaConversionOptions
import com.cjbooms.fabrikt.model.SourceApi
import com.cjbooms.fabrikt.util.ApiFileLoader
import com.cjbooms.fabrikt.util.ApiFileReference
import com.cjbooms.fabrikt.util.AuthHeaderResolver
import com.cjbooms.fabrikt.util.AuthJsonLoader
import java.nio.file.Path
import java.util.logging.Logger
import kotlin.io.path.writeText

object CodeGen {
    private val logger = Logger.getGlobal()

    @JvmStatic
    fun main(args: Array<String>) {
        val codeGenArgs = CodeGenArgs.parse(args)

        MutableSettings.updateSettings(
            genTypes = codeGenArgs.targets,
            controllerOptions = codeGenArgs.controllerOptions,
            controllerTarget = codeGenArgs.controllerTarget,
            modelOptions = codeGenArgs.modelOptions,
            modelAdditionalAnnotations = codeGenArgs.modelAdditionalAnnotations,
            modelSuffix = codeGenArgs.modelSuffix,
            clientOptions = codeGenArgs.clientOptions,
            aggregateClientName = codeGenArgs.aggregateClientName,
            clientTarget = codeGenArgs.clientTarget,
            openfeignClientName = codeGenArgs.openfeignClientName,
            typeOverrides = codeGenArgs.typeOverrides,
            customTypeMappings = codeGenArgs.customTypeMappings,
            schemaTypeMappings = codeGenArgs.schemaTypeMappings,
            validationLibrary = codeGenArgs.validationLibrary,
            externalRefResolutionMode = codeGenArgs.externalRefResolutionMode,
            serializationLibrary = codeGenArgs.serializationLibrary,
            instantLibrary = codeGenArgs.instantLibrary,
            jacksonNullabilityMode = codeGenArgs.jacksonNullabilityMode,
            additionalProperties = codeGenArgs.additionalProperties,
            outputOptions = codeGenArgs.outputOptions,
            visibility = codeGenArgs.visibility,
            operationIdTransform = codeGenArgs.operationIdTransform,
        )

        val resolvedAuth = AuthHeaderResolver.resolveHeaders(codeGenArgs.auth, System::getenv)

        generate(
            basePackage = codeGenArgs.basePackage,
            apiFile = codeGenArgs.apiFile,
            jsonSchemaFile = codeGenArgs.jsonSchemaFile,
            outputDir = codeGenArgs.outputDirectory,
            apiFragments = codeGenArgs.apiFragments,
            srcPath = codeGenArgs.srcPath,
            resourcesPath = codeGenArgs.resourcesPath,
            resolvedAuth = resolvedAuth,
            jsonSchemaRootName = codeGenArgs.jsonSchemaRootName,
            clientCommonPackage = codeGenArgs.clientCommonPackage,
        )
        generateCodeDependencies(
            outputDir = codeGenArgs.outputDirectory,
            dependenciesGenerationMode = codeGenArgs.dependenciesGenerationMode,
        )
    }

    internal fun generate(
        basePackage: String,
        apiFile: String,
        jsonSchemaFile: String?,
        outputDir: Path,
        apiFragments: List<String> = emptyList(),
        srcPath: Path,
        resourcesPath: Path,
        resolvedAuth: List<Pair<String, String>> = emptyList(),
        jsonSchemaRootName: String? = null,
        clientCommonPackage: String? = null,
    ) {
        val apiFileReference = jsonSchemaFile?.let { ApiFileReference.parse(it) }
        val primaryInputParam = if (jsonSchemaFile != null) "--json-schema-file" else "--api-file"
        val suppliedApi = ApiFileLoader.load(apiFileReference?.location ?: apiFile, primaryInputParam, resolvedAuth)
        val fragments = apiFragments.map { ApiFileLoader.load(it, "--api-fragment", resolvedAuth).content }

        logger.info("Generating code and dumping to $outputDir/")

        val jsonLoader = if (resolvedAuth.isNotEmpty()) AuthJsonLoader(resolvedAuth) else null
        val packages = Packages(basePackage, clientCommonPackage)
        val schemaConversion =
            apiFileReference?.let { SchemaConversionOptions(it.jsonSchemaPointer ?: "", jsonSchemaRootName) }
        val sourceApi = SourceApi.create(suppliedApi.content, fragments, suppliedApi.baseUri, jsonLoader, schemaConversion)

        val generator = CodeGenerator(packages, sourceApi, srcPath, resourcesPath)
        generator.generate().forEach { it.writeFileTo(outputDir.toFile()) }
    }

    internal fun generateCodeDependencies(
        outputDir: Path,
        dependenciesGenerationMode: DependenciesGenerationMode,
    ) = when (dependenciesGenerationMode) {
        DependenciesGenerationMode.NONE -> null
        DependenciesGenerationMode.GRADLE_NOTATION -> Notation.GRADLE
        DependenciesGenerationMode.MAVEN_NOTATION -> Notation.MAVEN
    }?.let { notation ->
        DependenciesFormatter(notation).format(DependenciesResolver(MutableSettings).resolve())
    }?.let { content ->
        outputDir.resolve("dependencies").writeText(content)
    }
}
