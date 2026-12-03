package io.github.ayfri.kore.validation.checks

import io.github.ayfri.kore.validation.Diagnostic
import io.github.ayfri.kore.validation.PackCheck
import io.github.ayfri.kore.validation.PackIndex
import io.github.ayfri.kore.validation.Severity

/**
 * A JSON file of an external pack with malformed JSON, a trailing comma or a comment included, so the game skips the file. A file
 * only a trailing comma or a comment makes invalid is still read by the other checks. It only reports files read from a folder or
 * a zip: a pack built with Kore writes its JSON itself.
 *
 * ```
 * Validation.validatePack(mapOf("data/my_pack/advancement/a.json" to "{"))
 * // [invalid-json] advancement my_pack:a: can't be read as JSON: ...
 * Validation.validatePack(mapOf("data/my_pack/predicate/p.json" to """{"type":"minecraft:killed_by_player",}"""))
 * // [invalid-json] predicate my_pack:p: has a trailing comma or a comment, so the game skips the file
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
data object InvalidJsonCheck : PackCheck {
	override val defaultSeverity = Severity.ERROR
	override val id = "invalid-json"

	override fun check(index: PackIndex) = index.invalidJson.map { (location, message) -> Diagnostic(this, location, message) }
}
