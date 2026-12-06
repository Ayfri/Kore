package io.github.ayfri.kore.commands

import io.github.ayfri.kore.arguments.maths.vec3
import io.github.ayfri.kore.assertions.assertsIs
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.functions.load
import io.github.ayfri.kore.generated.Blocks
import io.github.ayfri.kore.utils.set
import io.kotest.core.spec.style.FunSpec

fun Function.setBlockTests() {
	setBlock(vec3(), Blocks.AIR) assertsIs "setblock ~ ~ ~ minecraft:air"
	setBlock(vec3(), Blocks.AIR, SetBlockMode.DESTROY) assertsIs "setblock ~ ~ ~ minecraft:air destroy"
	setBlock(vec3(), Blocks.AIR, SetBlockMode.STRICT) assertsIs "setblock ~ ~ ~ minecraft:air strict"
	setBlock(vec3(), Blocks.CHEST(mapOf("facing" to "north")) {
		this["Lock"] = "key"
		this["note"] = "line\nbreak"
	}) assertsIs """setblock ~ ~ ~ minecraft:chest[facing=north]{Lock:key,note:"line\nbreak"}"""
}

class SetBlockCommandTests : FunSpec({
	test("set block") {
		dataPack("unit_tests") {
			load { setBlockTests() }
		}
	}
})
