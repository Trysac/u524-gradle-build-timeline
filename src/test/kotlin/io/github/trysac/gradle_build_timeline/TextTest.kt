package io.github.trysac.gradle_build_timeline

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Tests of the text helpers. */
class TextTest {
    @Test
    fun `escapes markup characters`() {
        assertEquals("&lt;img&gt; &amp; &quot;x&quot; &#39;y&#39;", escapeHtml("<img> & \"x\" 'y'"))
    }

    @Test
    fun `clips long text`() {
        assertEquals(100, clip("a".repeat(500)).length)
        assertEquals("short", clip("short"))
    }
}
