package io.github.ayfri.kore.commands

import io.github.ayfri.kore.arguments.Argument
import io.github.ayfri.kore.arguments.EnumArgument
import io.github.ayfri.kore.arguments.ItemSlotType
import io.github.ayfri.kore.arguments.maths.Vec3
import io.github.ayfri.kore.arguments.types.EntityArgument
import io.github.ayfri.kore.arguments.types.literals.int
import io.github.ayfri.kore.arguments.types.literals.literal
import io.github.ayfri.kore.arguments.types.resources.ItemArgument
import io.github.ayfri.kore.features.loottables.LootTable
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.generated.arguments.types.LootTableArgument
import io.github.ayfri.kore.serializers.LowercaseSerializer
import io.github.ayfri.kore.utils.encodeToDataPackSnbt
import kotlinx.serialization.Serializable

/**
 * Target clause for the `/loot` command.
 *
 * This clause describes where the generated loot should go: a player inventory, a block slot,
 * an entity slot, or the world itself.
 *
 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/loot)
 */
data object LootTarget {
	fun give(targets: EntityArgument) = listOf(literal("give"), targets)
	fun insert(pos: Vec3) = listOf(literal("insert"), pos)
	fun spawn(pos: Vec3) = listOf(literal("spawn"), pos)
	/** Replaces the [slot] of the container at [pos], the optional [count] being written right after the slot. */
	fun replaceBlock(pos: Vec3, slot: ItemSlotType, count: Int? = null) = listOfNotNull(literal("replace"), literal("block"), pos, slot, int(count))
	fun replaceEntity(entity: EntityArgument, slot: ItemSlotType, count: Int? = null) =
		listOfNotNull(literal("replace"), literal("entity"), entity, slot, int(count))
}

/** Hand selection used by loot and fishing sources, written `mainhand` and `offhand` without the underscore. */
@Serializable(Hand.Companion.HandSerializer::class)
enum class Hand : EnumArgument {
	MAIN_HAND,
	OFF_HAND;

	override fun asString() = name.lowercase().replace("_", "")

	companion object {
		data object HandSerializer : LowercaseSerializer<Hand>(entries, { asString() })
	}
}

/**
 * Source clause for the `/loot` command.
 *
 * The source determines how loot is generated: fishing, looting a loot table, killing an entity,
 * or mining a block.
 *
 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/loot)
 */
data object LootSource {
	/**
	 * Fishes from [lootTable] at [pos] with an optional [tool], or with the item of a [Hand] in the other overloads.
	 *
	 * ```
	 * loot(self()) { fish(LootTables.Gameplay.CAT_MORNING_GIFT, vec3(), Items.FISHING_ROD) }
	 * // loot give @s fish minecraft:gameplay/cat_morning_gift ~ ~ ~ minecraft:fishing_rod
	 * ```
	 */
	fun fish(lootTable: LootTableArgument, pos: Vec3, tool: ItemArgument? = null) = listOfNotNull(literal("fish"), lootTable, pos, tool)
	fun fish(pos: Vec3, tool: ItemArgument? = null, lootTable: LootTable.() -> Unit) = listOfNotNull(literal("fish"), inlineLootTable(lootTable), pos, tool)
	fun fish(lootTable: LootTableArgument, pos: Vec3, hand: Hand) = listOf(literal("fish"), lootTable, pos, hand)
	fun fish(pos: Vec3, hand: Hand, lootTable: LootTable.() -> Unit) = listOf(literal("fish"), inlineLootTable(lootTable), pos, hand)

	fun loot(lootTable: LootTableArgument) = listOf(literal("loot"), lootTable)
	fun loot(lootTable: LootTable.() -> Unit) = listOf(literal("loot"), inlineLootTable(lootTable))

	fun kill(targets: EntityArgument) = listOf(literal("kill"), targets)

	/**
	 * Mines the block at [pos] with an optional [tool], or with the item of a [Hand] in the other overload.
	 *
	 * ```
	 * loot(self()) { mine(vec3(1, 64, 1), Items.DIAMOND_PICKAXE) } // loot give @s mine 1 64 1 minecraft:diamond_pickaxe
	 * ```
	 */
	fun mine(pos: Vec3, tool: ItemArgument? = null) = listOfNotNull(literal("mine"), pos, tool)
	fun mine(pos: Vec3, hand: Hand) = listOf(literal("mine"), pos, hand)

	private fun inlineLootTable(lootTable: LootTable.() -> Unit) = literal(encodeToDataPackSnbt(LootTable().apply(lootTable)))
}

/**
 * Builder for the `/loot` command.
 *
 * Use the builder when you want to assemble a source and target clause explicitly. The common
 * overloads below cover the typical `give` and loot table flows.
 *
 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/loot)
 */
class Loot {
	lateinit var target: List<Argument?>
	lateinit var source: List<Argument?>

	fun target(block: LootTarget.() -> List<Argument>) {
		target = LootTarget.block()
	}

	fun source(block: LootSource.() -> List<Argument>) {
		source = LootSource.block()
	}
}

/**
 * Builds a `/loot` command from its target and source clauses.
 *
 * ```
 * loot {
 * 	target { replaceEntity(self(), ARMOR.HEAD, 1) }
 * 	source { loot(LootTables.Gameplay.CAT_MORNING_GIFT) }
 * } // loot replace entity @s armor.head 1 loot minecraft:gameplay/cat_morning_gift
 * ```
 *
 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/loot)
 */
fun Function.loot(block: Loot.() -> Unit) = Loot().let { loot ->
	loot.block()
	addLine(command("loot", *loot.target.toTypedArray(), *loot.source.toTypedArray()))
}

/** Gives loot to [target] using the provided source builder. */
fun Function.loot(target: EntityArgument, source: LootSource.() -> List<Argument>) = loot {
	target { give(target) }
	source { source() }
}

/**
 * Gives loot to [target] from [lootTable].
 *
 * ```
 * loot(self(), LootTables.Gameplay.CAT_MORNING_GIFT) // loot give @s loot minecraft:gameplay/cat_morning_gift
 * ```
 */
fun Function.loot(target: EntityArgument, lootTable: LootTableArgument) = loot(target) { loot(lootTable) }
