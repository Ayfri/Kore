package io.github.ayfri.kore.validation

/**
 * Where a [Diagnostic] was found.
 *
 * @property id the id of the resource, e.g. `my_pack:main`
 * @property kind the data folder of the resource, e.g. `function`, `advancement` or `tags/function`, see [ResourceKinds]
 * @property line the 1-based line in the function, the first one for a command continued with `\`, `null` for a resource that
 * has no lines. For a pack built with Kore it counts in [io.github.ayfri.kore.functions.Function.lines], so without the
 * `# Called by` header or the debug markers the written file may start with
 *
 * ```
 * DiagnosticLocation("my_pack:main", ResourceKinds.FUNCTION, 3) // "function my_pack:main, line 3"
 * ```
 */
data class DiagnosticLocation(val id: String, val kind: String, val line: Int? = null) {
	override fun toString() = "$kind $id${line?.let { ", line $it" }.orEmpty()}"
}

/**
 * One problem a [PackCheck] found in the pack.
 *
 * @property check the check that reported it
 * @property location where it was found
 * @property message what is wrong and what the game does about it
 * @property severity defaults to [PackCheck.defaultSeverity], replaced when a pack is validated by the one set in [Validation.severities]
 *
 * ```
 * [undefined-reference] function my_pack:main, line 3: uses the function `my_pack:missing`, which the pack never defines
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
data class Diagnostic(
	val check: PackCheck,
	val location: DiagnosticLocation,
	val message: String,
	val severity: Severity = check.defaultSeverity,
) {
	override fun toString() = "[${check.id}] $location: $message"
}
