package io.github.ayfri.kore.utils

private const val BOLD = "\u001B[1m"
private const val CYAN = "\u001B[36m"
private const val RED = "\u001B[1;31m"
private const val RESET = "\u001B[0m"
private const val YELLOW = "\u001B[1;33m"

private val codeSpan = Regex("`([^`]+)`")
private val leadingTag = Regex("""^\[[^\]]+\]""")

/**
 * Receives every message Kore and its modules log while building, merging or importing a pack. Raise [level] to
 * silence them, or replace [handler] to route them to your own logger, which gets the plain message.
 * ```
 * KoreLogger.level = KoreLogger.Level.WARN // hides progress lines, keeps warnings and errors
 * KoreLogger.handler = { level, message -> logger.atLevel(level.name).log(message) }
 * ```
 */
object KoreLogger {
	enum class Level { INFO, WARN, ERROR, OFF }

	var level = Level.INFO
	var handler: (Level, String) -> Unit = { level, message -> println(highlight(level, message)) }

	fun error(message: String) = log(Level.ERROR, message)
	fun info(message: String) = log(Level.INFO, message)
	fun warn(message: String) = log(Level.WARN, message)

	/**
	 * The terminal form of [message] the default [handler] prints: a red `Error` or yellow `Warning` label, the leading
	 * `[rule]` or `[kore:pass]` tag in bold and each `` `code` `` span in cyan, without its backticks.
	 */
	internal fun highlight(level: Level, message: String): String {
		val label = when (level) {
			Level.ERROR -> "${RED}Error$RESET "
			Level.WARN -> "${YELLOW}Warning$RESET "
			else -> ""
		}
		return label + message.replace(leadingTag) { "$BOLD${it.value}$RESET" }.replace(codeSpan) { "$CYAN${it.groupValues[1]}$RESET" }
	}

	private fun log(level: Level, message: String) {
		if (level >= this.level) handler(level, message)
	}
}
