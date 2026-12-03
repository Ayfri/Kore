package io.github.ayfri.kore.utils

/**
 * A line of a function as the game reads it.
 *
 * @property number the 1-based line of the function where it starts
 * @property text the trimmed text, with the lines continuing it joined
 * @property size how many lines of the function it spans
 */
internal class LogicalLine(val number: Int, val text: String, val size: Int)

/**
 * Joins the [lines] the way the game does before it looks for a comment or a macro: each line is trimmed, and while the result
 * ends with `\`, the `\` is dropped and the next line is appended, trimmed.
 * ```
 * logicalLines(listOf("execute as @a \\", "    run say hi")) // line 1, spanning 2 lines: "execute as @a run say hi"
 * ```
 */
internal fun logicalLines(lines: List<String>) = buildList {
	var index = 0

	while (index < lines.size) {
		val start = index
		var text = lines[index++].trim()
		while (text.endsWith('\\')) text = text.dropLast(1) + lines.getOrNull(index++)?.trim().orEmpty()
		add(LogicalLine(start + 1, text, minOf(index, lines.size) - start))
	}
}
