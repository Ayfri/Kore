package io.github.ayfri.kore.validation.utils

/** Whether this character can be part of an unquoted Brigadier string. */
internal fun Char.isUnquotedChar() = this in '0'..'9' || this in 'A'..'Z' || this in 'a'..'z' || this in "_.+-"

/** A cursor over a command, reading it like Brigadier's `StringReader`. */
internal class CommandReader(val string: String) {
	var cursor = 0

	fun canRead() = cursor < string.length

	fun isAt(char: Char) = canRead() && string[cursor] == char

	fun isAtQuote() = isAt('"') || isAt('\'')

	fun peek() = string[cursor]

	fun read() = string[cursor++]

	/** The characters a number is made of, the game parsing them afterwards: `1e5` stops at `e`. */
	fun readNumber() = readWhile { it in '0'..'9' || it == '.' || it == '-' }

	/**
	 * Reads a quoted string, the cursor being on its opening quote, and returns its content. Only the quote and `\` can be escaped.
	 * Returns `null` with the cursor on what is wrong for another escape or a missing closing quote.
	 */
	fun readQuotedString(): String? {
		val quote = read()
		val result = StringBuilder()

		while (canRead()) {
			var char = read()
			if (char == quote) return result.toString()
			if (char == '\\') {
				if (!isAt(quote) && !isAt('\\')) return null
				char = read()
			}
			result.append(char)
		}

		return null
	}

	/** A quoted string when it starts with a quote, else an unquoted one. `null` for a quoted string that can't be read. */
	fun readString() = if (isAtQuote()) readQuotedString() else readUnquotedString()

	fun readUnquotedString() = readWhile { it.isUnquotedChar() }

	fun readUntilSpace() = readWhile { it != ' ' }

	inline fun readWhile(predicate: (Char) -> Boolean): String {
		val start = cursor
		while (canRead() && predicate(peek())) cursor++
		return string.substring(start, cursor)
	}

	fun skip() {
		cursor++
	}

	/**
	 * Moves to the first character matching [isEnd] outside quotes and brackets, or to the end. Returns `false` on a closing bracket
	 * that matches nothing, and at the end of a line leaving a bracket or a quote open. Parentheses are brackets when
	 * [countsParentheses] is set: SNBT pairs them around the spaces of `bool( 1 )`, while an NBT path takes a lone one in a key.
	 * ```
	 * CommandReader("{text:'a b'} next").skipBalanced { it == ' ' } // true, the cursor being on the space before `next`
	 * ```
	 */
	fun skipBalanced(countsParentheses: Boolean = true, isEnd: (Char) -> Boolean): Boolean {
		val closers = mutableListOf<Char>()

		while (canRead()) {
			if (closers.isEmpty() && isEnd(peek())) return true
			when (val char = read()) {
				'"', '\'' -> if (!skipQuoted(char)) return false
				'(' -> if (countsParentheses) closers += ')'
				'[' -> closers += ']'
				'{' -> closers += '}'
				')' -> if (countsParentheses && closers.removeLastOrNull() != char) return false
				']', '}' -> if (closers.removeLastOrNull() != char) return false
			}
		}

		return closers.isEmpty()
	}

	fun skipWhitespace() {
		readWhile { it.isWhitespace() }
	}

	/** Moves past the closing [quote] of a string whose opening one was just read, returns `false` when it never closes. */
	fun skipQuoted(quote: Char): Boolean {
		while (canRead()) {
			when (read()) {
				'\\' -> cursor++
				quote -> return true
			}
		}

		return false
	}
}
