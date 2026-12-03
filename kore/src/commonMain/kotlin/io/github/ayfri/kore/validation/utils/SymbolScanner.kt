package io.github.ayfri.kore.validation.utils

import io.github.ayfri.kore.optimization.utils.Selectors

internal enum class SymbolKind { BOSSBAR, OBJECTIVE, TEAM }

/**
 * A scoreboard objective, a team or a bossbar a command creates or uses.
 *
 * @property name the name, a bossbar id with its namespace, `null` for a declaration whose name comes from a macro variable
 */
internal data class Symbol(val kind: SymbolKind, val name: String?, val isDeclaration: Boolean)

/** Finds the objectives, teams and bossbars of commands, only at the positions of a command that can't be anything else. */
internal object SymbolScanner {
	private val bossbarPattern = Regex("([a-z0-9_.-]+:)?[a-z0-9_./-]+")
	private val comparisons = setOf("<", "<=", "=", ">", ">=")
	private val mentions = listOf("@", "bossbar", "score", "team", "trigger")

	/** The characters of an unquoted word, so a quoted name, a macro variable or `*` is never taken for a name. */
	private val namePattern = Regex("[A-Za-z0-9_.+-]+")

	/**
	 * The symbols of [command], of the commands its `execute` or `return` run and of its `run_command` click events.
	 * ```
	 * symbols("execute if score @s kills matches 1 run team join red @s") // uses the objective `kills` and the team `red`
	 * ```
	 */
	fun symbols(command: String): List<Symbol> {
		val line = command.removePrefix("$")
		if (line.startsWith('#') || mentions.none { it in line }) return emptyList()

		return CommandScanner.commandTokens(CommandScanner.tokens(line).orEmpty()).flatMap(::scan) +
			CommandScanner.textCommands(line).flatMap(::symbols)
	}

	private fun scan(command: List<String>) = if (isRemoval(command)) emptyList() else command.flatMap(::selectorSymbols) + when (command.firstOrNull()) {
		"bossbar" -> when (command.getOrNull(1)) {
			"add" -> listOfNotNull(declaration(SymbolKind.BOSSBAR, command.getOrNull(2)))
			"get", "set" -> listOfNotNull(use(SymbolKind.BOSSBAR, command.getOrNull(2)))
			else -> emptyList()
		}

		"execute" -> scanExecute(command)
		"scoreboard" -> scanScoreboard(command)
		"team" -> when (command.getOrNull(1)) {
			"add" -> listOfNotNull(declaration(SymbolKind.TEAM, command.getOrNull(2)))
			"empty", "join", "modify" -> listOfNotNull(use(SymbolKind.TEAM, command.getOrNull(2)))
			else -> emptyList()
		}

		"trigger" -> listOfNotNull(use(SymbolKind.OBJECTIVE, command.getOrNull(1)))
		else -> emptyList()
	}

	/** Removing isn't a use: a pack cleaning up the symbols of its older versions no longer creates them. */
	private fun isRemoval(command: List<String>) = when (command.firstOrNull()) {
		"bossbar", "team" -> command.getOrNull(1) == "remove"
		"scoreboard" -> command.getOrNull(2) == if (command.getOrNull(1) == "objectives") "remove" else "reset"
		else -> false
	}

	/** The `if|unless score` conditions and the `store ... score|bossbar` targets of an `execute`. */
	private fun scanExecute(command: List<String>) = command.indices.flatMap { index ->
		val next = command.getOrNull(index + 1)
		val target = command.getOrNull(index + 2)

		when (command[index]) {
			"if", "unless" -> if (next != "score") emptyList() else listOfNotNull(
				use(SymbolKind.OBJECTIVE, command.getOrNull(index + 3)),
				command.getOrNull(index + 6)?.takeIf { command[index + 4] in comparisons }?.let { use(SymbolKind.OBJECTIVE, it) },
			)

			"store" -> if (next != "result" && next != "success") emptyList() else listOfNotNull(
				when (target) {
					"bossbar" -> use(SymbolKind.BOSSBAR, command.getOrNull(index + 3))
					"score" -> use(SymbolKind.OBJECTIVE, command.getOrNull(index + 4))
					else -> null
				}
			)

			else -> emptyList()
		}
	}

	private fun scanScoreboard(command: List<String>): List<Symbol> {
		val action = command.getOrNull(2)
		fun objectives(vararg positions: Int) = positions.toList().mapNotNull { use(SymbolKind.OBJECTIVE, command.getOrNull(it)) }

		return when (command.getOrNull(1)) {
			"objectives" -> when (action) {
				"add" -> listOfNotNull(declaration(SymbolKind.OBJECTIVE, command.getOrNull(3)))
				"modify" -> objectives(3)
				"setdisplay" -> objectives(4)
				else -> emptyList()
			}

			"players" -> when (action) {
				"add", "enable", "get", "remove", "set" -> objectives(4)
				"display" -> objectives(5)
				"operation" -> objectives(4, 7)
				else -> emptyList()
			}

			else -> emptyList()
		}
	}

	/** The `scores={}` and `team=` arguments of [token] when it is a selector. `team=` and `team=!` name no team. */
	private fun selectorSymbols(token: String): List<Symbol> {
		val open = token.indexOf('[')
		if (!token.startsWith('@') || open < 0 || !token.endsWith(']')) return emptyList()

		return Selectors.splitArguments(token.substring(open + 1, token.lastIndex)).orEmpty().flatMap { argument ->
			val value = argument.substringAfter('=', "").trim()
			when (argument.substringBefore('=').trim()) {
				"scores" -> Selectors.splitArguments(value.removeSurrounding("{", "}")).orEmpty()
					.mapNotNull { use(SymbolKind.OBJECTIVE, it.substringBefore('=').trim()) }

				"team" -> listOfNotNull(use(SymbolKind.TEAM, value.removePrefix("!").trim()))
				else -> emptyList()
			}
		}
	}

	private fun declaration(kind: SymbolKind, token: String?) =
		if (token != null && "$(" in token) Symbol(kind, null, isDeclaration = true) else use(kind, token)?.copy(isDeclaration = true)

	private fun use(kind: SymbolKind, token: String?): Symbol? {
		val pattern = if (kind == SymbolKind.BOSSBAR) bossbarPattern else namePattern
		val name = token?.takeIf(pattern::matches) ?: return null
		return Symbol(kind, if (kind == SymbolKind.BOSSBAR && ':' !in name) "minecraft:$name" else name, isDeclaration = false)
	}
}
