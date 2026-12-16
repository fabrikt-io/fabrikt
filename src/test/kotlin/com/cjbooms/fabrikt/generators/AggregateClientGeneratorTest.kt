package com.cjbooms.fabrikt.generators

import com.cjbooms.fabrikt.cli.ClientCodeGenOptionType.AGGREGATE_CLIENT
import com.cjbooms.fabrikt.cli.ClientCodeGenOptionType.GROUP_BY_TAG
import com.cjbooms.fabrikt.cli.ClientCodeGenTargetType
import com.cjbooms.fabrikt.cli.CodeGenerationType.CLIENT
import com.cjbooms.fabrikt.cli.CodeGenerator
import com.cjbooms.fabrikt.configurations.Packages
import com.cjbooms.fabrikt.model.Destinations
import com.cjbooms.fabrikt.model.SourceApi
import com.cjbooms.fabrikt.util.GeneratedCodeAsserter.Companion.assertThatGenerated
import com.cjbooms.fabrikt.util.ResourceHelper.readTextResource
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import java.nio.file.Path

class AggregateClientGeneratorTest {
    @TempDir
    lateinit var output: Path

    @AfterEach
    fun resetSettings() {
        MutableSettings.updateSettings()
    }

    @ParameterizedTest
    @EnumSource(ClientCodeGenTargetType::class)
    fun `aggregate adds one file and preserves existing client output`(target: ClientCodeGenTargetType) {
        val plain = generate(target, enabled = false)
        val aggregate = generate(target, enabled = true)

        val path = Destinations.MAIN_KT_SOURCE.resolve("examples/tagGrouping/TagGroupingExampleClient.kt")
        assertThat(aggregate - setOf(path)).isEqualTo(plain)
        assertThatGenerated(aggregate.getValue(path)).isEqualTo(
            "/examples/tagGrouping/aggregate_client/client/${target.name.lowercase()}/TagGroupingExampleClient.kt",
        )
    }

    @ParameterizedTest
    @EnumSource(ClientCodeGenTargetType::class)
    fun `explicit name renames only the aggregate client`(target: ClientCodeGenTargetType) {
        val plain = generate(target, enabled = false)
        val aggregate = generate(target, enabled = true, name = "PetClient")

        val path = Destinations.MAIN_KT_SOURCE.resolve("examples/tagGrouping/PetClient.kt")
        assertThat(aggregate - setOf(path)).isEqualTo(plain)
        assertThat(aggregate.getValue(path)).contains("class PetClient(")
    }

    private fun generate(
        target: ClientCodeGenTargetType,
        enabled: Boolean,
        name: String? = null,
    ): Map<Path, String> {
        MutableSettings.updateSettings(
            genTypes = setOf(CLIENT),
            clientTarget = target,
            clientOptions = if (enabled) setOf(GROUP_BY_TAG, AGGREGATE_CLIENT) else setOf(GROUP_BY_TAG),
            aggregateClientName = name,
        )
        val targetDir = output.resolve(if (enabled) "aggregate" else "plain").toFile()
        val source = SourceApi(readTextResource("/examples/tagGrouping/api.yaml"))
        CodeGenerator(Packages("examples.tagGrouping"), source, Destinations.MAIN_KT_SOURCE, Destinations.MAIN_RESOURCES)
            .generate()
            .forEach { it.writeFileTo(targetDir) }
        return targetDir.walkTopDown().filter { it.isFile }.associate { it.relativeTo(targetDir).toPath() to it.readText() }
    }
}
