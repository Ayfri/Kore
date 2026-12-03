package io.github.ayfri.kore.validation

import io.github.ayfri.kore.validation.checks.CommandSyntaxCheck
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import kotlinx.io.files.Path
import java.io.File

private val corpusFile = System.getenv("KORE_COMMAND_CORPUS")
private val corpusPacks = System.getenv("KORE_CORPUS_PACKS")

private fun Validation.useCommandSyntaxOnly() {
	checks.clear()
	this += CommandSyntaxCheck
}

/** Prints every diagnostic, and fails on the errors. */
private fun report(diagnostics: List<Pair<String, Diagnostic>>) {
	diagnostics.forEach { (description, _) -> println(description) }
	diagnostics.filter { it.second.severity == Severity.ERROR }.map { it.first }.shouldBeEmpty()
}

/**
 * Runs [CommandSyntaxCheck] over commands the game is expected to read: `KORE_COMMAND_CORPUS` is a file of one command per line,
 * `KORE_CORPUS_PACKS` the folders of datapacks separated by `;`. Gradle doesn't watch them, so run the task with `--rerun`.
 */
class CommandSyntaxCorpusTests : FunSpec({
	test("the commands of the corpus file are read").config(enabled = corpusFile != null) {
		val commands = File(corpusFile!!).readLines()
		val files = mapOf("data/corpus/function/commands.mcfunction" to commands.joinToString("\n"))

		report(Validation.validateExternalPack(files) { useCommandSyntaxOnly() }.map { diagnostic ->
			val line = diagnostic.location.line!!
			"$corpusFile:$line: ${diagnostic.message}\n\t${commands[line - 1]}" to diagnostic
		})
	}

	test("the commands of the corpus packs are read").config(enabled = corpusPacks != null) {
		report(corpusPacks!!.split(';').filter(String::isNotBlank).flatMap { folder ->
			Validation.validateExternalPack(Path(folder)) { useCommandSyntaxOnly() }.map { "$folder: $it" to it }
		})
	}
})
