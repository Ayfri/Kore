package io.github.ayfri.kore

import io.github.ayfri.kore.arguments.numbers.seconds
import io.github.ayfri.kore.assertions.assertsIs
import io.github.ayfri.kore.commands.say
import io.github.ayfri.kore.cooldown.registerCooldown
import io.github.ayfri.kore.entities.entity
import io.github.ayfri.kore.entities.player
import io.github.ayfri.kore.functions.function
import io.kotest.core.spec.style.FunSpec

fun cooldownTests() = dataPack("cooldown_tests") {
	val player = player("TestPlayer")
	val cd = registerCooldown("attack_cd", 2.seconds)

	function("test_cooldown") {
		cd.start(player)
		lines[0] assertsIs "scoreboard players set @e[limit=1,name=TestPlayer,type=minecraft:player] attack_cd 40"

		cd.ifReady(player) {
			say("Cooldown ready!")
		}
		lines[1].startsWith("execute unless score @e[limit=1,name=TestPlayer,type=minecraft:player] attack_cd matches 1.. run function cooldown_tests:generated_scopes/cooldown_attack_cd_ready_") assertsIs true

		cd.reset(player)
		lines[2] assertsIs "scoreboard players set @e[limit=1,name=TestPlayer,type=minecraft:player] attack_cd 0"

		lines.size assertsIs 3

		val team = entity(limitToOne = false) { team = "red" }
		cd.ifReady(team) { say("Cooldown ready!") }
		lines[3].startsWith("execute if entity @e[team=red] unless entity @e[scores={attack_cd=1..},team=red] run function cooldown_tests:generated_scopes/cooldown_attack_cd_ready_") assertsIs true
	}

	generatedFunctions.any { it.name == OopConstants.cooldownInitFunctionName("attack_cd") } assertsIs true
	generatedFunctions.single { it.name == OopConstants.cooldownTickFunctionName("attack_cd") }.toString() assertsIs
		"scoreboard players remove @e[scores={attack_cd=1..}] attack_cd 1"
}

class CooldownTests : FunSpec({
	test("cooldown") {
		cooldownTests()
	}

	test("a pack rebuilt with the same name keeps its cooldown init") {
		repeat(2) {
			dataPack("cooldown_rebuild") { registerCooldown("rebuild_cd", 2.seconds) }
				.generatedFunctions.any { it.name == OopConstants.cooldownInitFunctionName("rebuild_cd") } assertsIs true
		}
	}
})
