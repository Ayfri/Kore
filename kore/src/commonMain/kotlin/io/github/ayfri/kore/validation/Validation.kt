package io.github.ayfri.kore.validation

import io.github.ayfri.kore.Configuration
import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.PackFiles
import io.github.ayfri.kore.generation.parsePackFilePath
import io.github.ayfri.kore.generation.readPackFiles
import io.github.ayfri.kore.packFiles
import io.github.ayfri.kore.utils.KoreLogger
import io.github.ayfri.kore.validation.checks.CommandSyntaxCheck
import io.github.ayfri.kore.validation.checks.InvalidJsonCheck
import io.github.ayfri.kore.validation.checks.InvalidPathCheck
import io.github.ayfri.kore.validation.checks.MacroCheck
import io.github.ayfri.kore.validation.checks.MergedPackCheck
import io.github.ayfri.kore.validation.checks.OutdatedShapeCheck
import io.github.ayfri.kore.validation.checks.PackMcMetaCheck
import io.github.ayfri.kore.validation.checks.UndeclaredSymbolCheck
import io.github.ayfri.kore.validation.checks.UndefinedReferenceCheck
import io.github.ayfri.kore.validation.checks.UnknownCommandCheck
import io.github.ayfri.kore.validation.checks.UnknownVanillaIdCheck
import io.github.ayfri.kore.validation.checks.UnreachableCodeCheck
import io.github.ayfri.kore.validation.utils.PACK_MCMETA
import io.github.ayfri.kore.validation.utils.isValidatedFile
import io.github.ayfri.kore.validation.utils.packIndexOfFiles
import kotlinx.io.files.Path

/**
 * Pack validation settings, enabled by default: the checks run over the files about to be written and log what they find as
 * warnings. With [mode] at [Severity.ERROR], a problem stops the build with a [PackValidationException], instead of leaving a file
 * the game silently drops at `/reload`.
 *
 * Every rule has the same three modes, [Severity.ERROR], [Severity.WARNING] or [Severity.OFF]: [mode] for all of them, or
 * `this[Check] = mode` for one. A rule that is opt-in is one whose [PackCheck.defaultSeverity] is [Severity.OFF], [mode] leaves it off.
 *
 * ```
 * configuration {
 *     validation {
 *         mode = Severity.ERROR                            // every rule fails the build
 *         this[UndefinedReferenceCheck] = Severity.WARNING // except this one
 *         this[InvalidPathCheck] = Severity.OFF            // turn a rule off, like `this -= InvalidPathCheck`
 *         this[UnknownVanillaIdCheck] = Severity.WARNING   // turn an opt-in rule on
 *         this += MyCheck                                  // add your own
 *         externalNamespaces += "bs"
 *         knownPacks += Path("libs/bookshelf.zip")
 *     }
 * }
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 *
 * @property checks the checks, in order, defaulting to every built-in one, those whose default severity is [Severity.OFF] included
 * @property enabled whether the checks run when the pack is written
 * @property externalNamespaces namespaces of other packs this pack adds files to, never reported as missing
 * @property knownPacks folders or `.zip` files of other packs whose ids count as defined, e.g. a library installed next to the pack
 * @property mode the mode of every check that is on by default and not given its own in [severities]
 * @property severities the severity of a check by [PackCheck.id]: [Severity.OFF] skips the check, another one replaces the
 * [PackCheck.defaultSeverity] on the diagnostics that carry it, which is all of them for a check whose default is [Severity.OFF]
 */
