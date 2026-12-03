package io.github.ayfri.kore.validation.checks

import io.github.ayfri.kore.validation.Diagnostic
import io.github.ayfri.kore.validation.DiagnosticLocation
import io.github.ayfri.kore.validation.PackCheck
import io.github.ayfri.kore.validation.PackIndex
import io.github.ayfri.kore.validation.ResourceKinds
import io.github.ayfri.kore.validation.Severity
import io.github.ayfri.kore.validation.utils.PACK_MCMETA
import io.github.ayfri.kore.validation.utils.parseJson
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

/** The last data pack format whose `pack.mcmeta` needs no `min_format` and `max_format`, Java Edition 1.21.8. */
private const val LAST_OLD_FORMAT = 81

/** The most numbers the game accepts in the list of a format. */
private const val MAX_FORMAT_SIZE = 256

/** The lowest `pack_format` the game accepts for a pack with a `min_format` and a `max_format`, when it needs one. */
private const val MIN_MULTI_VERSION_FORMAT = 15

private const val IGNORED = "the game ignores the whole pack"
private const val INCOMPATIBLE = "the game can't read the format of the pack and treats it as incompatible"

private val overlayDirectory = Regex("[-_a-zA-Z0-9.]+")

private data class Format(val major: Int, val minor: Int) : Comparable<Format> {
	override fun compareTo(other: Format) = compareValuesBy(this, other, Format::major, Format::minor)
}

/** The number of [element] as the game reads it, decimals being truncated and booleans read as 0 or 1, `null` when it rejects it. */
private fun formatNumber(element: JsonElement): Int? {
	val primitive = (element as? JsonPrimitive)?.takeUnless { it.isString } ?: return null
	val number = primitive.booleanOrNull?.let { if (it) 1.0 else 0.0 } ?: primitive.doubleOrNull
	return number?.toInt()?.takeIf { it >= 0 }
}

/** A `min_format` or a `max_format`: a major, or a list starting with a major and a minor, [defaultMinor] filling a missing minor. */
private fun readFormat(element: JsonElement, defaultMinor: Int): Format? {
	if (element !is JsonArray) return formatNumber(element)?.let { Format(it, defaultMinor) }
	if (element.size !in 1..MAX_FORMAT_SIZE) return null
	val numbers = element.map { formatNumber(it) ?: return null }
	return Format(numbers[0], numbers.getOrElse(1) { defaultMinor })
}

/** The value of [key], a `null` one counting as absent like in the game. */
private fun JsonObject.field(key: String) = get(key)?.takeUnless { it is JsonNull }

/**
 * The range of a `supported_formats` or of the `formats` of an overlay: a major, a `[min, max]` list or a `min_inclusive` and
 * `max_inclusive` object, `null` for anything else.
 */
private fun readRange(element: JsonElement): IntRange? {
	val bounds = when (element) {
		is JsonArray -> element.takeIf { it.size == 2 }
		is JsonObject -> listOfNotNull(element["min_inclusive"], element["max_inclusive"]).takeIf { it.size == 2 }
		else -> listOf(element, element)
	}?.map { formatNumber(it) ?: return null } ?: return null

	return (bounds[0]..bounds[1]).takeUnless { it.isEmpty() }
}

private fun notAFormat(key: String) = "a `$key` that is neither a positive integer nor a `[major, minor]` list"

/** Whether the `pack` [section] declares a format above [LAST_OLD_FORMAT], so the pack isn't only made for older versions. */
private fun declaresNewFormat(section: JsonObject) =
	listOf("max_format", "min_format", "pack_format").any { key ->
		section.field(key)?.let { readFormat(it, 0) }?.let { it.major > LAST_OLD_FORMAT } == true
	} || section.field("supported_formats")?.let(::readRange)?.let { it.last > LAST_OLD_FORMAT } == true

