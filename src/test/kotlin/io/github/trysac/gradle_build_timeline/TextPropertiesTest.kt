package io.github.trysac.gradle_build_timeline

import net.jqwik.api.ForAll
import net.jqwik.api.Property
import org.junit.jupiter.api.Assertions.assertFalse

/** Property tests of the text helpers. */
class TextPropertiesTest {
    @Property
    fun escapedTextHasNoMarkup(
        @ForAll text: String,
    ) {
        val escaped = escapeHtml(text)
        assertFalse(escaped.any { it == '<' || it == '>' || it == '"' || it == '\'' })
    }
}
