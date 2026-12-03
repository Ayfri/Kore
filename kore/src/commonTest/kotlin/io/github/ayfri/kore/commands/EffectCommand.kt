package io.github.ayfri.kore.commands

import io.github.ayfri.kore.arguments.types.literals.self
import io.github.ayfri.kore.assertions.assertsIs
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.functions.load
import io.github.ayfri.kore.generated.Effects
import io.kotest.core.spec.style.FunSpec

fun Function.effectTests() {
	effect(self()) {
		clear(Effects.SPEED) assertsIs "effect clear @s minecraft:speed"
		give(Effects.SPEED, 100, 10, true) assertsIs "effect give @s minecraft:speed 100 10 true"
		give(Effects.SPEED, amplifier = 2) assertsIs "effect give @s minecraft:speed 30 2"
		give(Effects.SPEED, hideParticles = true) assertsIs "effect give @s minecraft:speed 30 0 true"
		give(Effects.INSTANT_HEALTH, amplifier = 2) assertsIs "effect give @s minecraft:instant_health 1 2"
		give(Effects.SPEED) assertsIs "effect give @s minecraft:speed"
		giveInfinite(Effects.SPEED, 10, true) assertsIs "effect give @s minecraft:speed infinite 10 true"
	}
}

class EffectCommandTests : FunSpec({
	test("effect") {
		dataPack("unit_tests") {
			load { effectTests() }
		}
	}
})
