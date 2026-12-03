package io.github.ayfri.kore.validation

/**
 * How serious a [Diagnostic] is, from the least to the most serious so they compare with `>=`.
 *
 * Diagnostics at or above [Validation.failOn] fail the build, the others are only logged.
 *
 * ```
 * Severity.ERROR >= Severity.WARNING // true
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
enum class Severity {
	/** A style or convention remark, never wrong in game. */
	INFO,

	/** Something that works in game but is probably not intended. */
	WARNING,

	/** Something the game drops or fails to load, or that fails every time it runs. */
	ERROR,
}
