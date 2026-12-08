import org.jetbrains.kotlin.gradle.dsl.JvmTarget

val fabriktCliJar = rootProject.tasks.named("shadowJar").map { it.outputs.files.singleFile }

val fabrikt: Configuration by configurations.creating

val generationDir = "$buildDir/generated"
val apiFile = "${rootProject.projectDir}/src/test/resources/examples/okHttpClient/api.yaml"
val uriBuilderFactoryGenerationDir = "$buildDir/generated-uri-builder-factory"
val uriBuilderFactoryApiFile = "${rootProject.projectDir}/src/test/resources/examples/springHttpInterfaceClient/api.yaml"

sourceSets {
    main { java.srcDirs("$generationDir/src/main/kotlin", "$uriBuilderFactoryGenerationDir/src/main/kotlin") }
    test { java.srcDirs("$generationDir/src/test/kotlin") }
}

plugins {
    kotlin("jvm")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation(platform(libs.jackson.bom))
    implementation(libs.okhttp)
    implementation(libs.spring.boot.starter.web)
    implementation(libs.jakarta.validation.api)
    implementation(libs.validation.api)
    implementation(libs.jackson.module.kotlin)
    implementation(libs.jackson.databind)
    implementation(libs.jackson.core)
    implementation(libs.jackson.annotations)

    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.bundles.junit)
    testImplementation(libs.assertj.core)
    testImplementation(libs.bundles.wiremock)
}

fun generateClient(name: String, spec: String, output: String, basePackage: String, options: List<String> = emptyList()) =
    tasks.register<JavaExec>(name) {
        inputs.files(spec)
        outputs.dir(output)
        outputs.cacheIf { true }
        classpath = rootProject.files(fabriktCliJar)
        mainClass.set("io.fabrikt.cli.CodeGen")
        args = listOf(
            "--output-directory", output,
            "--base-package", basePackage,
            "--api-file", spec,
            "--targets", "http_models",
            "--targets", "client",
            "--http-client-target", "SPRING_HTTP_INTERFACE",
        ) + options
        dependsOn(":jar")
        dependsOn(":shadowJar")
    }

tasks {
    val generateCode = generateClient("generateCode", apiFile, generationDir, "com.example")
    val generateUriBuilderFactoryCode = generateClient(
        "generateUriBuilderFactoryCode",
        uriBuilderFactoryApiFile,
        uriBuilderFactoryGenerationDir,
        "com.example.uribuilderfactory",
        listOf("--serialization-library", "JACKSON_2", "--http-client-opts", "SPRING_URI_BUILDER_FACTORY")
    )

    withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile> {
        compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
        dependsOn(generateCode, generateUriBuilderFactoryCode)
    }


    withType<Test> {
        useJUnitPlatform()
        jvmArgs = listOf("--add-opens=java.base/java.lang=ALL-UNNAMED", "--add-opens=java.base/java.util=ALL-UNNAMED")
    }
}
