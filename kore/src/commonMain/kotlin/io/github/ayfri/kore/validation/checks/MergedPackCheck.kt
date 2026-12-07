package io.github.ayfri.kore.validation.checks

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.pack.PackMCMeta
import io.github.ayfri.kore.pack.formatRangeString
import io.github.ayfri.kore.pack.isCompatibleWith
import io.github.ayfri.kore.validation.Diagnostic
import io.github.ayfri.kore.validation.DiagnosticLocation
import io.github.ayfri.kore.validation.PackCheck
import io.github.ayfri.kore.validation.PackIndex
import io.github.ayfri.kore.validation.ResourceKinds
import io.github.ayfri.kore.validation.Severity
import io.github.ayfri.kore.validation.utils.PACK_MCMETA

/**
 * A pack given to `mergeWithPacks` whose data formats don't overlap the ones of the pack: Kore skips it, so none of its files end
 * up in the output.
 *
 * ```
 * dataPack("my_pack") { }.generate { mergeWithPacks(Path("old_pack")) } // reported when old_pack targets other versions
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
data object MergedPackCheck : PackCheck {
	override val defaultSeverity = Severity.WARNING
	override val id = "merged-pack"

	override fun check(index: PackIndex): List<Diagnostic> {
		if (index.mergedPacks.isEmpty()) return emptyList()
		val own = index.packMcMeta?.let(::packSection) ?: return emptyList()

		return index.mergedPacks.mapNotNull { (name, content) ->
			val other = content?.let(::packSection) ?: return@mapNotNull null
			Diagnostic(
				this,
				DiagnosticLocation(PACK_MCMETA, ResourceKinds.ROOT_FILE),
				"merges `$name`, whose formats ${other.formatRangeString()} don't overlap ${own.formatRangeString()}, so it is skipped",
			).takeUnless { own.isCompatibleWith(other) }
		}
	}

	private fun packSection(content: String) = DataPack.jsonFormat.decodeFromString(PackMCMeta.serializer(), content).pack
}
