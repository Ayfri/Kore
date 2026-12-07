package io.github.ayfri.kore.validation.utils

import io.github.ayfri.kore.optimization.utils.Selectors
import io.github.ayfri.kore.optimization.utils.namespacedIdToken
import io.github.ayfri.kore.optimization.utils.resourceLocation
import io.github.ayfri.kore.validation.ResourceKinds

internal enum class SymbolKind { BOSSBAR, OBJECTIVE, TEAM }

/**
 * A scoreboard objective, a team or a bossbar a command creates or uses.
 *
 * @property name the name, a bossbar id with its namespace, `null` for a declaration whose name comes from a macro variable
 */
internal data class Symbol(val kind: SymbolKind, val name: String?, val isDeclaration: Boolean)

/**
 * A call of a function or a use of a resource by a command.
 *
 * @property arguments the literal compound passed to a function call, `null` when there is none, the arguments come from data or
 * the call is inside a `run_command` action
 * @property id the id called or used, without the `#` of a tag
 * @property kind the data folder of [id], as [io.github.ayfri.kore.validation.PackIndex.isDefined] takes it
 * @property isBare `true` for a function call given neither a compound nor `with`, which runs a macro function without arguments
 * @property isRequired `false` for a tag entry the game skips when it doesn't exist
 */
internal data class Reference(
	val arguments: String?,
	val id: String,
	val kind: String,
	val isBare: Boolean = false,
	val isRequired: Boolean = true,
)

/**
 * What a command line says, read from the arguments of the way [CommandSyntax] read it.
 *
 * @property failure why the line can't be read, `null` when it can and for a macro line
 * @property references the calls and uses of the line and of the commands of its click events, none when it can't be read
 * @property symbols the objectives, teams and bossbars of the line, and for one that can't be read the kinds whose declaration it
 * may hold, as a declaration without a name
 * @property registryIds the ids of the game the line names where only a block, an item, an entity type or a mob effect can be
 * @property outdatedShapes what the line writes in a shape the targeted version no longer reads, see [outdatedShapes]
 */
internal class ParsedLine(
	val failure: SyntaxFailure?,
	val references: List<Reference>,
	val symbols: List<Symbol>,
	val registryIds: List<RegistryId> = emptyList(),
	val outdatedShapes: List<String> = emptyList(),
) {
	companion object {
		val EMPTY = ParsedLine(null, emptyList(), emptyList())
	}
}

/** The words after which a command creates a symbol, the first word of `scoreboard objectives add` left out. */
private val declarations = mapOf("bossbar add" to SymbolKind.BOSSBAR, "objectives add" to SymbolKind.OBJECTIVE, "team add" to SymbolKind.TEAM)

/** Whether [name] is made of the characters of an unquoted word, so a quoted name, a macro variable or `*` is never taken for one. */
private fun isName(name: String) = name.isNotEmpty() && name.all { it.isUnquotedChar() }

private val registryKinds = mapOf("minecraft:advancement" to ResourceKinds.ADVANCEMENT, "minecraft:recipe" to ResourceKinds.RECIPE)

/** The registry of the id an argument starts with, which options (`[...]`) and NBT (`{...}`) may follow. */
private val idParsers = mapOf(
	"minecraft:block_predicate" to "block",
	"minecraft:block_state" to "block",
	"minecraft:item_predicate" to "item",
	"minecraft:item_stack" to "item",
)

/** The data folder of the id each argument holding only a pack resource or its content names. */
private val referenceKinds = mapOf(
	"minecraft:context_float_provider" to ResourceKinds.CONTEXT_FLOAT_PROVIDER,
	"minecraft:context_int_provider" to ResourceKinds.CONTEXT_INT_PROVIDER,
	"minecraft:dialog" to ResourceKinds.DIALOG,
	"minecraft:loot_modifier" to ResourceKinds.ITEM_MODIFIER,
	"minecraft:loot_predicate" to ResourceKinds.PREDICATE,
	"minecraft:loot_table" to ResourceKinds.LOOT_TABLE,
)

/** The registry of a `minecraft:resource` argument, by its `registry` property: only those with a list of the game ids. */
private val resourceKinds = mapOf("minecraft:entity_type" to "entity_type", "minecraft:mob_effect" to "mob_effect")

/** Removing isn't a use: a pack cleaning up the symbols of its older versions no longer creates them. */
private val removals = setOf("bossbar remove", "objectives remove", "players reset", "team remove")

/** Where the game reads selectors, a message included. */
private val selectorParsers = setOf("minecraft:entity", "minecraft:game_profile", "minecraft:message", "minecraft:score_holder")

/** The arguments [readUses] looks into, the others being left as they are, without even cutting their text out. */
private val readParsers = setOf(
	"brigadier:string",
	"minecraft:block_predicate",
	"minecraft:function",
	"minecraft:item_predicate",
	"minecraft:nbt_path",
	"minecraft:objective",
	"minecraft:resource",
	"minecraft:resource_key",
	"minecraft:resource_location",
	"minecraft:team",
) + selectorParsers + clickParsers + referenceKinds.keys

/** The kinds a line that can't be read may create symbols of, from the words it holds. */
internal fun silencedDeclarations(line: String) = declarations.filterKeys { it in line }.map { Symbol(it.value, null, isDeclaration = true) }

/** The bodies, between the brackets, of the selectors written in [text]. */
private fun selectorBodies(text: String) = buildList {
	var at = text.indexOf('@')

	while (at >= 0) {
		if (text.getOrNull(at + 2) == '[' && text[at + 1] in "aenprs") {
			val close = Selectors.closingBracket(text, at + 2) ?: break
			add(text.substring(at + 3, close))
			at = close
		}

		at = text.indexOf('@', at + 1)
	}
}

