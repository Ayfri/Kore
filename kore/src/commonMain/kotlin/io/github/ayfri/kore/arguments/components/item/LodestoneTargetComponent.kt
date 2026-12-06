package io.github.ayfri.kore.arguments.components.item

import io.github.ayfri.kore.arguments.components.Component
import io.github.ayfri.kore.arguments.components.ComponentsScope
import io.github.ayfri.kore.arguments.maths.Vec3
import io.github.ayfri.kore.generated.ItemComponentTypes
import io.github.ayfri.kore.generated.arguments.types.DimensionArgument
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/** The block a lodestone compass points to. */
@Serializable
data class LodestoneTarget(
	var dimension: DimensionArgument,
	var pos: List<Int>,
)

/**
 * Represents the `minecraft:lodestone_tracker` item component, which makes a compass point to specific coordinates in a dimension.
 *
 * Docs: https://kore.ayfri.com/docs/concepts/components
 * Minecraft Wiki: https://minecraft.wiki/w/Data_component_format#lodestone_tracker
 *
 * @property target The block pointed to, the compass spinning randomly when `null`.
 * @property tracked Whether the compass forgets its [target] once the lodestone is gone, `true` when `null`.
 */
@Serializable
data class LodestoneTargetComponent(
	var target: LodestoneTarget? = null,
	var tracked: Boolean? = null,
) : Component()

/** Makes a compass point to specific coordinates in a dimension. */
fun ComponentsScope.lodestoneTarget(pos: List<Int>, dimension: DimensionArgument, tracked: Boolean? = null) = apply {
	this[ItemComponentTypes.LODESTONE_TRACKER] = LodestoneTargetComponent(LodestoneTarget(dimension, pos), tracked)
}

fun ComponentsScope.lodestoneTarget(x: Int, y: Int, z: Int, dimension: DimensionArgument, tracked: Boolean? = null) =
	lodestoneTarget(listOf(x, y, z), dimension, tracked)

fun ComponentsScope.lodestoneTarget(pos: Vec3, dimension: DimensionArgument, tracked: Boolean? = null) =
	lodestoneTarget(pos.values.map { it.value.roundToInt() }, dimension, tracked)

/**
 * Sets a lodestone tracker without target, a compass spinning randomly:
 * ```
 * lodestoneTarget(tracked = false) // lodestone_tracker={tracked:0b}
 * ```
 */
fun ComponentsScope.lodestoneTarget(tracked: Boolean) = apply {
	this[ItemComponentTypes.LODESTONE_TRACKER] = LodestoneTargetComponent(tracked = tracked)
}
