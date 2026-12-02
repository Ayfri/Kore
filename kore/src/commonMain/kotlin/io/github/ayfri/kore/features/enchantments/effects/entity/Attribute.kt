package io.github.ayfri.kore.features.enchantments.effects.entity

import io.github.ayfri.kore.commands.AttributeModifierOperation
import io.github.ayfri.kore.features.enchantments.values.Constant
import io.github.ayfri.kore.features.enchantments.values.LevelBased
import io.github.ayfri.kore.features.enchantments.values.LevelBasedScope
import io.github.ayfri.kore.features.enchantments.values.constantLevelBased
import io.github.ayfri.kore.generated.arguments.types.AttributeArgument
import io.github.ayfri.kore.generated.arguments.types.AttributeModifierArgument
import kotlinx.serialization.Serializable

/**
 * Applies an attribute modifier to the holder while the requirements of the effect hold, and removes it once they stop
 * holding, as Soul Speed does on soul sand. Only the `location_changed` component reads it, so its builder only exists
 * there.
 *
 * Minecraft Wiki: https://minecraft.wiki/w/Enchantment_definition#attribute
 *
 * @property id The id of the modifier, used to remove it and to keep it from stacking with itself.
 * @property attribute The attribute the modifier applies to.
 * @property operation How [amount] is combined with the current value of the attribute.
 * @property amount The value of the modifier.
 */
@Serializable
data class Attribute(
	var id: AttributeModifierArgument,
	var attribute: AttributeArgument,
	var operation: AttributeModifierOperation,
	var amount: LevelBased = Constant(0f),
) : EntityEffect(), LevelBasedScope

/** Sets [Attribute.amount] to a constant [value], whatever the enchantment level is. */
fun Attribute.amount(value: Float) {
	amount = constantLevelBased(value)
}

/** Sets [Attribute.amount] to a constant [value], whatever the enchantment level is. */
fun Attribute.amount(value: Int) {
	amount = constantLevelBased(value)
}
