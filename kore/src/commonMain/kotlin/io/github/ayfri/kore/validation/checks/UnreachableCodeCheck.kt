package io.github.ayfri.kore.validation.checks

import io.github.ayfri.kore.validation.Diagnostic
import io.github.ayfri.kore.validation.DiagnosticLocation
import io.github.ayfri.kore.validation.PackCheck
import io.github.ayfri.kore.validation.PackIndex
import io.github.ayfri.kore.validation.ResourceKinds
import io.github.ayfri.kore.validation.Severity

/**
 * The commands after an unconditional `return` in the same function, which the game never runs, reported once on the first of
 * them. Only a top-level `return` ends the function for sure, so a `return` behind an `execute` chain or on a macro line is ignored.
 *
 * ```
 * function("main") {
 *     addLine("return 1")
 *     say("after") // reported
 * }
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
data object UnreachableCodeCheck : PackCheck {
	override val defaultSeverity = Severity.WARNING
	override val id = "unreachable-code"

	override fun check(index: PackIndex) = index.functions.mapNotNull { function ->
		val lines = function.logicalLines.filterNot { it.text.isEmpty() || it.text.startsWith('#') }
		val returnIndex = lines.indexOfFirst { it.text == "return" || it.text.startsWith("return ") }.takeIf { it != -1 } ?: return@mapNotNull null
		val dead = lines.drop(returnIndex + 1).ifEmpty { return@mapNotNull null }

		val others = if (dead.size > 1) ", nor the ${dead.size - 1} line(s) after it" else ""
		Diagnostic(
			this,
			DiagnosticLocation(function.id, ResourceKinds.FUNCTION, dead.first().number),
			"never runs$others, as it comes after `${lines[returnIndex].text}`",
		)
	}
}
