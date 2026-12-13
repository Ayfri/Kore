package io.github.ayfri.kore.features.worldgen.placedfeature.modifiers

import io.github.ayfri.kore.features.worldgen.HeightMap
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("heightmap")
data class HeightMap(
	var heightmap: HeightMap,
) : PlacementModifier()

fun PlacementModifiersScope.heightMap(height: HeightMap) {
	placementModifiers += HeightMap(height)
}
