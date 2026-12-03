package io.github.ayfri.kore.validation

import io.github.ayfri.kore.Configuration
import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.generation.readPackFiles
import io.github.ayfri.kore.utils.KoreLogger
import io.github.ayfri.kore.validation.checks.AdvancementReferenceCheck
import io.github.ayfri.kore.validation.checks.BrokenFunctionTagCheck
import io.github.ayfri.kore.validation.checks.CommandSyntaxCheck
import io.github.ayfri.kore.validation.checks.InvalidJsonCheck
import io.github.ayfri.kore.validation.checks.InvalidPathCheck
import io.github.ayfri.kore.validation.checks.MacroLineWithoutVariableCheck
import io.github.ayfri.kore.validation.checks.MissingMacroArgumentCheck
import io.github.ayfri.kore.validation.checks.PackMcMetaCheck
import io.github.ayfri.kore.validation.checks.UndeclaredSymbolCheck
import io.github.ayfri.kore.validation.checks.UndefinedFunctionCheck
import io.github.ayfri.kore.validation.checks.UndefinedResourceCheck
import io.github.ayfri.kore.validation.checks.VariableOutsideMacroLineCheck
import io.github.ayfri.kore.validation.utils.isValidatedFile
import io.github.ayfri.kore.validation.utils.packIndexOfFiles
import io.github.ayfri.kore.validation.utils.toPackIndex
import kotlinx.io.files.Path

/**
 * Pack validation settings, enabled by default: the checks run over the finished pack and a diagnostic at or above [failOn]
 * stops the build with a [PackValidationException], instead of leaving a file the game silently drops at `/reload`.
 *
 * ```
 * configuration {
 *     validation {
 *         this -= InvalidPathCheck                       // drop a check
 *         this[UndefinedResourceCheck] = Severity.WARNING // change its severity
 *         this += MyCheck                                // add one
 *         externalNamespaces += "bs"
 *     }
 * }
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 *
 * @property checks the checks to run, in order, defaulting to every built-in one
 * @property enabled whether the checks run when the pack is written
 * @property externalNamespaces namespaces of other packs this pack adds files to, never reported as missing
 * @property failOn the lowest severity that fails the build, the diagnostics below it are logged
 * @property severities the severity of a check by [PackCheck.id], replacing its [PackCheck.defaultSeverity]
 */
data class Validation(
	var checks: MutableList<PackCheck> = defaultChecks(),
	var enabled: Boolean = true,
	var externalNamespaces: MutableSet<String> = mutableSetOf(),
	var failOn: Severity = Severity.ERROR,
	val severities: MutableMap<String, Severity> = mutableMapOf(),
) {
	/** Appends a custom check, running after the ones already registered. */
	operator fun plusAssign(check: PackCheck) {
		checks += check
	}

	/** Removes a check, by identity or by [PackCheck.id]. */
	operator fun minusAssign(check: PackCheck) {
		checks.removeAll { it == check || it.id == check.id }
	}

	/** Reports every diagnostic of [check] with [severity], whatever its own. */
	operator fun set(check: PackCheck, severity: Severity) {
		severities[check.id] = severity
	}

	/** The severity set for [check], else its [PackCheck.defaultSeverity]. A check can give a single diagnostic a lower one. */
	fun severityOf(check: PackCheck) = severities[check.id] ?: check.defaultSeverity

	companion object {
		fun defaultChecks(): MutableList<PackCheck> = mutableListOf(
			AdvancementReferenceCheck,
			BrokenFunctionTagCheck,
			CommandSyntaxCheck,
			InvalidJsonCheck,
			InvalidPathCheck,
			MacroLineWithoutVariableCheck,
			MissingMacroArgumentCheck,
			PackMcMetaCheck,
			UndeclaredSymbolCheck,
			UndefinedFunctionCheck,
			UndefinedResourceCheck,
			VariableOutsideMacroLineCheck,
		)

		/**
		 * Validates a pack that wasn't built with Kore, read from a folder or a `.zip` at [path], and returns the diagnostics. The
		 * checks are the ones of [defaultChecks], tuned by [block] like `configuration { validation { } }`.
		 *
		 * ```
		 * Validation.validateExternalPack(Path("downloads/some_pack.zip")) { externalNamespaces += "lib" }
		 * ```
		 *
		 * The `data` folder is checked, and what the overlays listed in `pack.mcmeta` define counts as defined without being checked.
		 * A pack nested in a folder (`repo-main/data/...`) is found. `# kore:ignore <id>` above a line and `# kore:ignore-file <id>`
		 * on the first line of a function silence a check. Synchronous: only where there is a real filesystem, JVM and Node.js.
		 * In the browser, give the files to the overload taking a map.
		 *
		 * Docs: https://kore.ayfri.com/docs/guides/validation
		 *
		 * @throws kotlinx.io.files.FileNotFoundException when nothing exists at [path]
		 */
		fun validateExternalPack(path: Path,block: Validation.() -> Unit = {}) = validateExternalPack(readPackFiles(path, ::isValidatedFile), block)

		/**
		 * Validates a pack given as its files, a map from the path of each file from the root of the pack to its content.
		 *
		 * ```
		 * Validation.validateExternalPack(mapOf("data/my_pack/function/main.mcfunction" to "function my_pack:missing"))
		 * // [undefined-function] function my_pack:main, line 1: calls `my_pack:missing`, which the pack never defines
		 * ```
		 */
		fun validateExternalPack(files: Map<String, String>, block: Validation.() -> Unit = {}): List<Diagnostic> {
			val validation = Validation().apply(block)
			return validation.collect(packIndexOfFiles(files, isComplete = true, externalNamespaces = validation.externalNamespaces))
		}
	}
}

