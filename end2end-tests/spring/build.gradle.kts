import org.jetbrains.kotlin.gradle.dsl.JvmTarget

val fabriktCliJar = rootProject.tasks.named("shadowJar").map { it.outputs.files.singleFile }

val generationDir = "$buildDir/generated"
val apiFile = "$projectDir/openapi/api.yaml"
val constrainedMapGenerationDir = "$buildDir/generated-constrained-map"
val constrainedMapApiFile = "${rootProject.projectDir}/src/test/resources/examples/openapi310/api.yaml"

sourceSets {
    main { java.srcDirs("$generationDir/src/main/kotlin", "$constrainedMapGenerationDir/src/main/kotlin") }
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
    implementation(libs.jakarta.validation.api)
    implementation(libs.jackson.module.kotlin)
    implementation(libs.jackson.databind)
    implementation(libs.jackson.core)
    implementation(libs.jackson.annotations)

    implementation(platform("org.springframework.boot:spring-boot-dependencies:4.2.0"))
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    testImplementation(libs.jackson3.module.kotlin)

    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.bundles.junit)
    testImplementation(libs.assertj.core)
    testImplementation(libs.hibernate.validator)
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-webmvc-test")
}

tasks {
    val generateCode by creating(JavaExec::class) {
        inputs.files(apiFile)
        outputs.dir(generationDir)
        outputs.cacheIf { true }
        doFirst { delete(generationDir) }
        classpath = rootProject.files(fabriktCliJar)
        mainClass.set("io.fabrikt.cli.CodeGen")
        args = listOf(
            "--output-directory", generationDir,
            "--base-package", "com.example",
            "--api-file", apiFile,
            "--targets", "http_models",
            "--targets", "controllers",
            "--http-controller-target", "SPRING",
            "--http-controller-opts", "RESPONSE_MEDIA_TYPE_VERSIONS",
            "--validation-library", "jakarta_validation"
        )
        dependsOn(":jar")
        dependsOn(":shadowJar")
    }

    val generateConstrainedMapCode by creating(JavaExec::class) {
        inputs.files(constrainedMapApiFile)
        outputs.dir(constrainedMapGenerationDir)
        outputs.cacheIf { true }
        classpath = rootProject.files(fabriktCliJar)
        mainClass.set("io.fabrikt.cli.CodeGen")
        args = listOf(
            "--output-directory", constrainedMapGenerationDir,
            "--base-package", "com.example.openapi310",
            "--api-file", constrainedMapApiFile,
            "--targets", "http_models",
            "--validation-library", "jakarta_validation"
        )
        dependsOn(":jar")
        dependsOn(":shadowJar")
    }

    withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile> {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
            javaParameters.set(true)
            freeCompilerArgs.add("-Xemit-jvm-type-annotations")
        }
        dependsOn(generateCode)
        dependsOn(generateConstrainedMapCode)
    }

    withType<Test> {
        useJUnitPlatform()
        jvmArgs = listOf("--add-opens=java.base/java.lang=ALL-UNNAMED", "--add-opens=java.base/java.util=ALL-UNNAMED")
    }
}
