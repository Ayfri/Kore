package io.github.ayfri.kore.validation

import io.github.ayfri.kore.Generator
import io.github.ayfri.kore.functions.Function

/**
 * Silences [checks] for the whole file of this function, which is the one of a generated function too. Nothing is written in the
 * pack, and it works whatever the file starts with, a `# Called by` header included. To silence one line, put
 * `comment("kore:ignore <id>")` right above it.
 *
 * ```
 * function("legacy") {
 *     suppress(MacroCheck)
 *     addLine("$say hi") // not reported
 * }
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
fun Function.suppress(vararg checks: PackCheck) {
	checks.mapTo(suppressedChecks) { it.id }
}

/**
 * Silences [checks] for the file of this resource, used inside its builder. Nothing is written in the JSON.
 *
 * ```
 * predicate("is_night") {
 *     suppress(UndefinedReferenceCheck)
 * }
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
fun Generator.suppress(vararg checks: PackCheck) {
	checks.mapTo(suppressedChecks) { it.id }
}
