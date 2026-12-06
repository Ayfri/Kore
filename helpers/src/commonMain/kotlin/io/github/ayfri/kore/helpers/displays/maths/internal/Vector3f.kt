package io.github.ayfri.kore.helpers.displays.maths.internal

@Deprecated(
	"Use Kore's Vec3f. Removed in the Kore releases for Minecraft 26.4 and later, 2.29 is the last version with it.",
	ReplaceWith("Vec3f(x, y, z)", "io.github.ayfri.kore.arguments.maths.Vec3f"),
)
data class Vector3f(var x: Float = 0f, var y: Float = 0f, var z: Float = 0f)
