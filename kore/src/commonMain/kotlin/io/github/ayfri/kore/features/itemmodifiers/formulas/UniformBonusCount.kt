package io.github.ayfri.kore.features.itemmodifiers.formulas

import io.github.ayfri.kore.serializers.JsonSerialName
import kotlinx.serialization.Serializable

/** `apply_bonus` formula: uniform distribution from 0 to (level * bonusMultiplier), the game writing the key in camelCase. */
@Serializable
data class UniformBonusCount(
	@JsonSerialName("bonusMultiplier")
	var bonusMultiplier: Int,
) : Formula
