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
import io.github.ayfri.kore.validation.utils.PACK_MCMETA

/**
 * A `pack.mcmeta` whose data formats don't include the one of the Minecraft version Kore targets, so the game lists the pack as
 * incompatible.
 *
 * ```
 * Validation.validatePack(Path("downloads/old_pack.zip"))
 * // [target-version] file pack.mcmeta: declares data formats 48-48, which don't include 121 (Minecraft 26.3), so the game lists the pack as incompatible
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
data object TargetVersionCheck : PackCheck {
	override val defaultSeverity = Severity.WARNING
	override val id = "target-version"

	override fun check(index: PackIndex) = listOfNotNull(
		index.otherVersionFormats?.let { formats ->
			Diagnostic(
				this,
				DiagnosticLocation(PACK_MCMETA, ResourceKinds.ROOT_FILE),
				"declares data formats ${formats.first}-${formats.last}, which don't include ${DataPack.DEFAULT_PACK_FORMAT.major} " +
					"(Minecraft $MINECRAFT_VERSION), so the game lists the pack as incompatible",
			)
		}
	)
}
