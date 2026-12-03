package io.github.ayfri.kore.validation.checks

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.generated.DEFAULT_PACK_FORMAT
import io.github.ayfri.kore.generated.MINECRAFT_VERSION
import io.github.ayfri.kore.validation.Diagnostic
import io.github.ayfri.kore.validation.DiagnosticLocation
import io.github.ayfri.kore.validation.PackCheck
import io.github.ayfri.kore.validation.PackIndex
import io.github.ayfri.kore.validation.ResourceKinds
import io.github.ayfri.kore.validation.Severity
import io.github.ayfri.kore.validation.ValidatedFunction
import io.github.ayfri.kore.validation.utils.PACK_MCMETA
import io.github.ayfri.kore.validation.utils.SyntaxFailure

private const val CONTINUED_AT_END = "the last line ends with `\\`, with no line to continue it, the game drops the whole function"

/** Whether the file of this function ends on a continued line. The empty line after a final line break isn't a line of the file. */
private fun ValidatedFunction.isContinuedAtEnd(): Boolean {
	val fileLines = if (lines.lastOrNull()?.isEmpty() == true) lines.dropLast(1) else lines
	return fileLines.lastOrNull()?.trim()?.endsWith('\\') == true
}

private fun SyntaxFailure.message(): String {
	val alternatives = if (expected.size == 1) expected.single() else "${expected.dropLast(1).joinToString()} or ${expected.last()}"
	val actual = when {
		found.isNotEmpty() -> "`$found`"
		isAtEnd -> "the end of the line"
		else -> "a space"
	}
	val advice = when {
		column == 1 && found.startsWith("//") -> ", a comment starts with `#`"
		column == 1 && found.startsWith('/') -> ", a command in a function doesn't start with `/`"
		else -> hint
	}
	return "column $column: expected $alternatives, found $actual$advice"
}

/** The report about a pack made for other versions of the game, `null` when its [packMcMeta] may be for the targeted one. */
private fun CommandSyntaxCheck.otherVersionDiagnostic(packMcMeta: String): Diagnostic? {
	val formats = supportedDataFormats(packMcMeta) ?: return null
	val current = DataPack.DEFAULT_PACK_FORMAT.major
	if (current in formats) return null

	return Diagnostic(
		this,
		DiagnosticLocation(PACK_MCMETA, ResourceKinds.ROOT_FILE),
		"declares data formats ${formats.first}-${formats.last}, which don't include $current (Minecraft $MINECRAFT_VERSION), " +
			"so the command syntax isn't checked",
		Severity.INFO,
	)
}

/**
 * Reports a command the command tree of the game can't read, which makes the game drop the whole function when it loads, and a
 * function whose last line is continued with `\`. The column counts in the line with its continuations joined and its indent
 * removed.
 *
 * Macro lines are never reported: a `$(variable)` stands for anything. A command word the game doesn't have, at the root or after
 * `run`, is left to [UnknownCommandCheck] since a mod adds commands, but the rest of that line is still read when the command is known,
 * and a leading `/` or `//` is reported. A pack whose `pack.mcmeta` declares data formats without the targeted one gets a single
 * [Severity.INFO] diagnostic instead.
 *
 * ```
 * addLine("scoreboard player add @s o 1")
 * // column 12: expected `objectives` or `players`, found `player`, did you mean `players`?
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
data object CommandSyntaxCheck : PackCheck {
	override val defaultSeverity = Severity.ERROR
	override val id = "command-syntax"

	override fun check(index: PackIndex): List<Diagnostic> {
		index.packMcMeta?.let { otherVersionDiagnostic(it) }?.let { return listOf(it) }

		return index.functionLines.mapNotNull { (function, line, parsed) ->
			val isContinuedAtEnd = line === function.logicalLines.last() && function.isContinuedAtEnd()
			val message = if (isContinuedAtEnd) CONTINUED_AT_END else parsed.failure?.takeUnless { it.isUnknownCommand }?.message()
			message?.let { Diagnostic(this, DiagnosticLocation(function.id, ResourceKinds.FUNCTION, line.number), it) }
		}
	}
}
