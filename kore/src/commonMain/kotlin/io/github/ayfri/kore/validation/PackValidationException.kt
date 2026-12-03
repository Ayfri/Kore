package io.github.ayfri.kore.validation

/**
 * Thrown before a pack is written when a check reports an [Severity.ERROR] [Diagnostic].
 *
 * @property packName the name of the pack that failed
 * @property diagnostics every error
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
class PackValidationException(val packName: String, val diagnostics: List<Diagnostic>) : IllegalStateException(buildString {
	appendLine("Datapack '$packName' failed validation with ${diagnostics.size} problem(s):")
	diagnostics.forEach { appendLine(it) }
	append("Put `# kore:ignore <check>` above a line, add the namespaces of other packs to `externalNamespaces` or their folders to `knownPacks`, ")
	append("or change the check in `configuration { validation { } }`.")
})
