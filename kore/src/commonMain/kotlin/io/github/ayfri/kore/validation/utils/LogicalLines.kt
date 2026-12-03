package io.github.ayfri.kore.validation.utils

/**
 * A line of a function as the game reads it.
 *
 * @property number the 1-based line of the function where it starts
 * @property text the trimmed text, with the lines continuing it joined
 */
internal class LogicalLine(val number: Int, val text: String)

/**
 * Joins the [lines] the way the game does before it looks for a comment or a macro: each line is trimmed, and while the result
 * ends with `\`, the `\` is dropped and the next line is appended, trimmed.
 * ```
 * logicalLines(listOf("execute as @a \\", "    run say hi")) // line 1: "execute as @a run say hi"
 * ```
 */
internal fun logicalLines(lines: List<String>) = buildList {
	var index = 0

	while (index < lines.size) {
		val number = index + 1
		var text = lines[index++].trim()
		while (text.endsWith('\\')) text = text.dropLast(1) + lines.getOrNull(index++)?.trim().orEmpty()
		add(LogicalLine(number, text))
	}
}
