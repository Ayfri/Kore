package io.github.ayfri.kore.features.itemmodifiers.functions

import io.github.ayfri.kore.features.itemmodifiers.ItemModifier
import io.github.ayfri.kore.features.predicates.conditions.PredicateCondition
import kotlinx.serialization.Serializable

/**
 * Applies furnace smelting to the item if possible.
 * Mirrors vanilla `minecraft:furnace_smelt`.
 *
 * Docs: https://kore.ayfri.com/docs/data-driven/item-modifiers
 * See also: https://minecraft.wiki/w/Item_modifier
 *
 * @property useInputCount whether the result keeps the count of the input stack, `true` in the game when omitted, `false` giving one
 * recipe result
 */
@Serializable
data class FurnaceSmelt(
	override var condition: PredicateCondition? = null,
	var useInputCount: Boolean? = null,
) : ItemFunction()

/** Add a `furnace_smelt` step. */
fun ItemModifier.furnaceSmelt(block: FurnaceSmelt.() -> Unit = {}) {
	modifiers += FurnaceSmelt().apply(block)
}
