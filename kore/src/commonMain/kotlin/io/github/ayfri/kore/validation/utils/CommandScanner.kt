package io.github.ayfri.kore.validation.utils

import io.github.ayfri.kore.validation.ResourceKinds
import io.github.ayfri.kore.validation.ValidatedFunction

/**
 * A command of [function] calling a function or using a resource.
 *
 * @property arguments the literal compound passed to a function call, `null` when there is none, the arguments come from data or
 * the call is inside a `run_command` action
 * @property id the id called or used, without the `#` of a tag
 * @property kind the data folder of [id], as [io.github.ayfri.kore.validation.PackIndex.isDefined] takes it
 * @property line the 1-based line in [function] where the command starts
 */
internal class LineReference(val arguments: String?, val function: ValidatedFunction, val id: String, val kind: String, val line: Int)

/** Finds the ids commands call or use, from the command text alone. */
internal object CommandScanner {
	/** What ends an unquoted key or value of a compound. */
	private const val DELIMITERS = " \"',:=~[]{}"

	val idPattern = Regex("[a-z0-9_.-]+:[a-z0-9_./-]+")
	private val mentions = listOf("function", "item modify", "loot ", "predicate", "run_command")

	/** The commands taking a free text, in which a `run` followed by a command is only a word of the message. */
	private val messageCommands = setOf("me", "msg", "say", "teammsg", "tell", "tm", "w")

	/** The commands [commandTokens] looks for after a `run`. */
	private val runTargets = setOf("bossbar", "execute", "return", "scoreboard", "team", "trigger")

	/** What a player or the server stores in these is data of their own, not references of the pack. */
	private val userDataKeys = setOf("components", "custom_data", "tag")

	data class Reference(val arguments: String?, val id: String, val kind: String)

	private class Frame(val isUserData: Boolean) {
		var key: String? = null
		var value: String? = null
		val values = mutableMapOf<String, String>()

		fun endEntry() {
			val key = key ?: return
			value?.let { values[key] = it }
			this.key = null
			value = null
		}
	}

	/** Whether an object with these `action` and `type` fields is a `run_command` click event or dialog action. */
	fun isRunCommand(action: String?, type: String?) = action == "run_command" || type?.removePrefix("minecraft:") == "run_command"

	/** Whether the subtree under [key] is user data, which isn't read. */
	fun isUserData(key: String) = key.removePrefix("minecraft:") in userDataKeys

	/**
	 * The commands of the `run_command` click events and dialog actions written inline in [line], in SNBT or JSON, without their
	 * leading `/`. What only looks like one in a storage or in the `data` of an entity, like a marker, is data and isn't read.
	 * ```
	 * textCommands("""tellraw @a {text:"x",click_event:{action:run_command,command:"/function v:a"}}""") // ["function v:a"]
	 * textCommands("""data merge storage v:s {event:{action:run_command,command:"/function v:a"}}""") // []
	 * ```
	 */
	fun textCommands(line: String): List<String> {
		if ("run_command" !in line || writesData(line)) return emptyList()

		val commands = mutableListOf<String>()
		val frames = mutableListOf<Frame>()
		var index = 0

		while (index < line.length) {
			when (val char = line[index]) {
				'"', '\'' -> {
					val end = closingQuote(line, index) ?: break
					frames.lastOrNull()?.value = unescape(line.substring(index + 1, end))
					index = end
				}

				'{', '[' -> {
					val parent = frames.lastOrNull()
					frames += Frame(parent != null && (parent.isUserData || parent.key?.let { it == "data" || isUserData(it) } == true))
				}

				'}', ']' -> {
					val frame = frames.removeLastOrNull()
					frame?.endEntry()
					if (char == '}' && frame != null && !frame.isUserData && isRunCommand(frame.values["action"], frame.values["type"])) {
						frame.values["command"]?.let { commands += it.removePrefix("/") }
					}
				}

				/* `=` and `~` follow the key of an item component, `[minecraft:custom_data={...}]`, whose last `:` leaves `custom_data`. */
				':', '=', '~' -> frames.lastOrNull()?.let {
					it.key = it.value
					it.value = null
				}

				',' -> frames.lastOrNull()?.endEntry()
				' ' -> {}
				else -> {
					var end = index
					while (end + 1 < line.length && line[end + 1] !in DELIMITERS) end++
					frames.lastOrNull()?.value = line.substring(index, end + 1)
					index = end
				}
			}

			index++
		}

		return commands
	}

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

	/**
	 * Splits [tokens] into the command and what follows the `run` of an `execute` or of a `return`, for the commands of
	 * [runTargets]. Any other command stays with its `execute`, and the text after the `run` of a message command is dropped.
	 * An objective or a target named `run` isn't taken for the keyword, no command name following it.
	 * ```
	 * commandTokens(listOf("execute", "as", "@a", "run", "team", "leave", "@s")) // [[execute, as, @a], [team, leave, @s]]
	 * ```
	 */
	fun commandTokens(tokens: List<String>): List<List<String>> {
		if (tokens.firstOrNull() != "execute" && tokens.firstOrNull() != "return") return listOf(tokens)

		for (index in 1 until tokens.lastIndex) {
			if (tokens[index] != "run") continue
			val next = tokens[index + 1]
			if (next in runTargets) return listOf(tokens.take(index)) + commandTokens(tokens.drop(index + 1))
			if (next in messageCommands) return listOf(tokens.take(index))
		}

		return listOf(tokens)
	}

	/**
	 * The function calls and resource uses of [command]: `function`, `schedule function`, `return run`, `execute` and its `run`,
	 * `loot`, `item modify`, and the same in the commands of its [textCommands].
	 */
	fun references(command: String): List<Reference> {
		val line = command.removePrefix("$")
		if (line.isEmpty() || line.startsWith('#') || mentions.none { it in line }) return emptyList()

		return scan(tokens(line).orEmpty()) + textCommands(line).flatMap { nested -> references(nested).map { it.copy(arguments = null) } }
	}

	/** The [references] of every command of [function]. */
	fun references(function: ValidatedFunction) = function.logicalLines.flatMap { logical ->
		references(logical.text).distinct().map { LineReference(it.arguments, function, it.id, it.kind, logical.number) }
	}

	private fun closingQuote(line: String, open: Int): Int? {
		var index = open + 1
		while (index < line.length) {
			when (line[index]) {
				'\\' -> index++
				line[open] -> return index
			}
			index++
		}

		return null
	}

	/** Whether [line] runs a `data merge` or `data modify` writing in a storage, or a `data modify` writing in the `data` of an entity. */
	private fun writesData(line: String): Boolean {
		val tokens = tokens(line.removePrefix("$")) ?: return false

		return tokens.indices.any {
			if (tokens[it] != "data" || (it > 0 && tokens[it - 1] != "run")) return@any false
			val action = tokens.getOrNull(it + 1)
			val path = tokens.getOrNull(it + 4)
			when (tokens.getOrNull(it + 2)) {
				"entity" -> action == "modify" && (path == "data" || path?.startsWith("data.") == true)
				"storage" -> action == "merge" || action == "modify"
				else -> false
			}
		}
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

	/** The text of a quoted string, `null` for an escape such as `\n` or `A` that this doesn't decode. */
	private fun unescape(text: String): String? {
		if ('\\' !in text) return text

		val result = StringBuilder()
		var index = 0
		while (index < text.length) {
			var char = text[index++]
			if (char == '\\') {
				char = text.getOrNull(index++)?.takeIf { it in "\\\"'/" } ?: return null
			}
			result.append(char)
		}

		return result.toString()
	}
}
