@file:Suppress("DEPRECATION")

package io.github.ayfri.kore.helpers.maths

import io.github.ayfri.kore.arguments.maths.Vec3f
import io.github.ayfri.kore.helpers.displays.maths.internal.Vector3f

@Deprecated(
	"Vector3f is deprecated, use Kore's Vec3f directly. Removed in the Kore releases for Minecraft 26.4 and later, 2.29 is the last version with it.",
	ReplaceWith("Vec3f(vector.x, vector.y, vector.z)", "io.github.ayfri.kore.arguments.maths.Vec3f"),
)
fun Vec3f(vector: Vector3f) = Vec3f(vector.x, vector.y, vector.z)