/**
 * The references and symbols of the [parts] of a command, an `execute` or a `return` giving several commands, and of the commands of
 * its click events, read with [parse]. [isMacro] tells those are read as part of a macro line.
 * ```
 * execute if score @s kills matches 1 run team join red @s // uses the objective `kills` and the team `red`
 * ```
 */
internal fun readUses(parts: List<CommandPart>, isMacro: Boolean, parse: (String) -> ParsedLine): ParsedLine {
	val outdated = mutableListOf<String>()
	val references = mutableListOf<Reference>()
	val registryIds = mutableListOf<RegistryId>()
	val symbols = mutableListOf<Symbol>()

	/** The words the command starts with, up to its first argument. */
	var head = ""
	var isFirst = true
	var isRemoval = false
	var isStored = false

	fun reference(kind: String, id: String, arguments: String? = null, isBare: Boolean = false) {
		if (namespacedIdToken.matches(id)) references += Reference(arguments, id, kind, isBare)
	}

	fun registry(kind: String, word: String) {
		registryId(kind, word)?.let { registryIds += it }
	}

	fun symbol(kind: SymbolKind, name: String, isDeclaration: Boolean = false) {
		if (isRemoval) return
		when {
			isDeclaration && "\$(" in name -> symbols += Symbol(kind, null, isDeclaration = true)
			if (kind == SymbolKind.BOSSBAR) resourceLocation.matches(name) else isName(name) -> symbols += Symbol(kind, if (kind == SymbolKind.BOSSBAR && ':' !in name) "minecraft:$name" else name, isDeclaration)
		}
	}

	/** The `scores`, `team`, `predicate`, `advancements` and `type` options of the selectors in [text]. */
	fun selectorOptions(text: String) = selectorBodies(text).forEach { body ->
		Selectors.splitArguments(body).orEmpty().forEach { option ->
			val value = option.substringAfter('=', "").trim()
			fun keys() = Selectors.splitArguments(value.removeSurrounding("{", "}")).orEmpty().map { it.substringBefore('=').trim() }

			when (option.substringBefore('=').trim()) {
				"advancements" -> keys().forEach { reference(ResourceKinds.ADVANCEMENT, it) }
				"predicate" -> reference(ResourceKinds.PREDICATE, value.removePrefix("!").trim())
				"scores" -> keys().forEach { symbol(SymbolKind.OBJECTIVE, it) }
				"team" -> symbol(SymbolKind.TEAM, value.removePrefix("!").trim())
				"type" -> registry("entity_type", value.removePrefix("!").trim())
			}
		}
	}

	parts.forEachIndexed { index, part ->
		if (part.startsCommand) {
			head = ""
			isFirst = true
			isRemoval = false
			isStored = false
		}

		val parser = part.parser
		if (parser == null) {
			if (isFirst) head = if (head.isEmpty()) part.text else "$head ${part.text}"
			if (part.text == "storage" && head.startsWith("data ")) isStored = true
			return@forEachIndexed
		}

		val isFirstArgument = isFirst

		if (isFirst) {
			head = head.removePrefix("scoreboard ")
			isRemoval = head in removals
			isFirst = false
		}

		if (parser !in readParsers) return@forEachIndexed

		val text = part.text
		val before = parts.getOrNull(index - 1)?.takeIf { it.parser == null }?.text

		when (parser) {
			"minecraft:function" -> {
				val next = parts.getOrNull(index + 1)
				val arguments = next?.takeIf { it.parser == "minecraft:nbt_compound_tag" }?.text
				reference(
					if (text.startsWith('#')) ResourceKinds.FUNCTION_TAG else ResourceKinds.FUNCTION,
					text.removePrefix("#"),
					arguments,
					isBare = arguments == null && next?.text != "with",
				)
			}

			"minecraft:nbt_path" -> if (head.startsWith("data ") && (text == "data" || text.startsWith("data."))) isStored = true
			"minecraft:objective" -> symbol(SymbolKind.OBJECTIVE, text)
			"minecraft:block_predicate", "minecraft:block_state", "minecraft:item_predicate", "minecraft:item_stack" ->
				registry(idParsers.getValue(parser), text.takeWhile { it != '[' && it != '{' })

			"minecraft:resource" -> resourceKinds[part.props["registry"]]?.let { registry(it, text) }
			"minecraft:resource_key" -> registryKinds[part.props["registry"]]?.let { reference(it, text) }
			"minecraft:resource_location" ->
				if (before == "bossbar" || isFirstArgument && head.startsWith("bossbar ")) symbol(SymbolKind.BOSSBAR, text, head == "bossbar add")

			"minecraft:team" -> symbol(SymbolKind.TEAM, text)
			"brigadier:string" -> if (isFirstArgument) declarations[head]?.let { symbol(it, text, isDeclaration = true) }
		}

		referenceKinds[parser]?.let { reference(it, text) }
		if (parser in selectorParsers && '[' in text) selectorOptions(text)
		if (!isStored) outdated += outdatedShapes(parser, text)

		if (!isStored) clickCommands(parser, text).forEach { command ->
			val nested = parse(if (isMacro) "\$$command" else command)
			outdated += nested.outdatedShapes
			references += nested.references.map { it.copy(arguments = null) }
			registryIds += nested.registryIds
			symbols += nested.symbols
		}
	}

	return ParsedLine(null, references.distinct(), symbols, registryIds.distinct(), outdated.distinct())
}
