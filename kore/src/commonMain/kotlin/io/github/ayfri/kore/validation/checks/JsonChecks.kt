package io.github.ayfri.kore.validation.checks

import io.github.ayfri.kore.validation.Diagnostic
import io.github.ayfri.kore.validation.DiagnosticLocation
import io.github.ayfri.kore.validation.PackCheck
import io.github.ayfri.kore.validation.PackIndex
import io.github.ayfri.kore.validation.ResourceKinds
import io.github.ayfri.kore.validation.Severity

/**
 * A JSON file of an external pack with malformed JSON, or a function tag or an advancement that doesn't have the expected shape,
 * so the game skips the file. A file only a trailing comma or a comment makes invalid is a warning, and is still read. It only
 * reports files read from a folder or a zip: a pack built with Kore writes its JSON itself.
 *
 * ```
 * Validation.validateExternalPack(mapOf("data/my_pack/advancement/a.json" to "{"))
 * // [invalid-json] advancement my_pack:a: can't be read as an advancement: ...
 * Validation.validateExternalPack(mapOf("data/my_pack/predicate/p.json" to """{"type":"minecraft:killed_by_player",}"""))
 * // [invalid-json] predicate my_pack:p: has a trailing comma or a comment, the game may reject it (warning)
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
data object InvalidJsonCheck : PackCheck {
	private val labels = mapOf(
		ResourceKinds.ADVANCEMENT to "an advancement",
		ResourceKinds.FUNCTION_TAG to "a function tag",
	)

	override val defaultSeverity = Severity.ERROR
	override val id = "invalid-json"

	override fun check(index: PackIndex) = index.unreadableResources.map {
		val location = DiagnosticLocation(it.id, it.kind)
		if (it.isLenientJson) Diagnostic(this, location, "has a trailing comma or a comment, the game may reject it", Severity.WARNING)
		else Diagnostic(this, location, "can't be read as ${labels[it.kind] ?: "JSON"}: ${it.reason}")
	}
}
