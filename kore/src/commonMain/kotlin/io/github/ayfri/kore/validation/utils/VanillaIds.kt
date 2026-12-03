package io.github.ayfri.kore.validation.utils

import io.github.ayfri.kore.generated.GeneratedVanillaIds

/**
 * An id of the `minecraft` namespace written where a registry of the game is the only thing that can be.
 *
 * @property kind the registry, `block`, `entity_type`, `item` or `mob_effect`, or its tags as `tags/block`, like a data folder
 * @property path the id without its namespace, and without the `#` of a tag
 */
internal data class RegistryId(val kind: String, val path: String)

private val registryIdPattern = Regex("([a-z0-9_.-]+:)?[a-z0-9_./-]+")

/**
 * The [RegistryId] a [word] of a command or a JSON file names, `null` when it can't be one or isn't in the `minecraft` namespace,
 * which is the only one whose ids are known. A word starting with `#` is a tag of [kind].
 * ```
 * registryId("block", "stone")                  // RegistryId("block", "stone")
 * registryId("block", "#minecraft:mineable/axe") // RegistryId("tags/block", "mineable/axe")
 * registryId("block", "mod:ruby")               // null
 * ```
 */
internal fun registryId(kind: String, word: String): RegistryId? {
	val isTag = word.startsWith('#')
	val id = word.removePrefix("#")
	if (!registryIdPattern.matches(id)) return null

	val path = id.removePrefix("minecraft:")
	return if (':' in path) null else RegistryId(if (isTag) "tags/$kind" else kind, path)
}

/** The ids of the game, by [RegistryId.kind]: the blocks, items, entity types and mob effects, and the tags of the first three. */
internal object VanillaIds {
	private val byKind by lazy {
		mapOf(
			"block" to GeneratedVanillaIds.BLOCK,
			"entity_type" to GeneratedVanillaIds.ENTITY_TYPE,
			"item" to GeneratedVanillaIds.ITEM,
			"mob_effect" to GeneratedVanillaIds.MOB_EFFECT,
			"tags/block" to GeneratedVanillaIds.BLOCK_TAG,
			"tags/entity_type" to GeneratedVanillaIds.ENTITY_TYPE_TAG,
			"tags/item" to GeneratedVanillaIds.ITEM_TAG,
		).mapValues { (_, paths) -> paths.split(' ').toSet() }
	}

	/** The paths of the game for [kind]. */
	operator fun get(kind: String) = byKind.getValue(kind)
}
