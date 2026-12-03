package io.github.ayfri.kore.features.worldgen.environmentattributes.types

import io.github.ayfri.kore.features.worldgen.environmentattributes.EnvironmentAttributeModifier
import io.github.ayfri.kore.features.worldgen.environmentattributes.EnvironmentAttributesScope
import io.github.ayfri.kore.features.worldgen.environmentattributes.environmentAttributeValue
import io.github.ayfri.kore.generated.arguments.types.EnvironmentAttributeArgument
import kotlinx.serialization.Serializable

/**
 * Argument of the [EnvironmentAttributeModifier.BLEND_TO_GRAY] modifier, both values going from `0` to `1`.
 *
 * @property brightness The brightness of the gray the color is blended toward.
 * @property factor How much of the gray is mixed in, `0` keeps the color and `1` replaces it.
 */
@Serializable
data class BlendToGray(
	var brightness: Float,
	var factor: Float,
) : EnvironmentAttributesType()

/**
 * Blends the color of a color [attribute] toward gray, with the [EnvironmentAttributeModifier.BLEND_TO_GRAY] modifier.
 *
 * ```
 * blendToGray(EnvironmentAttributes.Visual.FOG_COLOR, brightness = 0.5f, factor = 0.8f)
 * // "minecraft:visual/fog_color": { "modifier": "blend_to_gray", "argument": { "brightness": 0.5, "factor": 0.8 } }
 * ```
 */
fun EnvironmentAttributesScope.blendToGray(attribute: EnvironmentAttributeArgument, brightness: Float, factor: Float) = apply {
	this[attribute] = environmentAttributeValue(BlendToGray(brightness, factor), EnvironmentAttributeModifier.BLEND_TO_GRAY)
}
