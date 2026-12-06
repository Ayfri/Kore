package io.github.ayfri.kore.helpers

import io.github.ayfri.kore.commands.execute.execute
import io.github.ayfri.kore.commands.say
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.entities.entity
import io.github.ayfri.kore.entities.getScoreEntity
import io.github.ayfri.kore.functions.function
import io.github.ayfri.kore.assertions.assertsIs
import io.github.ayfri.kore.helpers.state.*
import io.github.ayfri.kore.scoreboard.minusAssign
import io.github.ayfri.kore.scoreboard.plusAssign
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import net.benwoodworth.knbt.NbtInt

class StateDelegateTests : FunSpec({
	test("scoreboard delegates mix direct set and relative scoreboard operations") {
		val datapack = dataPack("helpers_tests") {}

		val stateFunction = datapack.function("state_delegate_scoreboard") {
			val player = entity()
			var mana by player.scoreboard("mana_obj", default = 100)
			val manaScore = player.getScoreEntity("mana_obj")

			mana shouldBe 100
			mana = 80
			manaScore += 10
			manaScore -= 3
		}

		stateFunction.toString() assertsIs """
			scoreboard objectives add mana_obj dummy
			scoreboard players set @e[limit=1] mana_obj 80
			scoreboard players add @e[limit=1] mana_obj 10
			scoreboard players remove @e[limit=1] mana_obj 3
		""".trimIndent()
	}

	test("state delegates mix scoreboard and storage-backed state in one function") {
		val datapack = dataPack("helpers_tests") {}

		val stateFunction = datapack.function("state_delegate_storage") {
			val player = entity()
			var combo by player.scoreboard("combo")
			val comboScore = player.getScoreEntity("combo")
			var status by player.storage("helpers:state", "session.status", default = "idle")
			var hasShield by player.storage("helpers:state", "session.has_shield", default = false)

			combo shouldBe 0
			status shouldBe "idle"
			hasShield shouldBe false

			combo = 1
			comboScore += 4
			status = "charged"
			hasShield = true
		}

		stateFunction.toString() assertsIs """
			scoreboard objectives add combo dummy
			scoreboard players set @e[limit=1] combo 1
			scoreboard players add @e[limit=1] combo 4
			data modify storage helpers:state session.status set value charged
			data modify storage helpers:state session.has_shield set value true
		""".trimIndent()
	}

	test("storage delegates write each number type with its NBT type") {
		val datapack = dataPack("helpers_tests") {}

		val stateFunction = datapack.function("state_delegate_numbers") {
			val player = entity()
			var speed by player.storage("helpers:state", "speed", default = 0.0)
			var scale by player.storage("helpers:state", "scale", default = 0f)
			var level by player.storage("helpers:state", "level", default = 0)
			var seed by player.storage("helpers:state", "seed", default = 0L)
			var payload by player.storage("helpers:state", "payload", default = NbtInt(0))

			speed = 2.0
			scale = 2f
			level = 2
			seed = 2L
			payload = NbtInt(2)
		}

		stateFunction.toString() assertsIs """
			data modify storage helpers:state speed set value 2.0d
			data modify storage helpers:state scale set value 2.0f
			data modify storage helpers:state level set value 2
			data modify storage helpers:state seed set value 2L
			data modify storage helpers:state payload set value 2
		""".trimIndent()
	}

	test("a storage delegate on a bare storage name writes into minecraft") {
		val datapack = dataPack("helpers_tests") {}

		val stateFunction = datapack.function("state_delegate_bare_storage") {
			var level by entity().storage("state", "level", default = 0)
			level = 3
		}

		stateFunction.toString() assertsIs "data modify storage minecraft:state level set value 3"
	}

	test("scoreboard delegates expose runIf, runWhile and repeat helpers with correct syntax") {
		val datapack = dataPack("helpers_tests") {}

		val stateFunction = datapack.function("state_delegate_control_flow") {
			val player = entity()
			val combo = player.scoreboard("combo")
			val threshold = player.scoreboard("threshold")
			var comboValue by combo
			var thresholdValue by threshold

			comboValue = 45
			thresholdValue = 45

			runIf(combo equalTo 45, name = "combo_ready_if") {
				say("Combo ready")
			}

			runIf(combo equalTo threshold, name = "combo_equals_threshold") {
				say("Combo equals threshold")
			}

			runWhile(combo greaterThan 0, name = "combo_while") {
				say("Loop tick")
				combo.scoreboardEntity() -= 1
			}

			comboValue = 9
			repeat(combo, name = "combo_repeat") { iteration ->
				runIf(iteration equalTo 1, name = "combo_repeat_iteration") {
					say("Second tick")
				}
				say("Repeat tick")
			}
		}

		stateFunction.toString() assertsIs """
			scoreboard objectives add combo dummy
			scoreboard players set @e[limit=1] combo 45
			scoreboard objectives add threshold dummy
			scoreboard players set @e[limit=1] threshold 45
			execute if score @e[limit=1] combo matches 45 run function helpers_tests:generated_scopes/combo_ready_if
			execute if score @e[limit=1] combo = @e[limit=1] threshold run function helpers_tests:generated_scopes/combo_equals_threshold
			execute if score @e[limit=1] combo matches 1.. run function helpers_tests:generated_scopes/combo_while
			scoreboard players set @e[limit=1] combo 9
			scoreboard objectives add combo_repeat_counter dummy
			scoreboard objectives add combo_repeat_iteration dummy
			scoreboard players operation @e[limit=1] combo_repeat_counter = @e[limit=1] combo
			scoreboard players set @e[limit=1] combo_repeat_iteration 0
			execute if score @e[limit=1] combo_repeat_counter matches 1.. run function helpers_tests:generated_scopes/combo_repeat
		""".trimIndent()

		datapack.generatedFunctions.map { it.toString() } shouldBe listOf(
			"""
				say Combo ready
			""".trimIndent(),
			"""
				say Combo equals threshold
			""".trimIndent(),
			"""
				say Loop tick
				scoreboard players remove @e[limit=1] combo 1
				execute if score @e[limit=1] combo matches 1.. run function helpers_tests:generated_scopes/combo_while
			""".trimIndent(),
			"""
				say Second tick
			""".trimIndent(),
			"""
				execute if score @e[limit=1] combo_repeat_iteration matches 1 run function helpers_tests:generated_scopes/combo_repeat_iteration
				say Repeat tick
				scoreboard players add @e[limit=1] combo_repeat_iteration 1
				scoreboard players remove @e[limit=1] combo_repeat_counter 1
				execute if score @e[limit=1] combo_repeat_counter matches 1.. run function helpers_tests:generated_scopes/combo_repeat
			""".trimIndent(),
		)
	}

	test("scoreboard delegates negate conditions with notEqualTo and runUnless") {
		val datapack = dataPack("helpers_tests") {}

		val stateFunction = datapack.function("state_delegate_negation") {
			val player = entity()
			val combo = player.scoreboard("combo")
			val threshold = player.scoreboard("threshold")

			runIf(combo notEqualTo 3, name = "combo_not_three") { say("Not three") }
			runIf(combo notEqualTo threshold, name = "combo_not_threshold") { say("Not threshold") }
			runUnless(combo greaterThan 5, name = "combo_at_most_five") { say("At most five") }
		}

		stateFunction.toString() assertsIs """
			scoreboard objectives add combo dummy
			execute unless score @e[limit=1] combo matches 3 run function helpers_tests:generated_scopes/combo_not_three
			scoreboard objectives add threshold dummy
			execute unless score @e[limit=1] combo = @e[limit=1] threshold run function helpers_tests:generated_scopes/combo_not_threshold
			execute unless score @e[limit=1] combo matches 6.. run function helpers_tests:generated_scopes/combo_at_most_five
		""".trimIndent()
	}

	test("default runIf names stay unique inside a run block") {
		val datapack = dataPack("helpers_tests") {}

		datapack.function("state_delegate_in_run") {
			val combo = entity().scoreboard("combo")

			runIf(combo equalTo 1) { say("Outside") }
			execute {
				run {
					runIf(combo equalTo 2) { say("Inside") }
					say("After")
				}
			}
		}

		datapack.generatedFunctions.count { it.name.startsWith("state_delegate_if_") } shouldBe 2
	}
})