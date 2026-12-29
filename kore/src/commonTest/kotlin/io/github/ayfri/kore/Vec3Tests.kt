package io.github.ayfri.kore

import io.github.ayfri.kore.arguments.enums.Axis
import io.github.ayfri.kore.arguments.maths.Vec3
import io.github.ayfri.kore.arguments.maths.vec2
import io.github.ayfri.kore.arguments.maths.vec3
import io.github.ayfri.kore.arguments.numbers.PosNumber
import io.github.ayfri.kore.arguments.numbers.localPos
import io.github.ayfri.kore.arguments.numbers.pos
import io.github.ayfri.kore.arguments.numbers.relativePos
import io.github.ayfri.kore.assertions.assertsIs
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlin.math.PI
import kotlin.math.sqrt

fun vec3Tests() {
	vec3() assertsIs vec3(0.relativePos, 0.relativePos, 0.relativePos)
	vec3() assertsIs vec3(PosNumber.Type.RELATIVE)
	vec3(0, 0, 0) assertsIs vec3().world

	val point1 = vec3(PosNumber.Type.WORLD)
	val point2 = vec3(2, 2, 2)
	val point3 = vec3(5, 5, 5)
	val point4 = vec3(2, 5, 10)

	point1.x.value assertsIs 0.0
	point1.y.value assertsIs 0.0
	point1.z.value assertsIs 0.0

	point1.array.toList() assertsIs listOf(0.0, 0.0, 0.0)
	point2.length assertsIs sqrt(point2.lengthSquared)
	point2.lengthSquared assertsIs 12.0
	point2.manhattanLength assertsIs 6.0
	point2.values assertsIs listOf(2.pos, 2.pos, 2.pos)

	point1 + point2 assertsIs vec3(2, 2, 2)
	point2 * point2 assertsIs vec3(4, 4, 4)
	point1 - point2 assertsIs vec3(-2, -2, -2)
	point2 / point2 assertsIs vec3(1, 1, 1)

	point1 + 2 assertsIs vec3(2, 2, 2)
	point2 * 2 assertsIs vec3(4, 4, 4)
	point1 - 2 assertsIs vec3(-2, -2, -2)
	point2 / 2 assertsIs vec3(1, 1, 1)

	point1[Axis.X].value assertsIs 0.0
	point1[Axis.Y].value assertsIs 0.0
	point1[Axis.Z].value assertsIs 0.0

	val point5 = point1.set(Axis.X, -1.5)
	point5[Axis.X].value assertsIs -1.5

	point5.abs() assertsIs vec3(1.5, 0, 0)
	point5.ceil() assertsIs vec3(-1, 0, 0)
	point5.floor() assertsIs vec3(-2, 0, 0)
	-point5 assertsIs vec3(1.5, -0.0, -0.0)
	point5.normalize() assertsIs vec3(-1, 0, 0)
	point1.normalize() assertsIs point1
	point2.lerp(point3, 0.5) assertsIs vec3(3.5, 3.5, 3.5)
	point5.round() assertsIs vec3(-1, 0, 0)

	val angleTo = vec3(5, 5, 0).angleTo(point3)
	val angleInRadians = 35.264 * (PI / 180.0)
	(angleTo - angleInRadians < 0.0001) assertsIs true

	point3.cross(point4) assertsIs vec3(25, -40, 15)
	point1.distanceTo(point2) assertsIs sqrt(12.0)
	point1.distanceSquaredTo(point2) assertsIs 12.0
	point2.dot(point3) assertsIs 30.0
	point1.manhattanDistanceTo(point2) assertsIs 6.0
	point3.max(point4) assertsIs vec3(5, 5, 10)
	point3.min(point4) assertsIs vec3(2, 5, 5)

	point4.toVec2() assertsIs vec2(2, 10)

	val point6 = vec3(1.2, 2.4, 3.0)

	point6.toStringValues() assertsIs "1.2 2.4 3.0"
	point6.truncate() assertsIs vec3(1, 2, 3)
	point6.toStringTruncatedIfZero() assertsIs "1.2 2.4 3"
	point6.toStringTruncated() assertsIs "1 2 3"

	Vec3.fromString("1.5 2.5 3") assertsIs vec3(1.5, 2.5, 3)

	vec3(-1.5, 2.7, -0.2).toStringTruncated() assertsIs "-2 2 -1"
	vec3(-3.0E7, 0, 1664).asString() shouldBe "-30000000.0 0.0 1664.0"
	vec3(1.0E-4, 0, 0).relative.asString() assertsIs "~0.0001 ~ ~"
}

