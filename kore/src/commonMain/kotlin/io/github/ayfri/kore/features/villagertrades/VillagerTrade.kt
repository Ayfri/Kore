package io.github.ayfri.kore.features.villagertrades

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.Generator
import io.github.ayfri.kore.arguments.components.Components
import io.github.ayfri.kore.arguments.types.resources.ItemArgument
import io.github.ayfri.kore.data.item.ItemStack
import io.github.ayfri.kore.data.item.builders.itemStack
import io.github.ayfri.kore.features.itemmodifiers.InlinableItemModifier
import io.github.ayfri.kore.features.itemmodifiers.ItemModifier
import io.github.ayfri.kore.features.itemmodifiers.functions.ItemModifierReference
import io.github.ayfri.kore.features.predicates.conditions.PredicateCondition
import io.github.ayfri.kore.features.predicates.providers.ContextFloatProvider
import io.github.ayfri.kore.features.predicates.providers.ContextFloatProviderReference
import io.github.ayfri.kore.features.predicates.providers.ContextIntProvider
import io.github.ayfri.kore.features.predicates.providers.ContextIntProviderReference
import io.github.ayfri.kore.features.predicates.providers.NumberProviderScope
import io.github.ayfri.kore.features.predicates.providers.constant
import io.github.ayfri.kore.features.predicates.providers.utils.toUniformProvider
import io.github.ayfri.kore.generated.Items
import io.github.ayfri.kore.generated.arguments.EnchantmentOrTagArgument
import io.github.ayfri.kore.generated.arguments.types.ContextFloatProviderArgument
import io.github.ayfri.kore.generated.arguments.types.ContextIntProviderArgument
import io.github.ayfri.kore.generated.arguments.types.VillagerTradeArgument
import io.github.ayfri.kore.register
import io.github.ayfri.kore.serializers.InlinableList
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * Data-driven villager trade definition.
 *
 * Defines a single trade offer: the item(s) the villager wants, the item it gives,
 * an optional item modifier applied to the result, use limits, and XP rewards.
 *
 * Docs: https://kore.ayfri.com/docs/data-driven/villager-trades
 * Minecraft Wiki: https://minecraft.wiki/w/Villager_trade_definition
 */
@Serializable
data class VillagerTrade(
	@Transient
	override var fileName: String = "villager_trade",
	var additionalWants: TradeCost? = null,
	var doubleTradePriceEnchantments: InlinableList<EnchantmentOrTagArgument>? = null,
	var givenItemModifier: InlinableItemModifier? = null,
	var gives: ItemStack,
	var maxUses: ContextIntProvider? = null,
	var merchantPredicate: PredicateCondition? = null,
	var reputationDiscount: ContextFloatProvider? = null,
	var wants: TradeCost,
	var xp: ContextIntProvider? = null,
) : Generator("villager_trade"), NumberProviderScope {
	/** Int and float providers can't be referenced by ID here: the game loads trades before those registries exist. */
	@Deprecated("The game can't resolve a provider ID in a villager trade, write the provider inline.", level = DeprecationLevel.ERROR)
	fun reference(id: ContextIntProviderArgument): ContextIntProvider = error("Provider references aren't possible in a villager trade.")

	/** Int and float providers can't be referenced by ID here: the game loads trades before those registries exist. */
	@Deprecated("The game can't resolve a provider ID in a villager trade, write the provider inline.", level = DeprecationLevel.ERROR)
	fun reference(id: ContextFloatProviderArgument): ContextFloatProvider = error("Provider references aren't possible in a villager trade.")

	override fun generateJson(dataPack: DataPack): String {
		val providers = listOfNotNull(maxUses, reputationDiscount, wants.count, additionalWants?.count, xp)
		require(providers.none { it is ContextIntProviderReference || it is ContextFloatProviderReference }) {
			"Villager trade '$fileName' can't reference a provider by ID: the game loads trades before those registries exist."
		}
		require(givenItemModifier?.modifiers.orEmpty().none { it is ItemModifierReference }) {
			"Villager trade '$fileName' can't reference an item modifier by ID: the game loads trades before that registry exists."
		}
		return dataPack.jsonEncoder.encodeToString(this)
	}
}

/**
 * Creates a villager trade using a builder block.
 *
 * Call [VillagerTrade.wants] and [VillagerTrade.gives] inside the block to set the required items.
 * Produces `data/<namespace>/villager_trade/<fileName>.json`.
 *
 * Docs: https://kore.ayfri.com/docs/data-driven/villager-trades
 * Minecraft Wiki: https://minecraft.wiki/w/Villager_trade_definition
 */
fun DataPack.villagerTrade(
	fileName: String = "villager_trade",
	gives: ItemStack = itemStack(Items.AIR),
	wants: TradeCost = TradeCost(id = Items.AIR),
	init: VillagerTrade.() -> Unit,
): VillagerTradeArgument {
	val villagerTrade = VillagerTrade(fileName = fileName, gives = gives, wants = wants).apply(init)
	return register(villagerTrades, villagerTrade, VillagerTradeArgument.Companion::invoke)
}

private fun tradeCost(id: ItemArgument, count: ContextIntProvider?, block: Components.() -> Unit) =
	TradeCost(Components().apply(block).takeIf { it.components.isNotEmpty() }, count, id)

/** Set an optional second item the villager requests alongside [VillagerTrade.wants], [count] being a fixed number. */
fun VillagerTrade.additionalWants(id: ItemArgument, count: Int? = null, block: Components.() -> Unit = {}) {
	additionalWants = tradeCost(id, count?.let { constant(it) }, block)
}

