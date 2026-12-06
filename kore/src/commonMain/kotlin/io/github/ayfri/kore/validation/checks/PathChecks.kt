package io.github.ayfri.kore.validation.checks

import io.github.ayfri.kore.optimization.utils.namespacePattern
import io.github.ayfri.kore.optimization.utils.pathPattern
import io.github.ayfri.kore.validation.Diagnostic
import io.github.ayfri.kore.validation.DiagnosticLocation
import io.github.ayfri.kore.validation.PackCheck
import io.github.ayfri.kore.validation.PackIndex
import io.github.ayfri.kore.validation.Severity

/**
 * A namespace or a path of a function or a resource with a character outside `a-z 0-9 _ . -` (and `/` in a path): the game
 * skips the file without a word at `/reload`.
 *
 * ```
 * function("Bad Name") // reported, a space and an uppercase letter
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
data object InvalidPathCheck : PackCheck {
	override val defaultSeverity = Severity.ERROR
	override val id = "invalid-path"

	override fun check(index: PackIndex) = index.definedIds.flatMap { (kind, ids) ->
		ids.flatMap { resourceId ->
			val namespace = resourceId.substringBefore(':', "minecraft")
			val path = resourceId.substringAfter(':')
			val location = DiagnosticLocation(resourceId, kind)

			listOfNotNull(
				Diagnostic(this, location, "namespace `$namespace` has characters outside `a-z 0-9 _ . -`, the game skips the file")
					.takeIf { !namespacePattern.matches(namespace) },
				Diagnostic(this, location, "path `$path` has characters outside `a-z 0-9 _ . - /`, the game skips the file")
					.takeIf { !pathPattern.matches(path) },
			)
		}
	}
}
