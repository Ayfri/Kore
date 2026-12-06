package io.github.ayfri.kore.validation.utils

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull

/** The last data pack format whose `pack.mcmeta` needs no `min_format` and `max_format`, Java Edition 1.21.8. */
internal const val LAST_OLD_FORMAT = 81

/** The most numbers the game accepts in the list of a format. */
private const val MAX_FORMAT_SIZE = 256

internal data class Format(val major: Int, val minor: Int) : Comparable<Format> {
	override fun compareTo(other: Format) = compareValuesBy(this, other, Format::major, Format::minor)
}

/** The number of [element] as the game reads it, decimals being truncated and booleans read as 0 or 1, `null` when it rejects it. */
internal fun formatNumber(element: JsonElement): Int? {
	val primitive = (element as? JsonPrimitive)?.takeUnless { it.isString } ?: return null
	val number = primitive.booleanOrNull?.let { if (it) 1.0 else 0.0 } ?: primitive.doubleOrNull
	return number?.toInt()?.takeIf { it >= 0 }
}

/** A `min_format` or a `max_format`: a major, or a list starting with a major and a minor, [defaultMinor] filling a missing minor. */
internal fun readFormat(element: JsonElement, defaultMinor: Int): Format? {
	if (element !is JsonArray) return formatNumber(element)?.let { Format(it, defaultMinor) }
	if (element.size !in 1..MAX_FORMAT_SIZE) return null
	val numbers = element.map { formatNumber(it) ?: return null }
	return Format(numbers[0], numbers.getOrElse(1) { defaultMinor })
}

/**
 * The range of a `supported_formats` or of the `formats` of an overlay: a major, a `[min, max]` list or a `min_inclusive` and
 * `max_inclusive` object, `null` for anything else.
 */
internal fun readRange(element: JsonElement): IntRange? {
	val bounds = when (element) {
		is JsonArray -> element.takeIf { it.size == 2 }
		is JsonObject -> listOfNotNull(element["min_inclusive"], element["max_inclusive"]).takeIf { it.size == 2 }
		else -> listOf(element, element)
	}?.map { formatNumber(it) ?: return null } ?: return null

	return (bounds[0]..bounds[1]).takeUnless { it.isEmpty() }
}

/** The value of [key], a `null` one counting as absent like in the game. */
internal fun JsonObject.field(key: String) = get(key)?.takeUnless { it is JsonNull }

internal fun JsonObject.minFormat() = field("min_format")?.let { readFormat(it, 0) }

internal fun JsonObject.maxFormat() = field("max_format")?.let { readFormat(it, Int.MAX_VALUE) }

/**
 * The majors of the data formats the `pack.mcmeta` [content] declares, from its `min_format` and `max_format`, else its
 * `supported_formats`, else its `pack_format`. `null` when they can't be read.
 * ```
 * supportedDataFormats("""{"pack":{"pack_format":48,"supported_formats":[48,81]}}""") // 48..81
 * ```
 */
internal fun supportedDataFormats(content: String): IntRange? {
	val section = (parsePackMcMeta(content).json as? JsonObject)?.get("pack") as? JsonObject ?: return null
	val min = section.minFormat()
	val max = section.maxFormat()
	if (min != null && max != null) return (min.major..max.major).takeUnless { it.isEmpty() }
	return (section.field("supported_formats") ?: section.field("pack_format"))?.let(::readRange)
}

/** An entry of `overlays.entries`, [min], [max] and [formats] being `null` when missing or unreadable. */
internal class Overlay(private val json: JsonObject) {
	val directory = json.field("directory").string()
	val min = json.minFormat()
	val max = json.maxFormat()
	val formats = json.field("formats")?.let(::readRange)

	/**
	 * Whether the game loads this overlay on the data format [current], above [LAST_OLD_FORMAT], `null` when that can't be told.
	 * The game skips an entry declaring no format, and `formats` alone only covers older versions.
	 */
	fun isActive(current: Format): Boolean? {
		val hasMin = json.field("min_format") != null
		val hasMax = json.field("max_format") != null

		return when {
			min != null && max != null -> current in min..max
			hasMin || hasMax -> null
			json.field("formats") == null -> false
			else -> formats?.let { if (it.last <= LAST_OLD_FORMAT) false else null }
		}
	}
}

/**
 * Where the first object or list of this JSON text ends, comments and strings being skipped over, `null` when it doesn't start
 * with one or never closes it.
 */
private fun String.endOfFirstValue(): Int? {
	var depth = 0
	var index = 0

	while (index < length) {
		when (this[index]) {
			'{', '[' -> depth++
			'}', ']' -> if (--depth <= 0) return index + 1
			'"' -> {
				index++
				while (index < length && this[index] != '"') index += if (this[index] == '\\') 2 else 1
			}

			'/' -> when (getOrNull(index + 1)) {
				'/' -> index = indexOf('\n', index).takeIf { it >= 0 } ?: return null
				'*' -> index = (indexOf("*/", index + 2).takeIf { it >= 0 } ?: return null) + 1
				else -> if (depth == 0) return null
			}

			else -> if (depth == 0 && !this[index].isWhitespace() && this[index] != '﻿') return null
		}
		index++
	}

	return null
}

/** Reads a `pack.mcmeta` like the game, which stops at the end of its first object and never reads what follows. */
internal fun parsePackMcMeta(content: String) = parseJson(content.endOfFirstValue()?.let { content.substring(0, it) } ?: content)
