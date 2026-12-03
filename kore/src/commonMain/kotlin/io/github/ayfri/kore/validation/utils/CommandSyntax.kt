package io.github.ayfri.kore.validation.utils

private const val COMMAND = "a command"
private const val MACRO_START = "\$("

/** How many words an argument holding a macro variable may take: a variable can stand for the 3 coordinates of a position. */
private const val MACRO_WORDS = 3
private const val MAX_EXPECTATIONS = 4

/**
 * Why a command can't be read, at the furthest place any way of reading it reaches.
 *
 * @property column the 1-based column in the command
 * @property expected what could have been there, sorted, [MAX_EXPECTATIONS] at most
 * @property found the word at [column], empty at the end of the command and on an extra space
 * @property hint the [didYouMean] of [found] among the commands and literals that could have been there, empty without any
 * @property isAtEnd whether [column] is right after the command
 * @property isUnknownCommand whether [found] is a word where a command goes that the tree doesn't have: not the end of the line, a
 * space, nor a leading `/` or `//` of the line, which `command-syntax` keeps reporting
 */
internal class SyntaxFailure(
	val column: Int,
	val expected: List<String>,
	val found: String,
	val hint: String,
	val isAtEnd: Boolean,
	val isUnknownCommand: Boolean,
)

/**
 * A word or an argument of a command the tree read.
 *
 * @property parser the Brigadier id of the parser of an argument, `null` for a literal
 * @property props the properties of the parser, e.g. `registry`
 * @property startsCommand whether it is the name of a command, which is the case after an `execute` or a `return` `run` too
 * @property text the word, or what the argument was written as, cut out when asked since few arguments are read
 */
internal class CommandPart(
	val parser: String?,
	val props: Map<String, String>,
	private val source: String,
	private val start: Int,
	private val end: Int,
	val startsCommand: Boolean,
) {
	val text get() = source.substring(start, end)
}

/**
 * Reads commands against a [CommandTree]. It backtracks over every node that may follow, literals and arguments alike, which
 * accepts more than Brigadier does: that one only tries the literal when a word names one.
 *
 * A line is read once, however many times it is written. One that starts with `$` is a macro line: an argument holding a `$(variable)`
 * is accepted whatever it must be, and the line is never reported, only left unread when it can't be walked.
 * ```
 * CommandSyntax(CommandTree.vanilla).parse("kill @s").failure // null
 * CommandSyntax(CommandTree.vanilla).parse("kill @s extra").failure // column 9, expected "the end of the line"
 * ```
 */
internal class CommandSyntax(private val tree: CommandTree) {
	private val lines = HashMap<String, ParsedLine>()
	private val readers = arrayOfNulls<ArgumentParser>(tree.size)

	private fun readerOf(node: Int) = readers[node] ?: argumentParser(tree.parser(node)).also { readers[node] = it }

	/** What [line] says, a command without its leading `/`. */
	fun parse(line: String) = lines.getOrPut(line) { read(line) }

	private fun read(line: String): ParsedLine {
		if (line.isEmpty() || line.startsWith('#')) return ParsedLine.EMPTY

		val isMacro = line.startsWith('$')
		val command = if (isMacro) line.substring(1) else line
		val walk = Walk(command, isMacro, isRecording = false)
		if (walk.matchCommand(0)) return readUses(walk.parts, isMacro, ::parse)

		val failure = if (isMacro) null else Walk(command, isMacro = false, isRecording = true).run {
			matchCommand(0)
			failure()
		}
		return ParsedLine(failure, emptyList(), silencedDeclarations(line))
	}

	/**
	 * Walks one line twice at most: the first time only looks for a way to read it, the second one, for a line that has none, records
	 * what could have been where the furthest try failed.
	 */
	private inner class Walk(private val line: String, private val isMacro: Boolean, private val isRecording: Boolean) {
		private val expected = mutableSetOf<String>()
		/** The node and position pairs that lead nowhere, which keeps the backtracking from reading them again. */
		private var failed: MutableSet<Long>? = null
		private var furthest = 0
		/** The names of the literals among [expected], those of the commands where one is. */
		private val literals = mutableSetOf<String>()
		private val reader = CommandReader(line)

		/** The words and arguments of the way the line was read. */
		val parts = ArrayList<CommandPart>()

		fun failure(): SyntaxFailure {
			val found = line.substring(furthest).substringBefore(' ')
			return SyntaxFailure(
				column = furthest + 1,
				expected = expected.sorted().take(MAX_EXPECTATIONS),
				found = found,
				hint = didYouMean(found, literals),
				isAtEnd = furthest == line.length,
				isUnknownCommand = expected.singleOrNull() == COMMAND && found.isNotEmpty() && !(furthest == 0 && found.startsWith('/')),
			)
		}

		fun matchCommand(start: Int): Boolean {
			val end = line.indexOf(' ', start).takeIf { it >= 0 } ?: line.length
			val command = tree.commands[line.substring(start, end)]
			if (command != null) return matchNode(command, start, startsCommand = true)

			if (fail(start, COMMAND)) literals += tree.commands.keys
			return false
		}

		/** Records that [what] was expected at [position], and returns whether that is the furthest place reached. */
		private fun fail(position: Int, what: String): Boolean {
			if (!isRecording || position < furthest) return false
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
			if (isRecording && fail(position, label(node)) && tree.isLiteral(node)) literals += tree.name(node)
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
				tree.isBeforeCommand(node) -> return matchCommand(end + 1)
				else -> return next.any { matchNode(it, end + 1) }
			}

			return false
		}

		private fun label(node: Int) = if (tree.isLiteral(node)) "`${tree.name(node)}`" else "`<${tree.name(node)}>`"

		/** Keeps [node], read from [start] to [end], when what follows can be read. */
		private fun accept(node: Int, start: Int, end: Int, startsCommand: Boolean): Boolean {
			parts += if (tree.isLiteral(node)) {
				tree.name(node).let { CommandPart(null, emptyMap(), it, 0, it.length, startsCommand) }
			} else {
				CommandPart(tree.parser(node), tree.props(node), line, start, end, startsCommand)
			}

			if (matchAfter(node, end)) return true
			parts.removeAt(parts.lastIndex)
			return false
		}

		private fun matchMacro(node: Int, start: Int, startsCommand: Boolean): Boolean {
			val variable = line.indexOf(MACRO_START, start)
			var end = start

			repeat(MACRO_WORDS) {
				reader.cursor = end
				end = if (reader.skipBalanced { it == ' ' }) reader.cursor else line.length
				if (variable in start until end && accept(node, start, end, startsCommand)) return true
				if (end == line.length) return false
				end++
			}

			return false
		}

		private fun matchNode(node: Int, start: Int, startsCommand: Boolean = false): Boolean {
			val key = node.toLong() * (line.length + 1) + start
			if (failed?.contains(key) == true) return false

			val isExplored: Boolean
			val isMatched: Boolean

			if (tree.isLiteral(node)) {
				val name = tree.name(node)
				val end = start + name.length
				isExplored = line.startsWith(name, start) && (end == line.length || line[end] == ' ')
				isMatched = if (isExplored) accept(node, start, end, startsCommand) else false.also { failNode(start, node) }
			} else {
				reader.cursor = start
				val error = readerOf(node).read(reader, tree.props(node))
				if (error != null) fail(reader.cursor, error)
				isExplored = error == null || isMacro
				isMatched = error == null && accept(node, start, reader.cursor, startsCommand) || isMacro && matchMacro(node, start, startsCommand)
			}

			if (isExplored && !isMatched) (failed ?: HashSet<Long>().also { failed = it }) += key
			return isMatched
		}
	}
}
