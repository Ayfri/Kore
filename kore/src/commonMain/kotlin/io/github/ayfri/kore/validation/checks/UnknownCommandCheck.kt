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

/**
 * A command word the game doesn't have, at the start of a line or after a `run`, with the closest command when one is near. Off by
 * default since a mod adds commands: a server without mods turns it on with `this[UnknownCommandCheck] = Severity.ERROR`. The rest of
 * a line whose command is known is read by [CommandSyntaxCheck], which also reports a leading `/`. A pack whose `pack.mcmeta` declares
 * data formats without the targeted one is never reported.
 *
 * ```
 * addLine("tellrw @a \"x\"")
 * // column 1: unknown command `tellrw` in Minecraft 26.3, did you mean `tellraw`?
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
data object UnknownCommandCheck : PackCheck {
	override val defaultSeverity = Severity.OFF
	override val id = "unknown-command"

	override fun check(index: PackIndex): List<Diagnostic> {
		val formats = index.packMcMeta?.let(::supportedDataFormats)
		if (formats != null && DataPack.DEFAULT_PACK_FORMAT.major !in formats) return emptyList()

		return index.functionLines.mapNotNull { (function, line, parsed) ->
			val failure = parsed.failure?.takeIf { it.isUnknownCommand } ?: return@mapNotNull null
			val message = "column ${failure.column}: unknown command `${failure.found}` in Minecraft $MINECRAFT_VERSION${failure.hint}"
			Diagnostic(this, DiagnosticLocation(function.id, ResourceKinds.FUNCTION, line.number), message)
		}
	}
}