fun vec3IntegerRenderingTests() {
	vec3(100, 64, 100).asString() shouldBe "100 64 100"
	vec3(1.5, 2, 3).asString() shouldBe "1.5 2.0 3.0"
	(vec3(1, 2, 3) + vec3(1, 0, 0)).asString() shouldBe "2 2 3"
	(vec3(1, 2, 3) + 1.0).asString() shouldBe "2 3 4"
	(vec3(1, 2, 3) * 0.5).asString() shouldBe "0.5 1.0 1.5"
	(vec3(1, 2, 3) + vec3(0.5, 0.5, 0.5)).asString() shouldBe "1.5 2.5 3.5"
	vec3(1, 2, 3).set(Axis.Y, 70).asString() shouldBe "1 70 3"
	Vec3.fromString("1 2 3").asString() shouldBe "1 2 3"
	vec2(3, -5).asString() shouldBe "3 -5"
}

fun posNumberToStringTests() {
	0.0.pos.toString() assertsIs "0.0"
	1.0.pos.toString() assertsIs "1.0"
	0.25.pos.toString() assertsIs "0.25"
	3.8.pos.toString() assertsIs "3.8"
	(-1.5).pos.toString() assertsIs "-1.5"

	0.0.relativePos.toString() assertsIs "~"
	1.0.relativePos.toString() assertsIs "~1"
	0.25.relativePos.toString() assertsIs "~0.25"
	3.8.relativePos.toString() assertsIs "~3.8"
	(-1.5).relativePos.toString() assertsIs "~-1.5"

	0.0.localPos.toString() assertsIs "^"
	1.0.localPos.toString() assertsIs "^1"
	0.25.localPos.toString() assertsIs "^0.25"
	3.8.localPos.toString() assertsIs "^3.8"
	(-1.5).localPos.toString() assertsIs "^-1.5"
}

fun vec3TypeConversionToStringTests() {
	val offset = vec3(0.25, -1.6, 2.5).local
	offset.ceil().asString() assertsIs "^1 ^-1 ^3"
	offset.floor().asString() assertsIs "^ ^-2 ^2"
	offset.round().asString() assertsIs "^ ^-2 ^3"
	vec3(1.2.relativePos, 64.5.pos, 0.relativePos).floor().asString() assertsIs "~1 64.0 ~"

	vec3(0.25, 3.8, 0.0).relative.asString() assertsIs "~0.25 ~3.8 ~"

	vec3(0.25, 3.8, 0.0).local.asString() assertsIs "^0.25 ^3.8 ^"

	vec3(0.25, 3.8, 0.0).world.asString() assertsIs "0.25 3.8 0.0"

	vec3(1.0, 2.0, 3.0).relative.asString() assertsIs "~1 ~2 ~3"
	vec3(1.0, 2.0, 3.0).local.asString() assertsIs "^1 ^2 ^3"

	vec3(PosNumber.Type.RELATIVE).asString() assertsIs "~ ~ ~"
	vec3(PosNumber.Type.LOCAL).asString() assertsIs "^ ^ ^"
}

class Vec3Tests : FunSpec({
	test("vec3") {
		vec3Tests()
	}

	test("posNumber toString") {
		posNumberToStringTests()
	}

	test("vec3 type conversion toString") {
		vec3TypeConversionToStringTests()
	}

	test("vec3 integer rendering") {
		vec3IntegerRenderingTests()
	}
})
