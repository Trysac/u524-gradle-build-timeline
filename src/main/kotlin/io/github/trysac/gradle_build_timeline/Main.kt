package io.github.trysac.gradle_build_timeline

import kotlin.system.exitProcess

/** Command line entry point; see [run]. */
public fun main(args: Array<String>) {
    exitProcess(run(args, System.out, System.err))
}
