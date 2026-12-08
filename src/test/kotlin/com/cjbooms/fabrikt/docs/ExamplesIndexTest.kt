package com.cjbooms.fabrikt.docs

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.nio.file.Path
import kotlin.io.path.isDirectory
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readText

class ExamplesIndexTest {
    @Test
    fun `docs examples index lists exactly the fixture directories`() {
        val onDisk =
            Path
                .of("src/test/resources/examples")
                .listDirectoryEntries()
                .filter { it.isDirectory() }
                .map { it.name }
                .toSortedSet()
        val indexed =
            Regex("""\]\(\.\./src/test/resources/examples/([A-Za-z0-9_]+)\)""")
                .findAll(Path.of("docs/examples.md").readText())
                .map { it.groupValues[1] }
                .toList()

        assertThat(indexed).describedAs("duplicate rows in docs/examples.md").doesNotHaveDuplicates()
        assertThat(onDisk - indexed.toSet()).describedAs("fixture directories missing from docs/examples.md").isEmpty()
        assertThat(indexed.toSet() - onDisk).describedAs("docs/examples.md rows without a fixture directory").isEmpty()
    }
}
