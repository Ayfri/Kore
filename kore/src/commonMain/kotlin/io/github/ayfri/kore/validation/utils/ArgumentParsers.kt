package io.github.ayfri.kore.validation.utils

import kotlin.math.roundToInt

/** Reads one argument of a command. */
internal fun interface ArgumentParser {
	/**
	 * Moves [reader] past the argument and returns `null`, else returns what was expected, the cursor being on what is wrong.
	 * [props] are those of the command node.
	 */
	fun read(reader: CommandReader, props: Map<String, String>): String?
}

private const val SELECTOR_TYPES = "aenprs"

/** The numbers Java and JavaScript read the same way out of digits, `.` and `-`. */
private val decimal = Regex("""-?([0-9]+(\.[0-9]*)?|\.[0-9]+)""")

private val operations = setOf("%=", "*=", "+=", "-=", "/=", "<", "=", ">", "><")

/** The ticks in each unit of a time, a number without one counting ticks. */
private val timeUnits = mapOf("" to 1, "d" to 24000, "s" to 20, "t" to 1)

private fun parseDecimal(text: String) = if (decimal.matches(text)) text.toDouble() else null

private fun parseInteger(text: String) = text.toIntOrNull()?.toDouble()

/* Going through the bits rounds to a float on JavaScript too, where `toFloat()` keeps the precision of a double. */
private fun toFloatPrecision(value: Double) = Float.fromBits(value.toFloat().toRawBits()).toDouble()

private fun number(expected: String, parse: (String) -> Double?, round: (Double) -> Double = { it }) = ArgumentParser { reader, props ->
	val start = reader.cursor
	val value = parse(reader.readNumber())?.let(round)
	val min = props["min"]
	val max = props["max"]

	val error = when {
		value == null -> expected
		min != null && value < round(min.toDouble()) -> "$expected of at least $min"
		max != null && value > round(max.toDouble()) -> "$expected of at most $max"
		else -> null
	}
	if (error != null) reader.cursor = start
	error
}

private val bool = ArgumentParser { reader, _ ->
	val start = reader.cursor
	val value = reader.readString()
	if (value == "true" || value == "false") null else "a boolean".also { reader.cursor = start }
}

/* The game takes an empty word too, the name of an objective or a team only being looked up when the command runs. */
private val word = ArgumentParser { reader, _ ->
	reader.readUnquotedString()
	null
}

private val string = ArgumentParser { reader, props ->
	when (props["type"]) {
		"greedy" -> null.also { reader.cursor = reader.string.length }
		"phrase" -> if (reader.readString() == null) "a valid quoted string" else null
		else -> word.read(reader, props)
	}
}

private val message = ArgumentParser { reader, _ ->
	reader.cursor = reader.string.length
	null
}

private fun CommandReader.readBalancedData(countsParentheses: Boolean = true) =
	if (skipBalanced(countsParentheses) { it == ' ' }) null else "balanced brackets and quotes"

/**
 * Any other argument: it ends at the first space outside quotes and brackets. An unbalanced one is reported when
 * [requiresBalance] is set, else it takes the rest of the line. Extra spaces before it pass, the SNBT grammar of the game
 * skipping them in front of a text component or a tag.
 */
private fun token(requiresBalance: Boolean = false, countsParentheses: Boolean = true) = ArgumentParser { reader, _ ->
	reader.skipWhitespace()
	if (!reader.canRead()) return@ArgumentParser "an argument"
	val error = reader.readBalancedData(countsParentheses)
	if (error == null || requiresBalance) return@ArgumentParser error
	reader.cursor = reader.string.length
	null
}

private val anyToken = token()

/* Blocks, items, particles and text components are made of ids and SNBT, none of which can leave a bracket or a quote open. */
private val structured = token(requiresBalance = true)

/* The SNBT grammar of the game skips the spaces in front of a tag. */
private val compoundTag = ArgumentParser { reader, _ ->
	reader.skipWhitespace()
	if (reader.isAt('{')) reader.readBalancedData() else "a compound tag"
}

/** A loot table, a predicate, a modifier, a context provider or a dialog: an id, or its content as SNBT. Only the latter is checked. */
private val idOrData = ArgumentParser { reader, props ->
	reader.skipWhitespace()
	if (reader.isAt('{') || reader.isAt('[') || reader.isAtQuote()) reader.readBalancedData() else anyToken.read(reader, props)
}

private fun Char.isIdentifierChar() = this in '0'..'9' || this in 'a'..'z' || this in "-./:_"

/**
 * An id like `a:b/c`, with a leading `#` for a tag when [allowsTag] is set. Whether it exists isn't checked. The game reads
 * an empty one as `minecraft:`.
 */