data class Validation(
	val checks: MutableList<PackCheck> = defaultChecks(),
	var enabled: Boolean = true,
	val externalNamespaces: MutableSet<String> = mutableSetOf(),
	val knownPacks: MutableList<Path> = mutableListOf(),
	var mode: Severity = Severity.WARNING,
	val severities: MutableMap<String, Severity> = mutableMapOf(),
) {
	/** Appends a custom check, running after the ones already registered, unless it is one of them. */
	operator fun plusAssign(check: PackCheck) {
		if (check !in checks) checks += check
	}

	/** Removes a check, by identity or by [PackCheck.id], which is the same as `this[check] = Severity.OFF`. */
	operator fun minusAssign(check: PackCheck) {
		checks.removeAll { it == check || it.id == check.id }
	}

	/**
	 * Sets the mode of [check]: [Severity.OFF] skips it, another severity reports the diagnostics of [check] that carry its
	 * [PackCheck.defaultSeverity] with it, which is all of them for an opt-in check whose default is [Severity.OFF]. The ones a check
	 * gives another severity on purpose keep it, so `this[CommandSyntaxCheck] = Severity.ERROR` leaves its `INFO` remarks alone.
	 *
	 * ```
	 * this[UnknownVanillaIdCheck] = Severity.WARNING // runs, its diagnostics are warnings
	 * this[MacroCheck] = Severity.OFF                // doesn't run
	 * ```
	 */
	operator fun set(check: PackCheck, severity: Severity) {
		severities[check.id] = severity
	}

	companion object {
		fun defaultChecks(): MutableList<PackCheck> = mutableListOf(
			CommandSyntaxCheck,
			InvalidJsonCheck,
			InvalidPathCheck,
			MacroCheck,
			MergedPackCheck,
			OutdatedShapeCheck,
			PackMcMetaCheck,
			UndeclaredSymbolCheck,
			UndefinedReferenceCheck,
			UnknownCommandCheck,
			UnknownVanillaIdCheck,
			UnreachableCodeCheck,
		)

		/**
		 * Validates a pack that wasn't built with Kore, read from a folder or a `.zip` at [path], and returns the diagnostics. The
		 * checks are the ones of [defaultChecks], tuned by [block] like `configuration { validation { } }`.
		 *
		 * ```
		 * Validation.validatePack(Path("downloads/some_pack.zip")) { externalNamespaces += "lib" }
		 * ```
		 *
		 * The `data` folder is checked, and what the overlays listed in `pack.mcmeta` define counts as defined without being checked.
		 * A pack nested in a folder (`repo-main/data/...`) is found. `# kore:ignore <id>` above a line and `# kore:ignore-file <id>`
		 * among the blank and comment lines opening a function silence a check. Synchronous: only where there is a real filesystem, JVM and Node.js.
		 * In the browser, give the files to the overload taking a map.
		 *
		 * Docs: https://kore.ayfri.com/docs/guides/validation
		 *
		 * @throws kotlinx.io.files.FileNotFoundException when nothing exists at [path]
		 */
		fun validatePack(path: Path, block: Validation.() -> Unit = {}) = validatePack(readPackFiles(path, ::isValidatedFile), block)

		/** Validates the pack at the folder or `.zip` [path], like the overload taking a [Path]. */
		fun validatePack(path: String, block: Validation.() -> Unit = {}) = validatePack(Path(path), block)

		/**
		 * Validates a pack given as its files, a map from the path of each file from the root of the pack to its content.
		 *
		 * ```
		 * Validation.validatePack(mapOf("data/my_pack/function/main.mcfunction" to "function my_pack:missing"))
		 * // [undefined-reference] function my_pack:main, line 1: uses the function `my_pack:missing`, which the pack never defines
		 * ```
		 */
		fun validatePack(files: Map<String, String>, block: Validation.() -> Unit = {}) =
			Validation().apply(block).collect(PackFiles(files, emptyMap()))
	}
}

/** Tunes the validation of this configuration, which is enabled by default, on top of what an earlier call set. */
fun Configuration.validation(block: Validation.() -> Unit) {
	validation.block()
}

/**
 * Runs every check of [Configuration.validation] over the files the pack would write now and returns the diagnostics, in check order
 * then location order, whatever [Validation.enabled] says. It runs no optimization pass, logs nothing and throws nothing.
 *
 * ```
 * dataPack("my_pack") { function("main") { addLine("$say hi") } }.validate()
 * // [macro] function my_pack:main, line 1: starts with `$` but uses no `$(variable)`, the game drops the whole function
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
fun DataPack.validate() = configuration.validation.collect(packFiles())

/**
 * Validates the files about to be written: logs every diagnostic at its severity and throws a [PackValidationException] holding
 * the errors. [mergedPacks] are the packs merged into the pack as it is written, their ids count as defined.
 */
