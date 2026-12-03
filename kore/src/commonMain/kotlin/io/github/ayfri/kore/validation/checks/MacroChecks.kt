package io.github.ayfri.kore.validation.checks

import io.github.ayfri.kore.functions.Macros
import io.github.ayfri.kore.optimization.utils.Selectors
import io.github.ayfri.kore.validation.Diagnostic
import io.github.ayfri.kore.validation.DiagnosticLocation
import io.github.ayfri.kore.validation.PackCheck
import io.github.ayfri.kore.validation.PackIndex
import io.github.ayfri.kore.validation.ResourceKinds
import io.github.ayfri.kore.validation.Severity
import io.github.ayfri.kore.validation.ValidatedFunction

/** Reports each command of each function for which [messageOf] gives a message, the command being trimmed. */
private fun PackCheck.reportLines(index: PackIndex, messageOf: (String) -> String?) = index.functions.flatMap { function ->
	function.logicalLines.mapNotNull { line ->
		if (line.text.isEmpty() || line.text.startsWith('#')) return@mapNotNull null
		messageOf(line.text)?.let { Diagnostic(this, DiagnosticLocation(function.id, ResourceKinds.FUNCTION, line.number), it) }
	}
}

/** The names of the `$(variable)`s on the macro lines of this function. */
private fun ValidatedFunction.macroVariables() = logicalLines.filter { it.text.startsWith('$') }
	.flatMap { line -> Macros.macroPattern.findAll(line.text).map { it.value.substring(2, it.value.length - 1) } }
	.toSet()

/** The key of a `key:value` entry of a compound, unquoted, or `null` when it can't be read or is itself a macro. */
private fun compoundKey(entry: String): String? {
	val trimmed = entry.trim()
	val quote = trimmed.firstOrNull()?.takeIf { it == '"' || it == '\'' }
	val key = if (quote == null) {
		trimmed.substringBefore(':', "").trim().takeIf { ':' in trimmed }
	} else {
		val end = trimmed.indexOf(quote, 1).takeIf { it > 0 }
		end?.takeIf { trimmed.substring(it + 1).trimStart().startsWith(':') }?.let { trimmed.substring(1, it) }
	}

	return key?.takeIf { "$(" !in it }
}

/** The keys of the literal compound [arguments], or `null` when one can't be read: the call is then left alone. */
private fun compoundKeys(arguments: String): Set<String>? {
	val entries = Selectors.splitArguments(arguments.removeSurrounding("{", "}")) ?: return null
	return entries.map { compoundKey(it) ?: return null }.toSet()
}

/**
 * A line starting with `$` is a macro line and needs at least one `$(variable)`, else the game drops the whole function when it loads.
 *
 * ```
 * addLine("$say hi") // reported
 * addLine("$say $(name)") // fine
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
data object MacroLineWithoutVariableCheck : PackCheck {
	override val defaultSeverity = Severity.ERROR
	override val id = "macro-line-without-variable"

	override fun check(index: PackIndex) = reportLines(index) {
		if (it.startsWith('$') && Macros.macroPattern !in it) "starts with `\$` but uses no `\$(variable)`, the game drops the whole function" else null
	}
}

/**
 * A call of a macro function with a literal compound that lacks one of its `$(variable)`s does nothing in game. Calls with
 * arguments from data (`with storage ...`) or with a macro in a key aren't checked.
 *
 * ```
 * // greet.mcfunction: $say hello $(name) $(title)
 * addLine("function my_pack:greet {name:\"Steve\"}") // reported, `title` is missing
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
data object MissingMacroArgumentCheck : PackCheck {
	override val defaultSeverity = Severity.ERROR
	override val id = "missing-macro-argument"

	override fun check(index: PackIndex): List<Diagnostic> {
		val variablesByFunction = mutableMapOf<String, Set<String>>()

		return index.functionLines.flatMap { (function, line, parsed) ->
			parsed.references.mapNotNull { reference ->
				if (reference.kind != ResourceKinds.FUNCTION) return@mapNotNull null
				val target = index.functionsById[reference.id] ?: return@mapNotNull null
				val provided = reference.arguments?.let(::compoundKeys) ?: return@mapNotNull null
				val missing = variablesByFunction.getOrPut(target.id) { target.macroVariables() } - provided

				if (missing.isEmpty()) return@mapNotNull null
				val names = missing.sorted().joinToString { "`$it`" }
				Diagnostic(
					this,
					DiagnosticLocation(function.id, ResourceKinds.FUNCTION, line.number),
					"calls `${reference.id}` without $names, the call does nothing",
				)
			}
		}
	}
}

/**
 * A `$(variable)` only expands on a line starting with `$`, anywhere else it stays as plain text in the command. It is only a
 * warning since the command works, and the plain text can be wanted, e.g. a template kept in a storage.
 *
 * ```
 * addLine("say $(name)") // reported
 * addLine("$say $(name)") // fine
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
data object VariableOutsideMacroLineCheck : PackCheck {
	override val defaultSeverity = Severity.WARNING
	override val id = "variable-outside-macro-line"

	override fun check(index: PackIndex) = reportLines(index) {
		if (it.startsWith('$') || "\$(" !in it) null
		else Macros.macroPattern.find(it)?.let { variable -> "uses `${variable.value}` but doesn't start with `\$`, the variable is written as plain text" }
	}
}