private fun identifier(allowsTag: Boolean = false) = ArgumentParser { reader, _ ->
	val start = reader.cursor
	if (allowsTag && reader.isAt('#')) reader.skip()
	val id = reader.readWhile { it.isIdentifierChar() }
	val separator = id.indexOf(':')
	val namespace = id.take(separator.coerceAtLeast(0))
	val isValid = namespace != ".." && '/' !in namespace && ':' !in id.substring(separator + 1)

	if (isValid && (!reader.canRead() || reader.peek() == ' ')) null else "an id".also { reader.cursor = start }
}

/** A bound of a range, which ends before the `..` separating it from the other one. */
private fun CommandReader.readBound(): String {
	val start = cursor
	while (canRead() && (peek() in '0'..'9' || peek() == '-' || peek() == '.' && !string.startsWith("..", cursor))) skip()
	return string.substring(start, cursor)
}

/** A range like `1`, `1..`, `..5` or `1..5`. */
private fun range(expected: String, parse: (String) -> Double?) = ArgumentParser { reader, _ ->
	val start = reader.cursor
	val min = reader.readBound()
	val isRange = reader.string.startsWith("..", reader.cursor)
	if (isRange) reader.cursor += 2
	val max = if (isRange) reader.readBound() else min

	val low = parse(min)
	val high = parse(max)
	val error = when {
		min.isEmpty() && max.isEmpty() -> expected
		min.isNotEmpty() && low == null || max.isNotEmpty() && high == null -> expected
		low != null && high != null && low > high -> "$expected with its minimum first"
		else -> null
	}
	if (error != null) reader.cursor = start
	error
}

/* A time is a float followed by its unit, and its bound applies to the ticks it rounds to. */
private val time = ArgumentParser { reader, props ->
	val start = reader.cursor
	val value = parseDecimal(reader.readNumber())?.let(::toFloatPrecision)
	val unit = timeUnits[reader.readUnquotedString()]
	val min = props["min"]?.toInt()

	val error = when {
		value == null -> "a time"
		unit == null -> "a time in `d`, `s` or `t`"
		min != null && toFloatPrecision(value * unit).toFloat().roundToInt() < min -> "a time of $min or more ticks"
		else -> null
	}
	if (error != null) reader.cursor = start
	error
}

/** A word among fixed ones, [readWord] telling where it ends. */
private fun choice(expected: String, values: Set<String>, readWord: CommandReader.() -> String) = ArgumentParser { reader, _ ->
	val start = reader.cursor
	if (reader.readWord() in values) null else expected.also { reader.cursor = start }
}

/* Any of `x`, `y` and `z`, once each. */
private val swizzle = ArgumentParser { reader, _ ->
	val start = reader.cursor
	val axes = reader.readUntilSpace()
	if (axes.all { it in "xyz" } && axes.toSet().size == axes.length) null else "axes among `x`, `y` and `z`".also { reader.cursor = start }
}

/** The options the game takes once, and the ones taking a positive value once, then only negated ones (`team=!a,team=!b`) or, for `type`, tags. */
private val onceOptions = setOf(
	"advancements", "distance", "dx", "dy", "dz", "level", "limit", "scores", "sort", "x", "x_rotation", "y", "y_rotation", "z",
)
private val invertableOptions = setOf("gamemode", "name", "team", "type")

/** The options that leave only players to the selector, the others letting `@e` and `@n` select any entity. */
private val playerOptions = setOf("advancements", "gamemode", "level")

/**
 * Reads a selector, the cursor being on its `@`. The names of its options aren't checked. Like the game, a selector that may
 * select other entities than players is refused where [isPlayersOnly], and an option given twice where it can only be once.
 */
private fun CommandReader.readSelector(isSingle: Boolean, isPlayersOnly: Boolean): String? {
	val start = cursor
	skip()
	if (!canRead() || peek() !in SELECTOR_TYPES) return "a selector type"
	val type = read()
	val options = mutableListOf<Pair<String, String>>()

	if (isAt('[')) {
		skip()
		while (true) {
			skipWhitespace()
			if (isAt(']')) break

			val optionStart = cursor
			if (!skipBalanced { it == ',' || it == ']' } || !canRead()) return "`]`"
			val option = string.substring(optionStart, cursor)
			options += option.substringBefore('=').trim().trim('"', '\'') to option.substringAfter('=', "").trim()

			if (peek() == ']') break
			skip()
		}
		skip()
	}

	val repeated = options.groupBy({ it.first }, { it.second }).entries.firstOrNull { (key, values) ->
		values.size > 1 && (key in onceOptions || key in invertableOptions && values.any { !it.startsWith('!') && !(key == "type" && it.startsWith('#')) })
	}?.key
	if (repeated != null) {
		cursor = start
		return "no second `$repeated` option"
	}

	/* `@a` and `@e` select everything without a `limit`, the others one entity unless a `limit` raises it. */
	val maxResults = options.firstOrNull { it.first == "limit" }?.second?.toIntOrNull() ?: if (type == 'a' || type == 'e') Int.MAX_VALUE else 1
	if (isSingle && maxResults > 1) {
		cursor = start
		return "a single entity (`limit=1`)"
	}

	val selectsPlayers = type in "aprs" || options.any { (key, value) -> key in playerOptions || key == "type" && value.removePrefix("minecraft:") == "player" }
	if (isPlayersOnly && !selectsPlayers) {
		cursor = start
		return "a selector of players only (`@a`, `@p`, `@r`, `@s` or `type=player`)"
	}

	return null
}

