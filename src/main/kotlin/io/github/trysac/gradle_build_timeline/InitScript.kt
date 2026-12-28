package io.github.trysac.gradle_build_timeline

private const val RESOURCE = "/build-timeline.init.gradle"

private val scriptText: String =
    (
        object {}.javaClass.getResourceAsStream(RESOURCE)
            ?: throw TimelineException("io_error", "resource $RESOURCE is missing")
    ).use { it.readBytes().decodeToString() }

/** Text of the Gradle init script `build-timeline.init.gradle` that records the timeline. */
public fun initScript(): String = scriptText