/** Tunes the validation of this configuration, which is enabled by default. */
fun Configuration.validation(block: Validation.() -> Unit) {
	validation = Validation().apply(block)
}

/**
 * Runs every check of [Configuration.validation] over the pack as it is now and returns the diagnostics, in check order then
 * location order, whatever [Validation.enabled] says. It runs no optimization pass, logs nothing and throws nothing.
 *
 * ```
 * dataPack("my_pack") { function("main") { addLine("$say hi") } }.validate()
 * // [macro-line-without-variable] function my_pack:main, line 1: starts with `$` but uses no `$(variable)`, the game drops the whole function
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
fun DataPack.validate() = collectDiagnostics(isComplete = true)

/**
 * Validates the pack before it is written: logs the diagnostics below [Validation.failOn] and throws a [PackValidationException]
 * listing those that reach it. [isComplete] is `false` when files are merged into the pack afterwards, which turns off the
 * reference checks.
 */
internal fun DataPack.runValidation(isComplete: Boolean = true) {
	val validation = configuration.validation
	if (!validation.enabled) return

	val (failing, logged) = collectDiagnostics(isComplete).partition { it.severity >= validation.failOn }
	logged.forEach { if (it.severity == Severity.INFO) KoreLogger.info(it.toString()) else KoreLogger.warn(it.toString()) }
	if (failing.isNotEmpty()) throw PackValidationException(name, failing)
}

private fun DataPack.collectDiagnostics(isComplete: Boolean) = configuration.validation.collect(toPackIndex(isComplete))

private fun Validation.collect(index: PackIndex) = checks
	.flatMap { it.check(index) }
	.map { diagnostic -> severities[diagnostic.check.id]?.let { diagnostic.copy(severity = it) } ?: diagnostic }
	.filterNot { it.isSuppressed(index) }

/** A trimmed `# kore:ignore <ids>` line, the ids being its first group. */
internal val ignoreComment = Regex("""#\s*kore:ignore\s+(.+)""")
private val ignoreSeparator = Regex("""[\s,]+""")

/** Whether the function of this diagnostic suppresses its check, or the line above it is a `# kore:ignore <id>` comment naming it. */
private fun Diagnostic.isSuppressed(index: PackIndex): Boolean {
	val function = index.functionsById[location.id]?.takeIf { location.kind == ResourceKinds.FUNCTION } ?: return false
	if (check.id in function.suppressedChecks) return true

	val lineAbove = location.line?.let { function.lines.getOrNull(it - 2) } ?: return false
	return check.id in ignoreComment.matchEntire(lineAbove.trim())?.groupValues?.get(1)?.split(ignoreSeparator).orEmpty()
}