private val entity = ArgumentParser { reader, props ->
	when {
		reader.isAt('@') -> reader.readSelector(props["amount"] == "single", props["type"] == "players")
		reader.isAtQuote() -> if (reader.readQuotedString() == null) "a valid quoted string" else null
		else -> if (reader.readUntilSpace().isEmpty()) "a name or a selector" else null
	}
}

/* The game takes anything up to the next space as a score holder or a player profile, an empty one included. */
private val selectorOrName = ArgumentParser { reader, props ->
	if (reader.isAt('@')) reader.readSelector(props["amount"] == "single", isPlayersOnly = false)
	else null.also { reader.readUntilSpace() }
}

/* Like the game, a component left empty before a space is 0, and only an absolute component of a block or column is an integer. */
private fun CommandReader.readCoordinate(isLocal: Boolean, isInteger: Boolean): String? {
	if (!canRead()) return "a coordinate"
	if (isAt('^') != isLocal) return if (isLocal) "a `^` coordinate" else "a coordinate without `^`"

	val isOffset = isLocal || isAt('~')
	if (isOffset) skip()
	if (!canRead() || peek() == ' ') return null

	val start = cursor
	val isWhole = isInteger && !isOffset
	val parsed = if (isWhole) parseInteger(readNumber()) else parseDecimal(readNumber())
	if (parsed != null) return null

	cursor = start
	return if (isWhole) "an integer" else "a number"
}

private fun coordinates(size: Int, isInteger: Boolean = false, allowsLocal: Boolean = false) = ArgumentParser { reader, _ ->
	val isLocal = allowsLocal && reader.isAt('^')
	var error = reader.readCoordinate(isLocal, isInteger)
	var read = 1

	while (error == null && read < size) {
		if (reader.isAt(' ')) {
			reader.skip()
			error = reader.readCoordinate(isLocal, isInteger)
			read++
		} else {
			error = "$size coordinates"
		}
	}

	error
}

private val parsers = mapOf(
	"brigadier:bool" to bool,
	"brigadier:double" to number("a number", ::parseDecimal),
	"brigadier:float" to number("a number", ::parseDecimal, ::toFloatPrecision),
	"brigadier:integer" to number("an integer", ::parseInteger),
	"brigadier:string" to string,
	"minecraft:block_pos" to coordinates(3, isInteger = true, allowsLocal = true),
	"minecraft:block_predicate" to structured,
	"minecraft:block_state" to structured,
	"minecraft:column_pos" to coordinates(2, isInteger = true),
	"minecraft:component" to structured,
	"minecraft:context_float_provider" to idOrData,
	"minecraft:context_int_provider" to idOrData,
	"minecraft:dialog" to idOrData,
	"minecraft:dimension" to identifier(),
	"minecraft:entity" to entity,
	"minecraft:entity_anchor" to choice("`eyes` or `feet`", setOf("eyes", "feet"), CommandReader::readUnquotedString),
	"minecraft:float_range" to range("a range", ::parseDecimal),
	"minecraft:function" to identifier(allowsTag = true),
	"minecraft:game_profile" to selectorOrName,
	"minecraft:int_range" to range("an integer range", ::parseInteger),
	"minecraft:item_predicate" to structured,
	"minecraft:item_stack" to structured,
	"minecraft:loot_modifier" to idOrData,
	"minecraft:loot_predicate" to idOrData,
	"minecraft:loot_table" to idOrData,
	"minecraft:message" to message,
	"minecraft:nbt_compound_tag" to compoundTag,
	"minecraft:nbt_path" to token(requiresBalance = true, countsParentheses = false),
	"minecraft:nbt_tag" to structured,
	"minecraft:objective" to word,
	"minecraft:operation" to choice("an operation", operations, CommandReader::readUntilSpace),
	"minecraft:particle" to structured,
	"minecraft:resource" to identifier(),
	"minecraft:resource_key" to identifier(),
	"minecraft:resource_location" to identifier(),
	"minecraft:resource_or_tag" to identifier(allowsTag = true),
	"minecraft:resource_or_tag_key" to identifier(allowsTag = true),
	"minecraft:rotation" to coordinates(2),
	"minecraft:score_holder" to selectorOrName,
	"minecraft:style" to structured,
	"minecraft:swizzle" to swizzle,
	"minecraft:team" to word,
	"minecraft:time" to time,
	"minecraft:vec2" to coordinates(2),
	"minecraft:vec3" to coordinates(3, allowsLocal = true),
)

/** The parser of the Brigadier parser [id], one reading a balanced token for those without rules of their own. */
internal fun argumentParser(id: String) = parsers[id] ?: anyToken
