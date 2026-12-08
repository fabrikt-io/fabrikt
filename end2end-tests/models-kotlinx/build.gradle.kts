import org.jetbrains.kotlin.gradle.dsl.JvmTarget

val fabriktCliJar = rootProject.tasks.named("shadowJar").map { it.outputs.files.singleFile }

val fabrikt: Configuration by configurations.creating

val generationDir = "$buildDir/generated"

sourceSets {
    main { java.srcDirs("$generationDir/src/main/kotlin") }
    test { java.srcDirs("$generationDir/src/test/kotlin") }
}

plugins {
    kotlin("jvm")
    kotlin("plugin.serialization") version "2.0.20"
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.datetime)

    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.bundles.junit)
    testImplementation(libs.assertj.core)
}

fun createGenerateCodeTask(name: String, apiFilePath: String, basePackage: String, additionalArgs: List<String> = emptyList()) =
    tasks.create(name, JavaExec::class) {
        inputs.files(file(apiFilePath))
        outputs.dir(generationDir)
        outputs.cacheIf { true }
        classpath = rootProject.files(fabriktCliJar)
        mainClass.set("io.fabrikt.cli.CodeGen")
        args = listOf(
            "--output-directory", generationDir,
            "--base-package", basePackage,
            "--api-file", apiFilePath,
            "--validation-library", "NO_VALIDATION",
            "--targets", "http_models",
            "--serialization-library", "KOTLINX_SERIALIZATION",
            "--instant-library", "KOTLIN_TIME_INSTANT",
        ).plus(additionalArgs)
        dependsOn(":jar")
        dependsOn(":shadowJar")
    }