/** What is wrong with the format fields of the `pack` [section]. A section only declaring formats up to [LAST_OLD_FORMAT] is fine. */
private fun formatProblems(section: JsonObject): List<String> {
	val packFormat = section.field("pack_format")
	val packMajor = (packFormat as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull
	val isNewPackFormat = packMajor != null && packMajor > LAST_OLD_FORMAT
	val minElement = section.field("min_format")
	val maxElement = section.field("max_format")
	val supported = section.field("supported_formats")
	val supportedMax = supported?.let(::readRange)?.last?.takeIf { it > LAST_OLD_FORMAT }

	if (minElement == null && maxElement == null) {
		return when {
			isNewPackFormat -> listOf("has the `pack_format` $packMajor without `min_format` and `max_format`, required above $LAST_OLD_FORMAT")
			supportedMax != null -> listOf("has `supported_formats` up to $supportedMax without `min_format` and `max_format`, required above $LAST_OLD_FORMAT")
			packFormat == null && supported == null -> listOf("declares no format, `min_format` and `max_format` are missing")
			else -> emptyList()
		}
	}

	val min = minElement?.let { readFormat(it, 0) }
	val max = maxElement?.let { readFormat(it, Int.MAX_VALUE) }
	/* Without `pack_format`, versions before 1.21.9 can't read the pack either. */
	val isNew = packFormat == null || isNewPackFormat || supportedMax != null || listOfNotNull(min, max).any { it.major > LAST_OLD_FORMAT }
	if (!isNew) return emptyList()

	return buildList {
		listOf(Triple("min_format", minElement, min), Triple("max_format", maxElement, max)).forEach { (key, element, format) ->
			if (element == null) add("has no `$key`")
			else if (format == null) add("has ${notAFormat(key)}")
		}
		if (min == null || max == null) return@buildList
		if (min > max) add("has a `min_format` greater than its `max_format`")
		else addAll(legacyFieldProblems(section, min.major, max.major))
	}
}

/**
 * What is wrong with the `pack_format` and the `supported_formats` of a [section] going from the major [min] to the major [max].
 * Both are required when the range spans [LAST_OLD_FORMAT], and `supported_formats` is rejected above it.
 */
private fun legacyFieldProblems(section: JsonObject, min: Int, max: Int): List<String> {
	/* Only older formats: the pack isn't made for a version reading these rules. */
	if (max <= LAST_OLD_FORMAT) return emptyList()

	val packFormat = section.field("pack_format")
	val supported = section.field("supported_formats")

	return buildList {
		if (min > LAST_OLD_FORMAT) {
			if (supported != null) add("has `supported_formats`, rejected when `min_format` is above $LAST_OLD_FORMAT")
		} else {
			if (supported == null) add("has no `supported_formats`, required when `min_format` is $LAST_OLD_FORMAT or below")
			else readRange(supported)?.let { addAll(rangeProblems("`supported_formats`", it, min, max)) }
			if (packFormat == null) add("has no `pack_format`, required when `min_format` is $LAST_OLD_FORMAT or below")
		}

		val format = packFormat?.let(::formatNumber) ?: return@buildList
		if (format !in min..max) add("has the `pack_format` $format outside of its `min_format` and `max_format`, $min to $max")
		else if (format < MIN_MULTI_VERSION_FORMAT) add("has the `pack_format` $format, which must be $MIN_MULTI_VERSION_FORMAT or above")
	}
}

/** What doesn't match between the legacy [range] of the field [label] and the majors [min] and [max] of the new fields. */
private fun rangeProblems(label: String, range: IntRange, min: Int, max: Int) = listOfNotNull(
	"has $label starting at ${range.first} instead of the `min_format` major $min".takeIf { range.first != min },
	"has $label ending at ${range.last}, neither the `max_format` major $max nor $LAST_OLD_FORMAT"
		.takeIf { range.last != max && range.last != LAST_OLD_FORMAT },
)

/** An entry of `overlays.entries`, [min], [max] and [formats] being `null` when missing or unreadable. */
private class Overlay(val json: JsonObject) {
	val directory = (json.field("directory") as? JsonPrimitive)?.takeIf { it.isString }?.content
	val min = json.field("min_format")?.let { readFormat(it, 0) }
	val max = json.field("max_format")?.let { readFormat(it, Int.MAX_VALUE) }
	val formats = json.field("formats")?.let(::readRange)

	/** Whether this entry makes the game require `formats` in every entry. */
	val isOld = listOfNotNull(min?.major, formats?.first).any { it <= LAST_OLD_FORMAT }
}

/**
 * What is wrong with the `overlays` section [element]. An entry declaring no format at all isn't reported, the game only skips it.
 */
private fun overlayProblems(element: JsonElement): List<String> {
	val entries = (element as? JsonObject)?.get("entries") as? JsonArray ?: return listOf("has `overlays` without an `entries` list")
	val overlays = entries.map { entry -> (entry as? JsonObject)?.let(::Overlay) }
	val requiresFormats = overlays.any { it?.isOld == true }

	return overlays.flatMapIndexed { index, overlay ->
		if (overlay == null) listOf("has an overlay entry ${index + 1} that isn't an object")
		else overlayProblems(overlay, index, requiresFormats)
	}
}

private fun overlayProblems(overlay: Overlay, index: Int, requiresFormats: Boolean) = buildList {
	val directory = overlay.directory
	val label = if (directory == null) "overlay entry ${index + 1}" else "overlay `$directory`"
	if (directory == null) add("has no `directory` in the $label")
	else if (!overlayDirectory.matches(directory)) add("has the $label, whose directory only takes `a-z A-Z 0-9 _ - .`")

	val minElement = overlay.json.field("min_format")
	val maxElement = overlay.json.field("max_format")
	val formatsElement = overlay.json.field("formats")
	if (minElement == null && maxElement == null && formatsElement == null) return@buildList

	if (minElement != null && overlay.min == null) add("has ${notAFormat("min_format")} in the $label")
	if (maxElement != null && overlay.max == null) add("has ${notAFormat("max_format")} in the $label")

	if ((minElement == null) != (maxElement == null)) add("has only one of `min_format` and `max_format` in the $label")
	else if (requiresFormats && formatsElement == null) add("has no `formats` in the $label, required in every overlay when one starts at $LAST_OLD_FORMAT or below")
	else if (minElement == null) {
		overlay.formats?.takeIf { it.last > LAST_OLD_FORMAT }?.let {
			add("has `formats` up to ${it.last} without `min_format` and `max_format` in the $label, required above $LAST_OLD_FORMAT")
		}
	} else {
		val min = overlay.min ?: return@buildList
		val max = overlay.max ?: return@buildList
		if (min > max) add("has a `min_format` greater than its `max_format` in the $label")
		else if (!requiresFormats && min.major > LAST_OLD_FORMAT) {
			if (formatsElement != null) add("has `formats` in the $label, rejected when every overlay starts above $LAST_OLD_FORMAT")
		} else overlay.formats?.let { addAll(rangeProblems("`formats` in the $label", it, min.major, max.major)) }
	}
}

/**
 * A `pack.mcmeta` the game can't read:
 * - invalid JSON, no `pack` object or no `pack.description`, which make it ignore the whole pack,
 * - for a pack declaring a format above 81 (Java Edition 1.21.9 and later), a missing or malformed `min_format` or `max_format`,
 *   a minimum above the maximum, a `pack_format` or a `supported_formats` missing, rejected or not matching them,
 * - for such a pack, a broken `overlays` entry, which makes the game ignore the whole pack.
 *
 * A file only a trailing comma or a comment makes invalid is a warning. A pack that only declares older formats is valid for its
 * version, and a pack without a `pack.mcmeta` isn't reported.
 *
 * ```
 * Validation.validateExternalPack(mapOf("pack.mcmeta" to """{"pack":{"description":"x","pack_format":121}}"""))
 * // [pack-mcmeta] file pack.mcmeta: has the `pack_format` 121 without `min_format` and `max_format`, required above 81, ...
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
data object PackMcMetaCheck : PackCheck {
	override val defaultSeverity = Severity.ERROR
	override val id = "pack-mcmeta"

	override fun check(index: PackIndex): List<Diagnostic> {
		val content = index.packMcMeta ?: return emptyList()
		val location = DiagnosticLocation(PACK_MCMETA, ResourceKinds.ROOT_FILE)
		fun report(message: String, severity: Severity = defaultSeverity) = Diagnostic(this, location, message, severity)

		val parsed = parseJson(content)
		val json = parsed.json ?: return listOf(report("isn't valid JSON, $IGNORED: ${parsed.failure}"))
		val lenient = listOfNotNull(parsed.failure?.let { report("has a trailing comma or a comment, the game may reject it", Severity.WARNING) })
		val root = json as? JsonObject ?: JsonObject(emptyMap())
		val section = root["pack"] as? JsonObject ?: return lenient + report("has no `pack` object, $IGNORED")
		val description = listOfNotNull(report("has no `pack.description`, $IGNORED").takeIf { section.field("description") == null })

		/* The game falls back to the description alone for a broken `pack` section, but has no fallback for broken overlays. */
		val overlays = root.field("overlays")?.takeIf { declaresNewFormat(section) }?.let(::overlayProblems).orEmpty()

		return lenient + description + formatProblems(section).map { report("$it, $INCOMPATIBLE") } + overlays.map { report("$it, $IGNORED") }
	}
}
