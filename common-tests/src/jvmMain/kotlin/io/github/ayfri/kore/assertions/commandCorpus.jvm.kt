package io.github.ayfri.kore.assertions

import java.io.File

private val corpus = System.getenv("KORE_COMMAND_CORPUS")?.let(::File)

internal actual fun recordCommand(command: String) {
	corpus?.appendText("$command\n")
}
