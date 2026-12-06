package io.github.ayfri.kore.validation.utils

import io.github.ayfri.kore.generated.MINECRAFT_VERSION

/**
 * The entity and block entity NBT keys the game decodes with `BlockState.CODEC`, which reads `id` and `properties`, or a bare block id:
 * displays and TNT, falling blocks, endermen, arrows, minecarts and moving pistons.
 */
private val blockStateKeys = setOf("BlockState", "DisplayState", "blockState", "block_state", "carriedBlockState", "inBlockState")

/** The keys of an inline loot table, item modifier or predicate whose compounds are item modifiers. */
private val modifierKeys = setOf("functions", "modifier", "on_fail", "on_pass")

/** The keys of an inline loot table, item modifier or predicate whose compounds are predicates. */
private val predicateKeys = setOf("conditions", "term", "terms")

private fun missingType(label: String, oldKey: String, keys: Set<String>) = when (oldKey) {
	in keys -> "writes an inline $label with `$oldKey` instead of `type`, so Minecraft $MINECRAFT_VERSION doesn't load the function"
	else -> "writes an inline $label without `type`, which Minecraft $MINECRAFT_VERSION requires to load the function"
}

/**
 * What the argument [text] of the [parser] writes in a shape older versions read and the targeted version doesn't: an inline item modifier
 * or predicate without `type` (`function` and `condition` before), which makes the game drop the function, and the block state of
 * an entity as `{Name, Properties}`, which it decodes as air.
 * ```
 * outdatedShapes("minecraft:loot_modifier", """{function:"minecraft:set_count",count:1}""") // [the item modifier message]
 * outdatedShapes("minecraft:nbt_compound_tag", """{block_state:{Name:"minecraft:stone"}}""") // [the block state message]
 * ```
 */
internal fun outdatedShapes(parser: String, text: String): List<String> = when (parser) {
	"minecraft:loot_modifier", "minecraft:loot_predicate", "minecraft:loot_table" -> {
		if (!text.startsWith('{') && !text.startsWith('[')) emptyList()
		else snbtCompounds(text).mapNotNull { compound ->
			if ("type" in compound.keys) return@mapNotNull null
			val position = compound.path.lastOrNull()
			when {
				position in modifierKeys || position == null && parser == "minecraft:loot_modifier" -> missingType("item modifier", "function", compound.keys)
				position in predicateKeys || position == null && parser == "minecraft:loot_predicate" -> missingType("predicate", "condition", compound.keys)
				else -> null
			}
		}
	}

	"minecraft:block_state", "minecraft:nbt_compound_tag", "minecraft:nbt_tag" -> snbtCompounds(text).filter {
		it.path.lastOrNull() in blockStateKeys && !it.isUserData && ("Name" in it.keys || "Properties" in it.keys)
	}.map {
		"writes the `${it.path.last()}` of an entity or a block entity with `Name` and `Properties`, which Minecraft $MINECRAFT_VERSION reads as " +
			"`id` and `properties`, so it gets air"
	}

	else -> emptyList()
}.distinct()