/** Set an optional second item the villager requests alongside [VillagerTrade.wants], [count] being an int provider. */
fun VillagerTrade.additionalWants(id: ItemArgument, count: ContextIntProvider, block: Components.() -> Unit = {}) {
	additionalWants = tradeCost(id, count, block)
}

/**
 * Set an optional second item the villager requests alongside [VillagerTrade.wants], [count] being drawn uniformly from
 * a range, both ends included.
 *
 * ```
 * additionalWants(Items.PAPER, 1..3)  // "additional_wants": {"count": {"type": "minecraft:uniform", ...}, "id": "minecraft:paper"}
 * ```
 */
fun VillagerTrade.additionalWants(id: ItemArgument, count: IntRange, block: Components.() -> Unit = {}) {
	additionalWants = tradeCost(id, count.toUniformProvider(), block)
}

/**
 * Set the item modifier applied to the output item: one function is written as an object, several as a list. A
 * `reference(...)` to an item modifier file isn't possible, the game loads trades before item modifiers.
 */
fun VillagerTrade.givenItemModifier(block: ItemModifier.() -> Unit) {
	givenItemModifier = ItemModifier().apply(block)
}

/** Set the item the villager offers in return. */
fun VillagerTrade.gives(id: ItemArgument, count: Short? = null, block: Components.() -> Unit = {}) {
	gives = itemStack(id, count, block)
}

/**
 * Set how many times the trade can be used before it locks, as an int provider.
 *
 * ```
 * maxUses(uniform(8, 12))  // "max_uses": {"type": "minecraft:uniform", ...}
 * ```
 */
fun VillagerTrade.maxUses(value: ContextIntProvider) {
	maxUses = value
}

/**
 * Set how many times the trade can be used before it locks.
 *
 * ```
 * maxUses(12)  // "max_uses": 12
 * ```
 */
fun VillagerTrade.maxUses(value: Int) = maxUses(constant(value))

/**
 * Set how many times the trade can be used before it locks, drawn uniformly from [range], both ends included.
 *
 * ```
 * maxUses(8..12)  // "max_uses": {"type": "minecraft:uniform", "max": 12, "min": 8}
 * ```
 */
fun VillagerTrade.maxUses(range: IntRange) = maxUses(range.toUniformProvider())

/**
 * Set the price discount a player earns per reputation point, as a float provider.
 *
 * ```
 * reputationDiscount(uniform(0.05f, 0.1f))  // "reputation_discount": {"type": "minecraft:uniform", ...}
 * ```
 */
fun VillagerTrade.reputationDiscount(value: ContextFloatProvider) {
	reputationDiscount = value
}

/**
 * Set the price discount a player earns per reputation point.
 *
 * ```
 * reputationDiscount(0.05f)  // "reputation_discount": 0.05
 * ```
 */
fun VillagerTrade.reputationDiscount(value: Float) = reputationDiscount(constant(value))

/**
 * Set the price discount a player earns per reputation point, drawn uniformly from [range], the game never returning the end itself.
 *
 * ```
 * reputationDiscount(0.05f..0.1f)  // "reputation_discount": {"type": "minecraft:uniform", "max": 0.1, "min": 0.05}
 * ```
 */
fun VillagerTrade.reputationDiscount(range: ClosedFloatingPointRange<Float>) = reputationDiscount(range.toUniformProvider())

/**
 * Set the item the villager requests as the primary input, [count] being a fixed number.
 *
 * ```
 * wants(Items.WHEAT, count = 20)  // "wants": {"count": 20, "id": "minecraft:wheat"}
 * ```
 */
fun VillagerTrade.wants(id: ItemArgument, count: Int? = null, block: Components.() -> Unit = {}) {
	wants = tradeCost(id, count?.let { constant(it) }, block)
}

/**
 * Set the item the villager requests as the primary input, [count] being an int provider.
 *
 * ```
 * wants(Items.WHEAT, uniform(16, 24))  // "wants": {"count": {"type": "minecraft:uniform", ...}, "id": "minecraft:wheat"}
 * ```
 */
fun VillagerTrade.wants(id: ItemArgument, count: ContextIntProvider, block: Components.() -> Unit = {}) {
	wants = tradeCost(id, count, block)
}

/**
 * Set the item the villager requests as the primary input, [count] being drawn uniformly from a range, both ends included.
 *
 * ```
 * wants(Items.WHEAT, 16..24)  // "wants": {"count": {"type": "minecraft:uniform", "max": 24, "min": 16}, "id": "minecraft:wheat"}
 * ```
 */
fun VillagerTrade.wants(id: ItemArgument, count: IntRange, block: Components.() -> Unit = {}) {
	wants = tradeCost(id, count.toUniformProvider(), block)
}

/**
 * Set the experience the villager earns when the trade is used, as an int provider.
 *
 * ```
 * xp(uniform(1, 3))  // "xp": {"type": "minecraft:uniform", ...}
 * ```
 */
fun VillagerTrade.xp(value: ContextIntProvider) {
	xp = value
}

/**
 * Set the experience the villager earns when the trade is used.
 *
 * ```
 * xp(5)  // "xp": 5
 * ```
 */
fun VillagerTrade.xp(value: Int) = xp(constant(value))

/**
 * Set the experience the villager earns when the trade is used, drawn uniformly from [range], both ends included.
 *
 * ```
 * xp(1..3)  // "xp": {"type": "minecraft:uniform", "max": 3, "min": 1}
 * ```
 */
fun VillagerTrade.xp(range: IntRange) = xp(range.toUniformProvider())