tasks {
    val generateCodeTask = createGenerateCodeTask(
        "generateCode",
        "$projectDir/openapi/api.yaml",
        "com.example"
    )
    val generatePrimitiveTypesCodeTask = createGenerateCodeTask(
        "generatePrimitiveTypesCode",
        "${rootProject.projectDir}/src/test/resources/examples/primitiveTypes/api.yaml",
        "com.example.primitives"
    )
    val generateStringFormatOverrideCodeTask = createGenerateCodeTask(
        "generateStringFormatOverrideCode",
        "${rootProject.projectDir}/src/test/resources/examples/primitiveTypes/api.yaml",
        "com.example.stringformat",
        listOf(
            "--type-overrides", "UUID_AS_STRING",
            "--type-overrides", "URI_AS_STRING",
            "--type-overrides", "BYTE_AS_STRING",
            "--type-overrides", "BINARY_AS_STRING",
            "--type-overrides", "DATE_AS_STRING",
            "--type-overrides", "DATETIME_AS_STRING"
        )
    )

    val generateOpenEnumCodeTask = createGenerateCodeTask(
        "generateOpenEnumCode",
        "${rootProject.projectDir}/src/test/resources/examples/openEnum/api.yaml",
        "com.example.openenum",
        listOf("--http-model-opts", "FAULT_TOLERANT_OPEN_ENUMS")
    )

    val generateAnyAsJsonElementCodeTask = createGenerateCodeTask(
        "generateAnyAsJsonElementCode",
        "${rootProject.projectDir}/src/test/resources/examples/anyAsJsonElement/api.yaml",
        "com.example.jsonelement"
    )

    val generateCompositionRefinementsCodeTask = createGenerateCodeTask(
        "generateCompositionRefinementsCode",
        "${rootProject.projectDir}/src/test/resources/examples/sharedCompositionRefinements/api.yaml",
        "com.example.compositionrefinements",
        listOf("--http-model-opts", "SHARED_COMPOSITION_CONTRACTS")
    )
    val generateCompositionRequestProjectionCodeTask = createGenerateCodeTask(
        "generateCompositionRequestProjectionCode",
        "${rootProject.projectDir}/src/test/resources/examples/sharedCompositionProjections/api.yaml",
        "com.example.compositionrequestprojection",
        listOf("--http-model-opts", "SHARED_COMPOSITION_CONTRACTS", "--http-model-opts", "EXCLUDE_READ_ONLY")
    )
    val generateCompositionResponseProjectionCodeTask = createGenerateCodeTask(
        "generateCompositionResponseProjectionCode",
        "${rootProject.projectDir}/src/test/resources/examples/sharedCompositionProjections/api.yaml",
        "com.example.compositionresponseprojection",
        listOf("--http-model-opts", "SHARED_COMPOSITION_CONTRACTS", "--http-model-opts", "EXCLUDE_WRITE_ONLY")
    )
    val generateCompositionExternalCodeTask = createGenerateCodeTask(
        "generateCompositionExternalCode",
        "${rootProject.projectDir}/src/test/resources/examples/sharedCompositionExternal/api.yaml",
        "com.example.compositionexternal",
        listOf("--http-model-opts", "SHARED_COMPOSITION_CONTRACTS")
    ).apply {
        inputs.files(fileTree("${rootProject.projectDir}/src/test/resources/examples/sharedCompositionExternal") { include("**/*.yaml") })
    }
    val generateCompositionUnionsCodeTask = createGenerateCodeTask(
        "generateCompositionUnionsCode",
        "${rootProject.projectDir}/src/test/resources/examples/sharedCompositionUnions/api.yaml",
        "com.example.compositionunions",
        listOf("--http-model-opts", "SHARED_COMPOSITION_CONTRACTS")
    )
    val generateCompositionCodeTask = createGenerateCodeTask(
        "generateCompositionCode",
        "${rootProject.projectDir}/src/test/resources/examples/sharedCompositionContracts/api.yaml",
        "com.example.composition",
        listOf("--http-model-opts", "SHARED_COMPOSITION_CONTRACTS")
    )
    val generateAdditionalPropertiesCodeTask = createGenerateCodeTask(
        "generateAdditionalPropertiesCode",
        "${rootProject.projectDir}/src/test/resources/examples/additionalProperties/api.yaml",
        "com.example.additionalproperties"
    )
    val generateAdditionalPropertiesPolicyCodeTask = createGenerateCodeTask(
        "generateAdditionalPropertiesPolicyCode",
        "${rootProject.projectDir}/src/test/resources/examples/additionalProperties/api.yaml",
        "com.example.additionalpropertiespolicy",
        listOf("--additional-properties", "UNLESS_EXPLICITLY_DISABLED")
    )
    val generateDiscriminatedOneOfCodeTask = createGenerateCodeTask(
        "generateDiscriminatedOneOfCode",
        "${rootProject.projectDir}/src/test/resources/examples/discriminatedOneOf/api.yaml",
        "com.example.discriminated",
    )
    val generateAllOfParentOrderCodeTask = createGenerateCodeTask(
        "generateAllOfParentOrderCode",
        "${rootProject.projectDir}/src/test/resources/examples/allOfParentOrder/api.yaml",
        "com.example.allofparentorder"
    )

    withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile> {
        compilerOptions {
            optIn.add("kotlinx.serialization.ExperimentalSerializationApi")
            optIn.add("kotlin.time.ExperimentalTime")
            jvmTarget.set(JvmTarget.JVM_17)
        }
        dependsOn(generateCodeTask)
        dependsOn(generatePrimitiveTypesCodeTask)
        dependsOn(generateStringFormatOverrideCodeTask)
        dependsOn(generateOpenEnumCodeTask)
        dependsOn(generateAnyAsJsonElementCodeTask)
        dependsOn(generateCompositionCodeTask)
        dependsOn(generateCompositionUnionsCodeTask)
        dependsOn(generateCompositionExternalCodeTask)
        dependsOn(generateCompositionRefinementsCodeTask)
        dependsOn(generateCompositionRequestProjectionCodeTask)
        dependsOn(generateCompositionResponseProjectionCodeTask)
        dependsOn(generateAdditionalPropertiesCodeTask)
        dependsOn(generateAdditionalPropertiesPolicyCodeTask)
        dependsOn(generateAllOfParentOrderCodeTask)
        dependsOn(generateDiscriminatedOneOfCodeTask)
    }

    withType<Test> {
        useJUnitPlatform()
        jvmArgs = listOf("--add-opens=java.base/java.lang=ALL-UNNAMED", "--add-opens=java.base/java.util=ALL-UNNAMED")
    }
}
