package io.github.ayfri.kore.optimization.utils

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.functions.generatedFunctionName
import io.github.ayfri.kore.optimization.PassResult
import io.github.ayfri.kore.utils.LogicalLine
import io.github.ayfri.kore.utils.logicalLines

/** Where an inline argument sits in a line: [range] is the text a pass replaces, [key] identifies what it stands for. */
internal class InlineSpan(val key: String, val range: IntRange)

/**
 * The lines of this function as the passes read them: a line on its own as it is written, the lines of a command continued with
 * `\` joined into the one the game runs.
 */
internal fun Function.gameLines() = logicalLines(lines).map { if (it.size == 1) LogicalLine(it.number, lines[it.number - 1], 1) else it }

/**
 * Replaces each of the [gameLines] for which [rewrite] returns a text, a continued command becoming a single line.
 * Returns how many were replaced.
 */
internal fun Function.rewriteGameLines(rewrite: (String) -> String?): Int {
	var changes = 0

	/* Backwards, so joining the lines of a command keeps the numbers of the ones above it. */
	gameLines().asReversed().forEach { line ->
		val rewritten = rewrite(line.text) ?: return@forEach
		val replaced = lines.subList(line.number - 1, line.number - 1 + line.size)
		replaced.clear()
		replaced += rewritten
		changes++
	}

	return changes
}

/** Applies [rewrite] to every command of every function, keeping it as written when it returns `null`. */
internal fun DataPack.rewriteLines(rewrite: (String) -> String?, summary: (Int) -> String): PassResult {
	val changes = (functions + generatedFunctions).sumOf { it.rewriteGameLines(rewrite) }
	return if (changes == 0) PassResult.NONE else PassResult(changes, summary(changes))
}

/**
 * Replaces the inline arguments found by [locate] that appear in at least [minUses] lines of the pack with the ID of a
 * file made by [create], which receives the span key and a content-based file name (`<generated functions folder>/<prefix>_<hash>`)
 * and returns the ID, or `null` to leave that argument inline. A name already taken by another key is left inline too.
 */
internal fun DataPack.hoistRepeated(
	prefix: String,
	minUses: Int,
	locate: (String) -> List<InlineSpan>,
	create: (key: String, fileName: String) -> String?,
	summary: (files: Int, lines: Int) -> String,
): PassResult {
	val uses = LinkedHashMap<String, Int>()
	(functions + generatedFunctions).forEach { function ->
		function.gameLines().forEach { line -> locate(line.text).forEach { uses[it.key] = (uses[it.key] ?: 0) + 1 } }
	}

	val claimed = HashMap<String, String>()
	val ids = HashMap<String, String>()
	uses.forEach { (key, count) ->
		if (count < minUses) return@forEach
		val fileName = "${configuration.generatedFunctionsFolder}/${generatedFunctionName(prefix, listOf(key))}"
		if (claimed.getOrPut(fileName) { key } != key) return@forEach
		create(key, fileName)?.let { ids[key] = it }
	}

	if (ids.isEmpty()) return PassResult.NONE
	return rewriteLines({ line ->
		val spans = locate(line).filter { it.key in ids }
		if (spans.isEmpty()) return@rewriteLines null
		spans.sortedByDescending { it.range.first }.fold(line) { text, span -> text.replaceRange(span.range, ids.getValue(span.key)) }
	}) { summary(ids.size, it) }
}
