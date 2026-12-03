package io.github.ayfri.kore.validation.utils

private const val COMMAND = "a command"
private const val MAX_EXPECTATIONS = 4

/**
 * Why a command can't be read, at the furthest place any way of reading it reaches.
 *
 * @property column the 1-based column in the command
 * @property expected what could have been there, sorted, [MAX_EXPECTATIONS] at most
 * @property found the word at [column], empty at the end of the command and on an extra space
 * @property hint the [didYouMean] of [found] among the commands and literals that could have been there, empty without any
 * @property isAtEnd whether [column] is right after the command
 */
internal class SyntaxFailure(
	val column: Int,
	val expected: List<String>,
	val found: String,
	val hint: String,
	val isAtEnd: Boolean,
)

/**
 * Reads commands against a [CommandTree]. It backtracks over every node that may follow, literals and arguments alike, which
 * accepts more than Brigadier does: that one only tries the literal when a word names one.
 * ```
 * CommandSyntax(CommandTree.vanilla).parse("kill @s") // null
 * CommandSyntax(CommandTree.vanilla).parse("kill @s extra") // column 9, expected "the end of the line"
 * ```
 */
internal class CommandSyntax(private val tree: CommandTree) {
	/** The first problem of [line], a command without its leading `$` or `/`, or `null` when it can be read. */
	fun parse(line: String): SyntaxFailure? {
		val walk = Walk(line)
		if (walk.matchCommand(CommandTree.ROOT, 0)) return null
		return walk.failure()
	}

	private inner class Walk(private val line: String) {
		private val expected = mutableSetOf<String>()
		/** The node and position pairs that lead nowhere, which keeps the backtracking from reading them again. */
		private val failed = mutableSetOf<Long>()
		private var furthest = 0
		/** The names of the literals among [expected], those of the commands where one is. */
		private val literals = mutableSetOf<String>()
		private val reader = CommandReader(line)

		fun failure(): SyntaxFailure {
			val found = line.substring(furthest).substringBefore(' ')
			return SyntaxFailure(
				column = furthest + 1,
				expected = expected.sorted().take(MAX_EXPECTATIONS),
				found = found,
				hint = didYouMean(found, literals),
				isAtEnd = furthest == line.length,
			)
		}

		fun matchCommand(node: Int, start: Int): Boolean {
			val word = line.substring(start).substringBefore(' ')
			val command = tree.next(node).firstOrNull { tree.name(it) == word }
			if (command != null) return matchNode(command, start)

			if (fail(start, COMMAND)) literals += tree.rootLiterals
			return false
		}

		/** Records that [what] was expected at [position], and returns whether that is the furthest place reached. */
		private fun fail(position: Int, what: String): Boolean {
			if (position < furthest) return false
			if (position > furthest) {
				furthest = position
				expected.clear()
				literals.clear()
			}
			expected += what
			return true
		}

		/** Records that [node] was expected at [position]. */
		private fun failNode(position: Int, node: Int) {
			if (fail(position, label(node)) && tree.isLiteral(node)) literals += tree.name(node)
		}

		/** Matches what follows [node], which was read up to [end]. */
		private fun matchAfter(node: Int, end: Int): Boolean {
			val next = tree.next(node)

			if (end == line.length) {
				if (tree.isExecutable(node)) return true
				if (tree.isBeforeCommand(node)) fail(end, COMMAND) else next.forEach { failNode(end, it) }
				return false
			}

			when {
				line[end] != ' ' -> fail(end, "a space")
				/* The game wants something after a space: only a line continued by an empty one ends with it. */
				end == line.lastIndex -> fail(end, "no trailing space")
				next.isEmpty() -> fail(end + 1, "the end of the line")
				tree.isBeforeCommand(node) -> return matchCommand(node, end + 1)
				else -> return next.any { matchNode(it, end + 1) }
			}

			return false
		}

		private fun label(node: Int) = if (tree.isLiteral(node)) "`${tree.name(node)}`" else "`<${tree.name(node)}>`"

		private fun matchNode(node: Int, start: Int): Boolean {
			val key = node.toLong() * (line.length + 1) + start
			if (key in failed) return false

			val isMatched = if (tree.isLiteral(node)) {
				val end = start + tree.name(node).length
				if (line.startsWith(tree.name(node), start) && (end == line.length || line[end] == ' ')) matchAfter(node, end)
				else false.also { failNode(start, node) }
			} else {
				reader.cursor = start
				val error = argumentParser(tree.parser(node)).read(reader, tree.props(node))
				if (error == null) matchAfter(node, reader.cursor) else false.also { fail(reader.cursor, error) }
			}

			if (!isMatched) failed += key
			return isMatched
		}
	}
}
