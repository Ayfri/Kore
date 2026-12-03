package io.github.ayfri.kore.validation

import io.github.ayfri.kore.functions.Function

/**
 * Silences [checks] for every line of this function.
 *
 * It covers this function only, not the one generated from a multi-command `run { }` block of it: there, put
 * `comment("kore:ignore <id>")` right above the line instead. The same comment works above any line of any function.
 *
 * ```
 * function("legacy") {
 *     suppress(MacroLineWithoutVariableCheck)
 *     addLine("$say hi") // not reported
 * }
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
fun Function.suppress(vararg checks: PackCheck) {
	checks.mapTo(suppressedChecks) { it.id }
}
