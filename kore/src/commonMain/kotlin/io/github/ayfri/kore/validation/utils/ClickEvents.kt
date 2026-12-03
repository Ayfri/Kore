package io.github.ayfri.kore.validation.utils

/*
 * The reader of the `run_command` click events written inside the arguments of a command, and the predicates the resource scanner
 * shares with it. Self-contained: it goes away once the typed click events of the models validate themselves.
 */

/** What ends an unquoted key or value of a compound. */
private const val DELIMITERS = " \"',:=~[]{}"

/** The arguments that hold text components, which hold click events. */
internal val clickParsers = setOf(
	"minecraft:block_state",
	"minecraft:component",
	"minecraft:dialog",
	"minecraft:item_stack",
	"minecraft:nbt_compound_tag",
	"minecraft:nbt_tag",
	"minecraft:style",
)

/** What a player or the server stores in these is data of their own, not references of the pack. */
private val userDataKeys = setOf("components", "custom_data", "tag")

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
internal fun isRunCommand(action: String?, type: String?) = action == "run_command" || type?.removePrefix("minecraft:") == "run_command"

/** Whether the subtree under [key] is user data, which isn't read. */
internal fun isUserData(key: String) = key.removePrefix("minecraft:") in userDataKeys

/**
 * The commands of the `run_command` click events and dialog actions written inline in [text], an argument of the [parser] in SNBT or
 * JSON, without their leading `/`. What only looks like one in the `data` of an entity, like a marker, or in an item component such
 * as `custom_data` is data and isn't read.
 * ```
 * clickCommands("minecraft:component", """{text:"x",click_event:{action:run_command,command:"/function v:a"}}""") // ["function v:a"]
 * clickCommands("minecraft:nbt_compound_tag", """{data:{event:{action:run_command,command:"/function v:a"}}}""") // []
 * ```
 */
internal fun clickCommands(parser: String, text: String): List<String> {
	if (parser !in clickParsers || "run_command" !in text) return emptyList()

	val commands = mutableListOf<String>()
	val frames = mutableListOf<Frame>()
	var index = 0

	while (index < text.length) {
		when (val char = text[index]) {
			'"', '\'' -> {
				val end = closingQuote(text, index) ?: break
				frames.lastOrNull()?.value = unescape(text.substring(index + 1, end))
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
				while (end + 1 < text.length && text[end + 1] !in DELIMITERS) end++
				frames.lastOrNull()?.value = text.substring(index, end + 1)
				index = end
			}
		}

		index++
	}

	return commands
}

private fun closingQuote(text: String, open: Int): Int? {
	var index = open + 1
	while (index < text.length) {
		when (text[index]) {
			'\\' -> index++
			text[open] -> return index
		}
		index++
	}

	return null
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
