package io.github.ayfri.kore.assertions

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import java.io.File

/** One file per process, as Gradle runs the tests of several modules at once. */
private val process = ProcessHandle.current().pid()
private val corpus = System.getenv("KORE_TEST_CORPUS")?.let { File(it).apply { mkdirs() } }

internal actual fun recordCommand(command: String) {
	corpus?.resolve("commands-$process.txt")?.appendText("$command\n")
}

internal actual fun recordResource(path: String, json: String) {
	val line = buildJsonObject {
		put("path", JsonPrimitive(path))
		put("json", JsonPrimitive(json))
	}
	corpus?.resolve("resources-$process.jsonl")?.appendText("$line\n")
}
