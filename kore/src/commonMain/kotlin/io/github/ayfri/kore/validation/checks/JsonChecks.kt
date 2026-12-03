package io.github.ayfri.kore.validation.checks

import io.github.ayfri.kore.validation.Diagnostic
import io.github.ayfri.kore.validation.DiagnosticLocation
import io.github.ayfri.kore.validation.PackCheck
import io.github.ayfri.kore.validation.PackIndex
import io.github.ayfri.kore.validation.ResourceKinds
import io.github.ayfri.kore.validation.Severity

/**
 * A function tag or an advancement of an external pack that can't be read, because its JSON is malformed or doesn't have the
 * expected shape, so the game skips the file. It only reports files read from a folder or a zip: a pack built with Kore writes
 * its JSON itself.
 *
 * ```
 * Validation.validateExternalPack(mapOf("data/my_pack/advancement/a.json" to "{"))
 * // [invalid-json] advancement my_pack:a: can't be read as an advancement: ...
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
		Diagnostic(this, DiagnosticLocation(it.id, it.kind), "can't be read as ${labels.getValue(it.kind)}: ${it.reason}")
	}
}
