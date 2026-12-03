package io.github.ayfri.kore.validation.checks

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.generated.DEFAULT_PACK_FORMAT
import io.github.ayfri.kore.generated.MINECRAFT_VERSION
import io.github.ayfri.kore.validation.Diagnostic
import io.github.ayfri.kore.validation.PackCheck
import io.github.ayfri.kore.validation.PackIndex
import io.github.ayfri.kore.validation.Severity
import io.github.ayfri.kore.validation.utils.VanillaIds
import io.github.ayfri.kore.validation.utils.didYouMean

/**
 * A `minecraft:` id, or one without a namespace, that the game doesn't have, where only a block, an item, an entity type or a mob
 * effect can be: a `#tag` of these registries that neither the game, the pack nor a known pack defines. Ids of other namespaces
 * are never reported, and neither is a pack whose `pack.mcmeta` declares data formats without the targeted one. Off by default, turn it on with
 * `this[UnknownVanillaIdCheck] = Severity.WARNING`.
 *
 * The ids are read from the `block_state`, `block_predicate`, `item_stack` and `item_predicate` arguments of commands (not from
 * the components or NBT after them), from the `type` of selectors, from the entity types and mob effects of `summon` and `effect`,
 * from the entries of block, item and entity type tags, from the items of loot tables and recipes, and from the `block` of
 * `block_state_property` conditions. User data (`components`, `custom_data`, `tag`) isn't read.
 *
 * ```
 * addLine("setblock ~ ~ ~ minecraft:grass_blokc")
 * // uses the block `minecraft:grass_blokc`, which doesn't exist in Minecraft 26.3, did you mean `minecraft:grass_block`?
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
data object UnknownVanillaIdCheck : PackCheck {
	override val defaultSeverity = Severity.OFF
	override val id = "unknown-vanilla-id"

	override fun check(index: PackIndex): List<Diagnostic> {
		val formats = index.packMcMeta?.let(::supportedDataFormats)
		if (formats != null && DataPack.DEFAULT_PACK_FORMAT.major !in formats) return emptyList()

		val candidates = mutableMapOf<String, List<String>>()

		return index.registryIds.mapNotNull { (id, location) ->
			val isTag = id.kind.startsWith("tags/")
			val shown = "${if (isTag) "#" else ""}minecraft:${id.path}"
			if (id.path in VanillaIds[id.kind] || isTag && index.isDefined(id.kind, "minecraft:${id.path}")) return@mapNotNull null

			val hint = didYouMean(shown, candidates.getOrPut(id.kind) {
				VanillaIds[id.kind].map { "${if (isTag) "#" else ""}minecraft:$it" }
			})
			val label = id.kind.removePrefix("tags/").replace('_', ' ') + if (isTag) " tag" else ""
			Diagnostic(this, location, "uses the $label `$shown`, which doesn't exist in Minecraft $MINECRAFT_VERSION$hint")
		}
	}
}
