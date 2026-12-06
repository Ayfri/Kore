package io.github.ayfri.kore.validation.checks

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.generated.DEFAULT_PACK_FORMAT
import io.github.ayfri.kore.validation.Diagnostic
import io.github.ayfri.kore.validation.PackCheck
import io.github.ayfri.kore.validation.PackIndex
import io.github.ayfri.kore.validation.Severity

/**
 * SNBT written by hand in a command, in a shape older versions read and the targeted one doesn't, which the command tree alone
 * accepts:
 * - an inline item modifier or predicate, in a command or nested in an inline loot table, without `type` (named `function` and
 *   `condition` before): the game doesn't load the function, nor a function tag listing it;
 * - the block state of an entity or a block entity (`block_state`, `BlockState`, `DisplayState`, `blockState`...) written as
 *   `{Name, Properties}` instead of `{id, properties}`: the game loads it as air and only logs it.
 *
 * The commands of `run_command` click events are read too. A pack whose `pack.mcmeta` declares data formats without the targeted
 * one is never reported.
 *
 * ```
 * addLine("""item modify entity @s weapon.mainhand {function:"minecraft:set_count",count:1}""")
 * // writes an inline item modifier with `function` instead of `type`, so Minecraft 26.3 doesn't load the function
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
data object OutdatedShapeCheck : PackCheck {
	override val defaultSeverity = Severity.ERROR
	override val id = "outdated-shape"

	override fun check(index: PackIndex): List<Diagnostic> {
		val formats = index.packMcMeta?.let(::supportedDataFormats)
		if (formats != null && DataPack.DEFAULT_PACK_FORMAT.major !in formats) return emptyList()

		return index.outdatedShapes.map { (message, location) -> Diagnostic(this, location, message) }.distinct()
	}
}
