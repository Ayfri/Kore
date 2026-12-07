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
 * The ways a `$(variable)` goes wrong:
 * - a line starting with `$` is a macro line and needs at least one `$(variable)`, else the game drops the whole function,
 * - a call of a macro function without arguments (`function`, `execute if function` or `schedule function` without a compound
 *   or `with`) fails in game, and so does a macro function listed, directly or through nested tags, in a function tag called that
 *   way or in `#minecraft:load` or `#minecraft:tick`, which the game runs without arguments,
 * - a call of a macro function with a literal compound that lacks one of its variables does nothing in game. Calls with arguments
 *   from data (`with storage ...`) or with a macro in a key aren't checked,
 * - a `$(variable)` only expands on a line starting with `$`, anywhere else it stays as plain text in the command. It is only a
 *   [Severity.WARNING] since the command works, and the plain text can be wanted, e.g. a template kept in a storage.
 *
 * ```
 * addLine("$say hi") // reported
 * addLine("say $(name)") // warning
 * addLine("function my_pack:greet {name:\"Steve\"}") // reported when greet.mcfunction is `$say hello $(name) $(title)`
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
data object MacroCheck : PackCheck {
	override val defaultSeverity = Severity.ERROR
	override val id = "macro"

	override fun check(index: PackIndex): List<Diagnostic> {
		val variablesByFunction = mutableMapOf<String, Set<String>>()

		fun variablesOf(function: ValidatedFunction) = variablesByFunction.getOrPut(function.id) {
			function.logicalLines.filter { it.text.startsWith('$') }
				.flatMap { Macros.macroPattern.findAll(it.text).map { match -> match.value.substring(2, match.value.length - 1) } }
				.toSet()
		}

		fun macroFunctionsOf(tag: String) = index.functionsOfTag(tag).filter { index.functionsById[it]?.let(::variablesOf).orEmpty().isNotEmpty() }

		val hooks = listOf("minecraft:load", "minecraft:tick").flatMap { tag ->
			macroFunctionsOf(tag).map {
				Diagnostic(this, DiagnosticLocation(tag, ResourceKinds.FUNCTION_TAG), "`#$tag` runs the macro function `$it` without arguments, the call fails", defaultSeverity)
			}
		}

		return index.functionLines.flatMap { (function, line, parsed) ->
			val text = line.text
			val location = DiagnosticLocation(function.id, ResourceKinds.FUNCTION, line.number)
			val variable = Macros.macroPattern.find(text)?.value
			val problems = mutableListOf<Pair<String, Severity>>()

			if (text.startsWith('$') && variable == null) {
				problems += "starts with `\$` but uses no `\$(variable)`, the game drops the whole function" to defaultSeverity
			} else if (variable != null && !text.startsWith('$') && !text.startsWith('#')) {
				problems += "uses `$variable` but doesn't start with `\$`, the variable is written as plain text" to Severity.WARNING
			}

			parsed.references.filter { it.kind == ResourceKinds.FUNCTION_TAG && it.isBare }.forEach { reference ->
				macroFunctionsOf(reference.id).forEach {
					problems += "calls the macro function `$it` of `#${reference.id}` without arguments, the call fails" to defaultSeverity
				}
			}

			parsed.references.filter { it.kind == ResourceKinds.FUNCTION }.forEach { reference ->
				val target = index.functionsById[reference.id] ?: return@forEach
				val variables = variablesOf(target)
				if (reference.isBare && variables.isNotEmpty()) {
					problems += "calls the macro function `${reference.id}` without arguments, the call fails" to defaultSeverity
					return@forEach
				}

				val provided = reference.arguments?.let(::compoundKeys) ?: return@forEach
				val missing = (variables - provided).sorted()

				if (missing.isNotEmpty()) {
					problems += "calls `${reference.id}` without ${missing.joinToString { "`$it`" }}, the call does nothing" to defaultSeverity
				}
			}

			problems.map { (message, severity) -> Diagnostic(this, location, message, severity) }
		} + hooks
	}
}
