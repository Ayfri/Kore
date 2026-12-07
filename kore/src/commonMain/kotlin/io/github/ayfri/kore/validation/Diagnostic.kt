package io.github.ayfri.kore.validation

import io.github.ayfri.kore.utils.KoreLogger

/**
 * Where a [Diagnostic] was found.
 *
 * @property id the id of the resource, e.g. `my_pack:main`
 * @property kind the data folder of the resource, e.g. `function`, `advancement` or `tags/function`, see [ResourceKinds]
 * @property line the 1-based line in the written file of the function, the first one for a command continued with `\`, `null` for a
 * resource that has no lines. The `# Called by` header and the debug markers the file may start with count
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
 * @property severity defaults to [PackCheck.defaultSeverity], which the one set in [Validation.severities] replaces when a pack is
 * validated, unless the check gave this diagnostic another severity. For a check whose default is [Severity.OFF] that is every
 * diagnostic without a severity of its own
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

/**
 * Logs each diagnostic through [KoreLogger] at its severity, as the validation of a pack being written does.
 *
 * ```
 * Validation.validatePack(Path("downloads/some_pack.zip")).log()
 * ```
 */
fun Iterable<Diagnostic>.log() = forEach {
	when (it.severity) {
		Severity.ERROR -> KoreLogger.error(it.toString())
		Severity.INFO -> KoreLogger.info(it.toString())
		else -> KoreLogger.warn(it.toString())
	}
}
