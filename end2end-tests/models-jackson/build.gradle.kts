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
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation(platform(libs.jackson.bom))
    implementation(libs.jakarta.validation.api)
    implementation(libs.validation.api)
    implementation(libs.jackson.module.kotlin)
    implementation(libs.jackson.databind)
    implementation(libs.jackson.core)
    implementation(libs.jackson.annotations)
    implementation(libs.jackson.datatype.jsr310)
    implementation(libs.jackson.databind.nullable)

    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.bundles.junit)
    testImplementation(libs.assertj.core)
    testImplementation(libs.hibernate.validator)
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
            "--targets", "http_models",
        ).plus(additionalArgs)
        dependsOn(":jar")
        dependsOn(":shadowJar")
    }

tasks {
    val generateInheritedAdditionalProperties = createGenerateCodeTask(
        "generateInheritedAdditionalProperties",
        "${rootProject.projectDir}/src/test/resources/examples/allOfParentOrder/api.yaml",
        "com.example.inheritedadditionalproperties",
        listOf("--serialization-library", "JACKSON_2")
    )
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
    val generateOneOfMarkerInterfaceCodeTask = createGenerateCodeTask(
        "generateOneOfMarkerInterfaceCode",
        "${rootProject.projectDir}/src/test/resources/examples/discriminatedOneOf/api.yaml",
        "com.example.oneof",
    )
    val generateOpenEnumCodeTask = createGenerateCodeTask(
        "generateOpenEnumCode",
        "${rootProject.projectDir}/src/test/resources/examples/openEnum/api.yaml",
        "com.example.openenum",
        listOf("--http-model-opts", "FAULT_TOLERANT_OPEN_ENUMS")
    )
    val generateCompositionRefinementsCodeTask = createGenerateCodeTask(
        "generateCompositionRefinementsCode",
        "${rootProject.projectDir}/src/test/resources/examples/sharedCompositionRefinements/api.yaml",
        "com.example.compositionrefinements",
        listOf("--http-model-opts", "SHARED_COMPOSITION_CONTRACTS", "--validation-library", "jakarta_validation", "--serialization-library", "jackson")
    )
    val generateCompositionRequestProjectionCodeTask = createGenerateCodeTask(
        "generateCompositionRequestProjectionCode",
        "${rootProject.projectDir}/src/test/resources/examples/sharedCompositionProjections/api.yaml",
        "com.example.compositionrequestprojection",
        listOf("--http-model-opts", "SHARED_COMPOSITION_CONTRACTS", "--validation-library", "jakarta_validation", "--serialization-library", "jackson", "--http-model-opts", "EXCLUDE_READ_ONLY")
    )
    val generateCompositionResponseProjectionCodeTask = createGenerateCodeTask(
        "generateCompositionResponseProjectionCode",
        "${rootProject.projectDir}/src/test/resources/examples/sharedCompositionProjections/api.yaml",
        "com.example.compositionresponseprojection",
        listOf("--http-model-opts", "SHARED_COMPOSITION_CONTRACTS", "--validation-library", "jakarta_validation", "--serialization-library", "jackson", "--http-model-opts", "EXCLUDE_WRITE_ONLY")
    )
    val generateCompositionExternalCodeTask = createGenerateCodeTask(
        "generateCompositionExternalCode",
        "${rootProject.projectDir}/src/test/resources/examples/sharedCompositionExternal/api.yaml",
        "com.example.compositionexternal",
        listOf("--http-model-opts", "SHARED_COMPOSITION_CONTRACTS", "--validation-library", "jakarta_validation", "--serialization-library", "jackson")
    ).apply {
        inputs.files(fileTree("${rootProject.projectDir}/src/test/resources/examples/sharedCompositionExternal") { include("**/*.yaml") })
    }
    val generateCompositionUnionsCodeTask = createGenerateCodeTask(
        "generateCompositionUnionsCode",
        "${rootProject.projectDir}/src/test/resources/examples/sharedCompositionUnions/api.yaml",
        "com.example.compositionunions",
        listOf("--http-model-opts", "SHARED_COMPOSITION_CONTRACTS", "--validation-library", "jakarta_validation", "--serialization-library", "jackson")
    )
    val generateCompositionCodeTask = createGenerateCodeTask(
        "generateCompositionCode",
        "${rootProject.projectDir}/src/test/resources/examples/sharedCompositionContracts/api.yaml",
        "com.example.composition",
        listOf("--http-model-opts", "SHARED_COMPOSITION_CONTRACTS", "--validation-library", "jakarta_validation", "--serialization-library", "jackson")
    )

    val generateValidationCodeTask = createGenerateCodeTask(
        "generateValidationCode",
        "$projectDir/openapi/validation.yaml",
        "com.example.validation",
        listOf("--validation-library", "jakarta_validation")
    )

    val generateValidationStringOverrideCodeTask = createGenerateCodeTask(
        "generateValidationStringOverrideCode",
        "$projectDir/openapi/validation.yaml",
        "com.example.validationstrings",
        listOf(
            "--validation-library", "jakarta_validation",
            "--type-overrides", "UUID_AS_STRING",
            "--type-overrides", "DATETIME_AS_STRING"
        )
    )

    val generateValidationCustomTypeCodeTask = createGenerateCodeTask(
        "generateValidationCustomTypeCode",
        "$projectDir/openapi/validation.yaml",
        "com.example.validationcustomtypes",
        listOf(
            "--validation-library", "jakarta_validation",
            "--custom-type-mapping", "string:iso-4217=java.util.Currency",
            "--custom-type-mapping", "object:mapped-object=com.example.validation.models.MappedObject"
        )
    )

    val generateSchemaTypeMappingCodeTask = createGenerateCodeTask(
        "generateSchemaTypeMappingCode",
        "${rootProject.projectDir}/src/test/resources/examples/customObjectMapping/api.yaml",
        "com.example.schematypemapping",
        listOf(
            "--validation-library", "jakarta_validation",
            "--schema-type-mapping", "Quantity=com.example.schematypemapping.Quantity",
            "--schema-type-mapping", "Sku=com.example.schematypemapping.Sku",
            "--schema-type-mapping", "Labels=com.example.schematypemapping.Labels"
        )
    )

    val generateRedundantHierarchyUnionCodeTask = createGenerateCodeTask(
        "generateRedundantHierarchyUnionCode",
        "${rootProject.projectDir}/src/test/resources/examples/redundantHierarchyUnion/api.yaml",
        "com.example.redundanthierarchyunion",
    )
    val generateRedundantHierarchyUnionContractsCodeTask = createGenerateCodeTask(
        "generateRedundantHierarchyUnionContractsCode",
        "${rootProject.projectDir}/src/test/resources/examples/redundantHierarchyUnion/api.yaml",
        "com.example.redundanthierarchyunion.contracts",
        listOf("--http-model-opts", "SHARED_COMPOSITION_CONTRACTS")
    )
    val generateRedundantHierarchyUnionImplicitCodeTask = createGenerateCodeTask(
        "generateRedundantHierarchyUnionImplicitCode",
        "$projectDir/openapi/redundant_hierarchy_union_implicit.yaml",
        "com.example.redundanthierarchyunion.implicit",
    )
    val generateRedundantHierarchyUnionImplicitContractsCodeTask = createGenerateCodeTask(
        "generateRedundantHierarchyUnionImplicitContractsCode",
        "$projectDir/openapi/redundant_hierarchy_union_implicit.yaml",
        "com.example.redundanthierarchyunion.implicit.contracts",
        listOf("--http-model-opts", "SHARED_COMPOSITION_CONTRACTS")
    )

    val singletonHierarchyTasks = listOf(false, true).map { openParents ->
        val variant = if (openParents) "openparents" else "sealedparents"
        createGenerateCodeTask(
            "generateSingletonHierarchy$variant",
            "${rootProject.projectDir}/src/test/resources/examples/singletonHierarchyUnion/api.yaml",
            "com.example.singleton.$variant",
            if (openParents) listOf("--http-model-opts", "OPEN_CLASSES_FOR_ALL_OF,SHARED_COMPOSITION_CONTRACTS") else emptyList()
        )
    }

    withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile> {
        compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
        // Generated models place cascading `@Valid` on container type arguments (e.g. `List<@Valid Foo>`).
        // Kotlin only emits type-argument annotations into bytecode with this flag, which is required for
        // Hibernate Validator to see the cascade at runtime.
        compilerOptions.freeCompilerArgs.add("-Xemit-jvm-type-annotations")
        dependsOn(generateCodeTask)
        dependsOn(generateInheritedAdditionalProperties)
        dependsOn(singletonHierarchyTasks)
        dependsOn(generatePrimitiveTypesCodeTask)
        dependsOn(generateStringFormatOverrideCodeTask)
        dependsOn(generateOneOfMarkerInterfaceCodeTask)
        dependsOn(generateOpenEnumCodeTask)
        dependsOn(generateCompositionCodeTask)
        dependsOn(generateCompositionUnionsCodeTask)
        dependsOn(generateCompositionExternalCodeTask)
        dependsOn(generateCompositionRefinementsCodeTask)
        dependsOn(generateCompositionRequestProjectionCodeTask)
        dependsOn(generateCompositionResponseProjectionCodeTask)
        dependsOn(generateValidationCodeTask)
        dependsOn(generateValidationStringOverrideCodeTask)
        dependsOn(generateValidationCustomTypeCodeTask)
        dependsOn(generateSchemaTypeMappingCodeTask)
        dependsOn(generateRedundantHierarchyUnionCodeTask)
        dependsOn(generateRedundantHierarchyUnionContractsCodeTask)
        dependsOn(generateRedundantHierarchyUnionImplicitCodeTask)
        dependsOn(generateRedundantHierarchyUnionImplicitContractsCodeTask)
    }

    withType<Test> {
        useJUnitPlatform()
        jvmArgs = listOf("--add-opens=java.base/java.lang=ALL-UNNAMED", "--add-opens=java.base/java.util=ALL-UNNAMED")
    }
}
