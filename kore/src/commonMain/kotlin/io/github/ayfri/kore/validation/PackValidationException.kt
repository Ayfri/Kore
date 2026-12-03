package io.github.ayfri.kore.validation

/**
 * Thrown before a pack is written when a check reports a [Diagnostic] at or above [Validation.failOn].
 *
 * @property packName the name of the pack that failed
 * @property diagnostics every diagnostic that reached [Validation.failOn]
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
class PackValidationException(val packName: String, val diagnostics: List<Diagnostic>) : IllegalStateException(buildString {
	appendLine("Datapack '$packName' failed validation with ${diagnostics.size} problem(s):")
	diagnostics.forEach { appendLine(it) }
	append("Put `# kore:ignore <check>` above a line, or change the check in `configuration { validation { } }`.")
})
