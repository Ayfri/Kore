package io.github.ayfri.kore.features.enchantments.effects.value

import io.github.ayfri.kore.features.enchantments.values.Constant
import io.github.ayfri.kore.features.enchantments.values.LevelBased
import kotlinx.serialization.Serializable

/**
 * Multiplies the number the component computes by [base] raised to the power of [exponent].
 *
 * Minecraft Wiki: https://minecraft.wiki/w/Enchantment_definition#Value_effects
 */
@Serializable
data class Exponential(
	var base: LevelBased = Constant(1f),
	var exponent: LevelBased = Constant(1f),
) : ValueEffect()
