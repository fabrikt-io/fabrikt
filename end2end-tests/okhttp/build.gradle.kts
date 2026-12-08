import org.jetbrains.kotlin.gradle.dsl.JvmTarget

val fabriktCliJar = rootProject.tasks.named("shadowJar").map { it.outputs.files.singleFile }

val fabrikt: Configuration by configurations.creating

val generationDir = "$buildDir/generated"
val apiFile = "${rootProject.projectDir}/src/test/resources/examples/okHttpClient/api.yaml"
val queryGenerationDir = "$buildDir/generated-query"
val queryApiFile = "${rootProject.projectDir}/src/test/resources/examples/queryOperation/api.yaml"

sourceSets {
    main { java.srcDirs("$generationDir/src/main/kotlin", "$queryGenerationDir/src/main/kotlin") }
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
    implementation(platform(libs.jackson3.bom))
    implementation(libs.okhttp)
    implementation(libs.jakarta.validation.api)
    implementation(libs.validation.api)
    implementation(libs.jackson3.module.kotlin)
    implementation(libs.jackson3.databind)

    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.bundles.junit)
    testImplementation(libs.assertj.core)
    testImplementation(libs.bundles.wiremock)
}

tasks {

    val generateCode by creating(JavaExec::class) {
        inputs.files(apiFile)
        outputs.dir(generationDir)
        outputs.cacheIf { true }
        classpath = rootProject.files(fabriktCliJar)
        mainClass.set("io.fabrikt.cli.CodeGen")
        args = listOf(
            "--output-directory", generationDir,
            "--base-package", "com.example",
            "--api-file", apiFile,
            "--targets", "http_models",
            "--targets", "client",
        )
        dependsOn(":jar")
        dependsOn(":shadowJar")
    }

    val generateQueryCode by creating(JavaExec::class) {
        inputs.files(queryApiFile)
        outputs.dir(queryGenerationDir)
        outputs.cacheIf { true }
        classpath = rootProject.files(fabriktCliJar)
        mainClass.set("io.fabrikt.cli.CodeGen")
        args = listOf(
            "--output-directory", queryGenerationDir,
            "--base-package", "com.example.query",
            "--api-file", queryApiFile,
            "--targets", "http_models",
            "--targets", "client",
        )
        dependsOn(":jar")
        dependsOn(":shadowJar")
    }

    withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile> {
        compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
        dependsOn(generateCode)
        dependsOn(generateQueryCode)
    }


    withType<Test> {
        useJUnitPlatform()
        jvmArgs = listOf("--add-opens=java.base/java.lang=ALL-UNNAMED", "--add-opens=java.base/java.util=ALL-UNNAMED")

    }
}
