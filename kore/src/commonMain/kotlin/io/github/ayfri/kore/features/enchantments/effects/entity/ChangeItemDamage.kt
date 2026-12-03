package io.github.ayfri.kore.features.enchantments.effects.entity

import io.github.ayfri.kore.features.enchantments.values.Constant
import io.github.ayfri.kore.features.enchantments.values.LevelBased
import io.github.ayfri.kore.features.enchantments.values.LevelBasedScope
import io.github.ayfri.kore.features.enchantments.values.constantLevelBased
import kotlinx.serialization.Serializable

/**
 * Damages the enchanted item by [amount] durability points, breaking it when it runs out.
 *
 * Minecraft Wiki: https://minecraft.wiki/w/Enchantment_definition#change_item_damage
 *
 * @property amount The durability removed from the item.
 */
@Serializable
data class ChangeItemDamage(
	var amount: LevelBased = Constant(0f),
) : EntityEffect(), LevelBasedScope

/** Sets [ChangeItemDamage.amount] to [value], the same damage whatever the enchantment level is. */
fun ChangeItemDamage.amount(value: Float) {
	amount = constantLevelBased(value)
}

/** Sets [ChangeItemDamage.amount] to [value], the same damage whatever the enchantment level is. */
fun ChangeItemDamage.amount(value: Int) {
	amount = constantLevelBased(value)
}
