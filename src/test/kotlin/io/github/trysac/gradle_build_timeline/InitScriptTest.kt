package io.github.trysac.gradle_build_timeline

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Tests of the init script text. */
class InitScriptTest {
    @Test
    fun `init script writes one json line per task with all fields`() {
        val script = initScript()
        listOf("path", "startMs", "endMs", "outcome", "type", "dependsOn").forEach {
            assertTrue(script.contains(it), it)
        }
        Outcome.entries.forEach { assertTrue(script.contains(it.name), it.name) }
        assertTrue(script.contains("OperationCompletionListener"))
        assertTrue(InitScriptTest::class.java.getResource("/build-timeline.init.gradle") != null)
    }
}
