package io.github.ayfri.kore.validation.utils

import io.github.ayfri.kore.generated.GeneratedCommandTree

/**
 * The Brigadier command tree of the game, a node being its index and [ROOT] the root.
 *
 * [parts] is the encoding `generation/` writes, split anywhere, and [parserIds] the parsers its records point to:
 * ```
 * CommandTree.vanilla.commands.keys // ["advancement", "attribute", ...]
 * ```
 */
internal class CommandTree(parserIds: List<String>, parts: Array<String>) {
	private val children: Array<IntArray>
	private val executable: BooleanArray
	private val literals: BooleanArray
	private val names: Array<String>
	private val parsers: Array<String?>
	private val props: Array<Map<String, String>>
	private val redirects: IntArray

	/** The number of nodes. */
	val size: Int

	init {
		val records = parts.joinToString("").split('|').map { it.split(';') }
		children = Array(records.size) { records[it][4].let { field -> if (field == "-") IntArray(0) else field.split(',').map(String::toInt).toIntArray() } }
		executable = BooleanArray(records.size) { records[it][0].endsWith('x') }
		literals = BooleanArray(records.size) { records[it][0].startsWith('L') }
		names = Array(records.size) { records[it][1] }
		parsers = Array(records.size) { records[it][2].toIntOrNull()?.let(parserIds::get) }
		props = Array(records.size) { index ->
			records[index][3].takeIf { it != "-" }?.split('&')?.associate { it.substringBefore('=') to it.substringAfter('=') }.orEmpty()
		}
		redirects = IntArray(records.size) { records[it][5].toIntOrNull() ?: -1 }
		size = records.size
	}

	/** The commands by name. */
	val commands by lazy { children[ROOT].associateBy { names[it] } }

	/** Whether what follows [node] is a whole command: at the root, and after `execute run` and `return run`. */
	fun isBeforeCommand(node: Int) = node == ROOT || redirects[node] == ROOT

	/** Whether a command may end on [node]. */
	fun isExecutable(node: Int) = executable[node]

	fun isLiteral(node: Int) = literals[node]

	fun name(node: Int) = names[node]

	/** The nodes that may follow [node], those of its target for a redirect. */
	fun next(node: Int): IntArray = if (redirects[node] >= 0) next(redirects[node]) else children[node]

	/** The Brigadier id of the parser of the argument [node], e.g. `minecraft:entity`. */
	fun parser(node: Int) = parsers[node]!!

	/** The properties of the parser of [node], e.g. `min` and `max`. */
	fun props(node: Int) = props[node]

	companion object {
		const val ROOT = 0

		val vanilla by lazy { CommandTree(GeneratedCommandTree.PARSERS, GeneratedCommandTree.PARTS) }
	}
}
