package com.cjbooms.fabrikt.cli

import com.cjbooms.fabrikt.cli.CodeGenerationType.CLIENT
import com.cjbooms.fabrikt.cli.CodeGenerationType.CONTROLLERS
import com.cjbooms.fabrikt.cli.CodeGenerationType.HTTP_MODELS
import com.cjbooms.fabrikt.cli.CodeGenerationType.QUARKUS_REFLECTION_CONFIG
import com.cjbooms.fabrikt.configurations.Packages
import com.cjbooms.fabrikt.generators.MutableSettings
import com.cjbooms.fabrikt.generators.client.ApiSecurityGenerator
import com.cjbooms.fabrikt.generators.client.OkHttpClientGenerator
import com.cjbooms.fabrikt.generators.client.OpenFeignInterfaceGenerator
import com.cjbooms.fabrikt.generators.client.SpringHttpInterfaceGenerator
import com.cjbooms.fabrikt.generators.client.generateAggregateClient
import com.cjbooms.fabrikt.generators.controller.KtorClientGenerator
import com.cjbooms.fabrikt.generators.controller.KtorControllerInterfaceGenerator
import com.cjbooms.fabrikt.generators.controller.MicronautControllerInterfaceGenerator
import com.cjbooms.fabrikt.generators.controller.SpringControllerInterfaceGenerator
import com.cjbooms.fabrikt.generators.model.ModelGenerator
import com.cjbooms.fabrikt.generators.model.QuarkusReflectionModelGenerator
import com.cjbooms.fabrikt.model.GeneratedFile
import com.cjbooms.fabrikt.model.KotlinSourceSet
import com.cjbooms.fabrikt.model.Models
import com.cjbooms.fabrikt.model.ResourceFile
import com.cjbooms.fabrikt.model.ResourceSourceSet
import com.cjbooms.fabrikt.model.SourceApi
import com.cjbooms.fabrikt.model.toFileSpec
import com.squareup.kotlinpoet.FileSpec
import java.nio.file.Path

class CodeGenerator(
    private val packages: Packages,
    private val sourceApi: SourceApi,
    private val srcPath: Path,
    private val resourcesPath: Path,
) {
    private var generatedModels: Models? = null

    fun generate(): Collection<GeneratedFile> {
        generatedModels = null
        return MutableSettings.generationTypes.map(::generateCode).flatten()
    }

    private fun generateCode(generationType: CodeGenerationType): Collection<GeneratedFile> =
        when (generationType) {
            CLIENT -> generateClient()
            CONTROLLERS -> generateControllerInterfaces()
            HTTP_MODELS -> generateModels()
            QUARKUS_REFLECTION_CONFIG -> generateQuarkusReflectionResource()
        }

    private fun generateModels(): Collection<GeneratedFile> = sourceSet(models().files)

    private fun generateControllerInterfaces(): Collection<GeneratedFile> {
        val models = models()
        return sourceSet(controllers()).plus(sourceSet(models.files))
    }

    private fun generateClient(): Collection<GeneratedFile> {
        val models = models()
        val clientGenerator =
            when (MutableSettings.clientTarget) {
                ClientCodeGenTargetType.OK_HTTP -> OkHttpClientGenerator(packages, sourceApi, srcPath)
                ClientCodeGenTargetType.OPEN_FEIGN -> OpenFeignInterfaceGenerator(packages, sourceApi)
                ClientCodeGenTargetType.SPRING_HTTP_INTERFACE -> SpringHttpInterfaceGenerator(packages, sourceApi, srcPath)
                ClientCodeGenTargetType.KTOR -> KtorClientGenerator(packages, sourceApi, srcPath)
            }
        val options = MutableSettings.clientOptions
        val clients = clientGenerator.generate(options)
        val aggregateFiles =
            if (ClientCodeGenOptionType.AGGREGATE_CLIENT in options) {
                listOfNotNull(
                    generateAggregateClient(packages, clients.clients, sourceApi.openApi3.title, MutableSettings.aggregateClientName),
                ).toFileSpec()
            } else {
                emptyList()
            }
        val securityFiles =
            if (ClientCodeGenOptionType.OPENAPI_SECURITY in options) {
                listOf(ApiSecurityGenerator(packages, sourceApi).generate())
            } else {
                emptyList()
            }
        val libFiles = clientGenerator.generateLibrary(options)
        return sourceSet(clients.files + aggregateFiles + securityFiles).plus(libFiles).plus(sourceSet(models.files))
    }

    private fun generateQuarkusReflectionResource(): Collection<GeneratedFile> = resourceSet(resources(models()))

    private fun sourceSet(fileSpec: Collection<FileSpec>) = setOf(KotlinSourceSet(fileSpec, srcPath))

    private fun resourceSet(resFiles: Collection<ResourceFile>) = setOf(ResourceSourceSet(resFiles, resourcesPath))

    private fun models(): Models = generatedModels ?: ModelGenerator(packages, sourceApi).generate().also { generatedModels = it }

    private fun resources(models: Models): List<ResourceFile> = listOfNotNull(QuarkusReflectionModelGenerator(models).generate())

    private fun controllers(): List<FileSpec> {
        val generator =
            when (MutableSettings.controllerTarget) {
                ControllerCodeGenTargetType.SPRING ->
                    SpringControllerInterfaceGenerator(
                        packages,
                        sourceApi,
                        MutableSettings.validationLibrary.annotations,
                        MutableSettings.controllerOptions,
                    )

                ControllerCodeGenTargetType.MICRONAUT ->
                    MicronautControllerInterfaceGenerator(
                        packages,
                        sourceApi,
                        MutableSettings.validationLibrary.annotations,
                        MutableSettings.controllerOptions,
                    )

                ControllerCodeGenTargetType.KTOR ->
                    KtorControllerInterfaceGenerator(
                        packages,
                        sourceApi,
                        MutableSettings.controllerOptions,
                    )
            }

        val controllerFiles: Collection<FileSpec> = generator.generate().files
        val libFiles: Collection<FileSpec> =
            generator.generateLibrary().map {
                FileSpec
                    .builder(it.className)
                    .addType(it.spec)
                    .apply { it.properties.forEach(::addProperty) }
                    .build()
            }

        return controllerFiles.plus(libFiles)
    }
}
