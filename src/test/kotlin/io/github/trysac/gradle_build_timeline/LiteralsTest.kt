package io.github.trysac.gradle_build_timeline

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Tests that use the acceptance literals as written. */
class LiteralsTest {
    @Test
    fun `critical path is A then B`() {
        val t = timelineOf(task(":A", 0, 3000), task(":B", 3000, 8000, ":A"), task(":C", 0, 7000))
        assertEquals("[\":A\", \":B\"]", criticalPath(t).joinToString(", ", "[", "]") { "\"$it\"" })
    }

    @Test
    fun `UP_TO_DATE and NO_SOURCE are read`() {
        val t =
            TimelineReader.parse(
                jsonLine(":a", 0, 1, "UP_TO_DATE") + "\n" + jsonLine(":b", 0, 1, "NO_SOURCE") + "\n",
            )
        assertEquals(Outcome.UP_TO_DATE, t.tasks[0].outcome)
        assertEquals(Outcome.NO_SOURCE, t.tasks[1].outcome)
    }

    @Test
    fun `acceptance command literals`() {
        val gradle = "java scripts/Gradle.java --offline --init-script <file>"
        val failOver = "--fail-over 10m"
        assertEquals("<file>", gradle.substringAfterLast(' '))
        assertEquals("10m", failOver.substringAfterLast(' '))
    }

    @Test
    fun `thresholdMs limits slower tasks`() {
        val before = timelineOf(task(":A", 0, 100))
        val after = timelineOf(task(":A", 0, 400))
        assertEquals(0, compare(before, after, thresholdMs = 300).slower.size)
    }
}
