package io.github.ayfri.kore.validation

/**
 * A rule run over a finished pack, right after the optimization passes and before anything is written.
 *
 * Built-in checks are `data object`s, so they are removed with `this -= UndefinedReferenceCheck` and their severity is
 * changed with `this[UndefinedReferenceCheck] = Severity.WARNING` inside `configuration { validation { } }`.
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
	/** The severity of the diagnostics of this check that don't carry another one, unless [Validation.severities] overrides it. */
	val defaultSeverity: Severity

	/** Kebab-case name used by `# kore:ignore <id>` and in messages, e.g. `undefined-reference`. */
	val id: String

	/** Returns every problem of the pack, in the order they should be reported. */
	fun check(index: PackIndex): List<Diagnostic>
}
