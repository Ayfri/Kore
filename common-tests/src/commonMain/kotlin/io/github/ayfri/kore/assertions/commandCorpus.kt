package io.github.ayfri.kore.assertions

/** Appends [command] to the file named by `KORE_COMMAND_CORPUS`, which `CommandSyntaxCorpusTests` reads. Only the JVM writes it. */
internal expect fun recordCommand(command: String)
