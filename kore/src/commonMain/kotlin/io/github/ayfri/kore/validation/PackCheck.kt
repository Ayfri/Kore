package io.github.ayfri.kore.validation

/**
 * A rule run over a finished pack, right after the optimization passes and before anything is written.
 *
 * Built-in checks are `data object`s, all registered in [Validation.defaultChecks], and every one has the same three modes, set
 * inside `configuration { validation { } }` with `this[UndefinedReferenceCheck] = Severity.WARNING`, `Severity.ERROR` or
 * `Severity.OFF`. A check at [Severity.OFF] doesn't run, `this -= UndefinedReferenceCheck` is the same. An opt-in check is one
 * whose [defaultSeverity] is [Severity.OFF], it runs once the setting gives it another severity. A custom check is added with
 * `this += NoTodoLines`.
 *
 * ```
 * object NoTodoLines : PackCheck {
 *     override val defaultSeverity = Severity.WARNING
 *     override val id = "no-todo-lines"
 *
 *     override fun check(index: PackIndex) = index.functions.flatMap { function ->
 *         function.lines.withIndex().filter { "TODO" in it.value }.map {
 *             Diagnostic(this, DiagnosticLocation(function.id, ResourceKinds.FUNCTION, it.index + 1), "has a TODO")
 *         }
 *     }
 * }
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
interface PackCheck {
	/**
	 * The mode of this check when [Validation.severities] doesn't set one, and the severity of the diagnostics that don't carry
	 * another one, which that setting overrides. [Severity.OFF] makes the check opt-in: it doesn't run until a setting gives it a severity.
	 */
	val defaultSeverity: Severity

	/** Kebab-case name used by `# kore:ignore <id>` and in messages, e.g. `undefined-reference`. */
	val id: String

	/** Returns every problem of the pack, in the order they should be reported. */
	fun check(index: PackIndex): List<Diagnostic>
}
