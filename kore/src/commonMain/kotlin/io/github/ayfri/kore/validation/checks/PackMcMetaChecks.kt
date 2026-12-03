package io.github.ayfri.kore.validation.checks

import io.github.ayfri.kore.validation.Diagnostic
import io.github.ayfri.kore.validation.DiagnosticLocation
import io.github.ayfri.kore.validation.PackCheck
import io.github.ayfri.kore.validation.PackIndex
import io.github.ayfri.kore.validation.ResourceKinds
import io.github.ayfri.kore.validation.Severity
import io.github.ayfri.kore.validation.utils.LAST_OLD_FORMAT
import io.github.ayfri.kore.validation.utils.PACK_MCMETA
import io.github.ayfri.kore.validation.utils.field
import io.github.ayfri.kore.validation.utils.parsePackMcMeta
import io.github.ayfri.kore.validation.utils.readFormat
import io.github.ayfri.kore.validation.utils.readRange
import kotlinx.serialization.json.JsonObject

private const val IGNORED = "the game ignores the whole pack"
private const val INCOMPATIBLE = "the game can't read the format of the pack and treats it as incompatible"

/**
 * The majors of the data formats the `pack.mcmeta` [content] declares, from its `min_format` and `max_format`, else its
 * `supported_formats`, else its `pack_format`. `null` when they can't be read.
 * ```
 * supportedDataFormats("""{"pack":{"pack_format":48,"supported_formats":[48,81]}}""") // 48..81
 * ```
 */
internal fun supportedDataFormats(content: String): IntRange? {
	val section = (parsePackMcMeta(content).json as? JsonObject)?.get("pack") as? JsonObject ?: return null
	val min = section.field("min_format")?.let { readFormat(it, 0) }
	val max = section.field("max_format")?.let { readFormat(it, Int.MAX_VALUE) }
	if (min != null && max != null) return (min.major..max.major).takeUnless { it.isEmpty() }
	return (section.field("supported_formats") ?: section.field("pack_format"))?.let(::readRange)
}

/**
 * What is wrong with `min_format` and `max_format` in the `pack` [section], for a pack declaring a format above [LAST_OLD_FORMAT] or
 * none: a pack only made for older versions is valid for them.
 */
private fun formatProblems(section: JsonObject): List<String> {
	val declared = listOf("max_format", "min_format", "pack_format").mapNotNull { section.field(it)?.let { format -> readFormat(format, 0)?.major } } +
		listOfNotNull(section.field("supported_formats")?.let(::readRange)?.last)
	if (declared.isNotEmpty() && declared.all { it <= LAST_OLD_FORMAT }) return emptyList()

	val min = section.field("min_format")?.let { readFormat(it, 0) }
	val max = section.field("max_format")?.let { readFormat(it, Int.MAX_VALUE) }

	return buildList {
		listOf("min_format" to min, "max_format" to max).forEach { (key, format) ->
			if (section.field(key) == null) add("has no `$key`")
			else if (format == null) add("has a `$key` that is neither a positive integer nor a `[major, minor]` list")
		}
		if (min != null && max != null && min > max) add("has a `min_format` greater than its `max_format`")
	}
}

/**
 * A `pack.mcmeta` the game can't read:
 * - invalid JSON, no `pack` object or no `pack.description`, which make it ignore the whole pack,
 * - for a pack declaring a format above 81 (Java Edition 1.21.9 and later) or none, a missing or malformed `min_format` or
 *   `max_format`, or a minimum above the maximum.
 *
 * Like the game, nothing after the first object of the file is read, so a trailing comma or a comment is only wrong before its
 * closing brace. A pack that only declares older formats is valid for its version, and a pack without a `pack.mcmeta` isn't
 * reported. The overlays and the legacy `pack_format` and `supported_formats` fields aren't checked.
 *
 * ```
 * Validation.validatePack(mapOf("pack.mcmeta" to """{"pack":{"description":"x","pack_format":121}}"""))
 * // [pack-mcmeta] file pack.mcmeta: has no `min_format`, the game can't read the format of the pack and treats it as incompatible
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
		fun report(message: String) = Diagnostic(this, location, message)

		val parsed = parsePackMcMeta(content)
		val json = parsed.json ?: return listOf(report("isn't valid JSON, $IGNORED: ${parsed.failure}"))
		val lenient = listOfNotNull(parsed.failure?.let { report("has a trailing comma or a comment, $IGNORED") })
		val section = (json as? JsonObject)?.get("pack") as? JsonObject ?: return lenient + report("has no `pack` object, $IGNORED")
		val description = listOfNotNull(report("has no `pack.description`, $IGNORED").takeIf { section.field("description") == null })

		return lenient + description + formatProblems(section).map { report("$it, $INCOMPATIBLE") }
	}
}
