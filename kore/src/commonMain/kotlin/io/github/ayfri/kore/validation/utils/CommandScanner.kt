package io.github.ayfri.kore.validation.utils

import io.github.ayfri.kore.validation.ResourceKinds
import io.github.ayfri.kore.validation.ValidatedFunction

/**
 * A command of [function] calling a function or using a resource.
 *
 * @property arguments the literal compound passed to a function call, `null` when there is none or the arguments come from data
 * @property id the id called or used, without the `#` of a tag
 * @property kind the data folder of [id], as [io.github.ayfri.kore.validation.PackIndex.isDefined] takes it
 * @property line the 1-based line in [function] where the command starts
 */
internal class LineReference(val arguments: String?, val function: ValidatedFunction, val id: String, val kind: String, val line: Int)

/** Finds the ids the commands of a function call or use, from the command text alone. */
internal object CommandScanner {
	private val idPattern = Regex("[a-z0-9_.-]+:[a-z0-9_./-]+")
	private val mentions = listOf("function", "item modify", "loot ", "predicate")

	private data class Reference(val arguments: String?, val id: String, val kind: String)

	/**
	 * Splits [line] on the spaces outside quotes, brackets and braces, with the quote and escape rules of the selector scanner.
	 * Returns `null` when the line is unbalanced.
	 */
	fun tokens(line: String): List<String>? {
		val tokens = mutableListOf<String>()
		var depth = 0
		var start = 0
		var quote: Char? = null
		var escaped = false

		line.forEachIndexed { index, char ->
			when {
				escaped -> escaped = false
				char == '\\' && quote != null -> escaped = true
				quote != null -> if (char == quote) quote = null
				char == '"' || char == '\'' -> quote = char
				char == '[' || char == '{' -> depth++
				char == ']' || char == '}' -> depth--
				char == ' ' && depth == 0 -> {
					if (index > start) tokens += line.substring(start, index)
					start = index + 1
				}
			}

			if (depth < 0) return null
		}

		if (depth != 0 || quote != null) return null
		if (start < line.length) tokens += line.substring(start)
		return tokens
	}

	/** The function calls and resource uses of [function]: `function`, `schedule function`, `return run`, `execute` and its `run`, `loot` and `item modify`. */
	fun references(function: ValidatedFunction) = function.logicalLines.flatMap { logical ->
		val line = logical.text.removePrefix("$")
		if (line.isEmpty() || line.startsWith('#') || mentions.none { it in line }) return@flatMap emptyList<LineReference>()

		scan(tokens(line).orEmpty()).distinct().map { LineReference(it.arguments, function, it.id, it.kind, logical.number) }
	}

	private fun reference(kind: String, token: String?, arguments: String? = null): Reference? {
		val id = token?.removePrefix("#")?.takeIf { idPattern.matches(it) } ?: return null
		val isTag = token.startsWith('#')
		return when {
			kind == ResourceKinds.FUNCTION && isTag -> Reference(arguments, id, ResourceKinds.FUNCTION_TAG)
			isTag -> null
			else -> Reference(arguments, id, kind)
		}
	}

	private fun scan(tokens: List<String>): List<Reference> = when (tokens.firstOrNull()) {
		"execute" -> scanExecute(tokens)
		"function" -> listOfNotNull(reference(ResourceKinds.FUNCTION, tokens.getOrNull(1), tokens.getOrNull(2)?.takeIf { it.startsWith('{') }))
		"item" -> if (tokens.getOrNull(1) == "modify") listOfNotNull(reference(ResourceKinds.ITEM_MODIFIER, tokens.last())) else emptyList()
		"loot" -> tokens.indices.drop(1).filter { tokens[it] == "loot" || tokens[it] == "fish" }
			.mapNotNull { reference(ResourceKinds.LOOT_TABLE, tokens.getOrNull(it + 1)) }

		"return" -> if (tokens.getOrNull(1) == "run") scan(tokens.drop(2)) else emptyList()
		"schedule" -> if (tokens.getOrNull(1) == "function") listOfNotNull(reference(ResourceKinds.FUNCTION, tokens.getOrNull(2))) else emptyList()
		else -> emptyList()
	}

	/** Every `run` is followed, not only the first: an objective named `run` in a condition would hide the real one. */
	private fun scanExecute(tokens: List<String>) = tokens.indices.drop(1).flatMap { index ->
		val isCondition = tokens[index] == "if" || tokens[index] == "unless"
		when {
			isCondition && tokens.getOrNull(index + 1) == "function" -> listOfNotNull(reference(ResourceKinds.FUNCTION, tokens.getOrNull(index + 2)))
			isCondition && tokens.getOrNull(index + 1) == "predicate" -> listOfNotNull(reference(ResourceKinds.PREDICATE, tokens.getOrNull(index + 2)))
			tokens[index] == "run" -> scan(tokens.drop(index + 1))
			else -> emptyList()
		}
	}
}
