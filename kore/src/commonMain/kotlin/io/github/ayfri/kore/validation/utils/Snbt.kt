package io.github.ayfri.kore.validation.utils

/** What ends an unquoted key or value of a compound. */
private const val DELIMITERS = " \"',:=~[]{}"

/**
 * A compound written in SNBT or JSON.
 *
 * @property keys every key of the compound
 * @property path the keys leading to it from the top of the text, list indices left out
 * @property values the keys whose value is a string or a word, with that value
 */
internal class SnbtCompound(val keys: Set<String>, val path: List<String>, val values: Map<String, String>)

private class Frame(val path: List<String>, val isCompound: Boolean) {
	var key: String? = null
	val keys = mutableSetOf<String>()
	var value: String? = null
	val values = mutableMapOf<String, String>()

	fun endEntry() {
		val key = key ?: return
		value?.let { values[key] = it }
		this.key = null
		value = null
	}
}

/**
 * The compounds of [text], an argument written in SNBT or JSON, in the order they close. A lenient reader: it never fails, and an
 * unquoted id such as `minecraft:stone` also leaves `minecraft` among the keys.
 * ```
 * snbtCompounds("""{a:{b:"x"}}""") // [{b} at [a] with b="x", {a} at []]
 * ```
 */
internal fun snbtCompounds(text: String): List<SnbtCompound> {
	val compounds = mutableListOf<SnbtCompound>()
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
				frames += Frame(parent?.let { it.path + listOfNotNull(it.key) }.orEmpty(), char == '{')
			}

			'}', ']' -> {
				val frame = frames.removeLastOrNull()
				frame?.endEntry()
				if (frame != null && frame.isCompound) compounds += SnbtCompound(frame.keys, frame.path, frame.values)
			}

			/* `=` and `~` follow the key of an item component, `[minecraft:custom_data={...}]`, whose last `:` leaves `custom_data`. */
			':', '=', '~' -> frames.lastOrNull()?.let {
				it.key = it.value
				it.value?.let(it.keys::add)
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

	return compounds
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
