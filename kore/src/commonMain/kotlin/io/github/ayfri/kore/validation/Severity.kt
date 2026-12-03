package io.github.ayfri.kore.validation

/**
 * How serious a [Diagnostic] is, from the least to the most serious so they compare with `>=`. Also the mode of a rule in
 * [Validation]: [OFF], [WARNING] or [ERROR], set with `this[SomeCheck] = Severity.OFF`.
 *
 * An [ERROR] fails the build, the others are only logged.
 *
 * ```
 * Severity.ERROR >= Severity.WARNING // true
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
enum class Severity {
	/** The rule doesn't run: no cost and no diagnostic. A diagnostic is never reported at this level. */
	OFF,

	/** A style or convention remark, never wrong in game. */
	INFO,

	/** Something that works in game but is probably not intended. */
	WARNING,

	/** Something the game drops or fails to load, or that fails every time it runs. */
	ERROR,
}