internal fun DataPack.runValidation(packFiles: PackFiles = packFiles(), mergedPacks: List<Path> = emptyList()) {
	val validation = configuration.validation
	if (!validation.enabled) return

	val diagnostics = validation.collect(packFiles, mergedPacks)
	diagnostics.forEach {
		when (it.severity) {
			Severity.ERROR -> KoreLogger.error(it.toString())
			Severity.INFO -> KoreLogger.info(it.toString())
			else -> KoreLogger.warn(it.toString())
		}
	}

	val errors = diagnostics.filter { it.severity == Severity.ERROR }
	if (errors.isNotEmpty()) throw PackValidationException(name, errors)
}

private fun Validation.collect(packFiles: PackFiles, mergedPacks: List<Path> = emptyList()): List<Diagnostic> {
	val merged = mergedPacks.map { it.name to readPackFiles(it, ::isValidatedFile) }
	val known = knownPacks.map { readPackFiles(it, ::isValidatedFile) } + merged.map { it.second }
	val index = packIndexOfFiles(packFiles.files, externalNamespaces, known, merged)
	val suppressed = packFiles.suppressed.mapNotNull { (path, ids) -> parsePackFilePath(path)?.let { DiagnosticLocation(it.id, it.folder) to ids } }.toMap()

	return checks
		.filter { modeOf(it) != Severity.OFF }
		.flatMap { check ->
			val mode = modeOf(check)
			runCatching { check.check(index).map { if (it.severity == check.defaultSeverity) it.copy(severity = mode) else it } }
				.getOrElse { listOf(it.asDiagnostic(check)) }
		}
		.filterNot { it.isSuppressed(index, suppressed[it.location.copy(line = null)].orEmpty()) }
}

private fun Validation.modeOf(check: PackCheck) = severities[check.id] ?: if (check.defaultSeverity == Severity.OFF) Severity.OFF else mode

/** A check that throws must not abort the build it is only there to inspect, so its crash is one warning that no override changes. */
private fun Throwable.asDiagnostic(check: PackCheck) = Diagnostic(
	check,
	DiagnosticLocation(PACK_MCMETA, ResourceKinds.ROOT_FILE),
	"check crashed: ${message ?: this::class.simpleName}",
	Severity.WARNING,
)

/** A trimmed `# kore:ignore <ids>` line, the ids being its first group. */
internal val ignoreComment = Regex("""#\s*kore:ignore\s+(.+)""")
private val ignoreFile = Regex("""#\s*kore:ignore-file\s+(.+)""")
private val debugStartMarker = Regex("""^tellraw @a .*Running function """)
private val ignoreSeparator = Regex("""[\s,]+""")

private fun ignoredIds(line: String, comment: Regex) = comment.matchEntire(line.trim())?.groupValues?.get(1)?.split(ignoreSeparator).orEmpty()

/**
 * Whether this diagnostic is silenced by [suppressed], the ids `suppress(...)` names for its file, by a `# kore:ignore-file <id>`
 * comment among the blank and `#` lines opening its function (after the start marker of a debug function), or by a
 * `# kore:ignore <id>` comment on the line above it.
 */
private fun Diagnostic.isSuppressed(index: PackIndex, suppressed: Set<String>): Boolean {
	if (check.id in suppressed) return true

	val function = index.functionsById[location.id]?.takeIf { location.kind == ResourceKinds.FUNCTION } ?: return false
	if (function.lines.dropWhile(debugStartMarker::containsMatchIn).takeWhile { it.isBlank() || it.trim().startsWith('#') }.any { check.id in ignoredIds(it, ignoreFile) }) return true

	val lineAbove = location.line?.let { function.lines.getOrNull(it - 2) } ?: return false
	return check.id in ignoredIds(lineAbove, ignoreComment)
}
