package io.github.ayfri.kore

import io.github.ayfri.kore.arguments.numbers.seconds
import io.github.ayfri.kore.arguments.numbers.ticks
import io.github.ayfri.kore.assertions.assertsIs
import io.github.ayfri.kore.commands.say
import io.github.ayfri.kore.entities.entity
import io.github.ayfri.kore.entities.getScoreEntity
import io.github.ayfri.kore.entities.player
import io.github.ayfri.kore.entities.selfEntity
import io.github.ayfri.kore.functions.function
import io.github.ayfri.kore.generated.EntityTypes
import io.github.ayfri.kore.scoreboard.plusAssign
import io.github.ayfri.kore.scoreboard.subtract
import io.github.ayfri.kore.functions.generatedFunctionName
import io.github.ayfri.kore.timer.onComplete
import io.github.ayfri.kore.timer.registerTimer
import io.github.ayfri.kore.timer.registerTimerWithBossBar
import io.kotest.core.spec.style.FunSpec

fun timerTests() = dataPack("timer_tests") {
	val gameTimer = registerTimer("game_timer", 200.ticks) {
		onComplete { say("Timer complete!") }
	}
	val player = player("Ayfri")

	function("start_timer") {
		gameTimer.start(player)
		gameTimer.start(player, 5.seconds)
		lines[0] assertsIs "scoreboard players set @e[limit=1,name=Ayfri,type=minecraft:player] game_timer 200"
		lines[1] assertsIs "scoreboard players set @e[limit=1,name=Ayfri,type=minecraft:player] game_timer 100"
	}

	function("stop_timer") {
		gameTimer.stop(player)
		lines[0] assertsIs "scoreboard players reset @e[limit=1,name=Ayfri,type=minecraft:player] game_timer"
		lines.size assertsIs 1
	}

	val handler = generatedFunctionName(OopConstants.timerCompleteTagName("game_timer"), listOf("say Timer complete!"))
	functions.single { it.name == handler }.toString() assertsIs "say Timer complete!"
	tags.single { it.fileName == OopConstants.timerCompleteTagName("game_timer") }.values.single().name assertsIs
		"timer_tests:$handler"

	generatedFunctions.single { it.name == OopConstants.timerCompleteFunctionPrefix("game_timer") }.toString() assertsIs """
		scoreboard players reset @s game_timer
		function #timer_tests:timer_game_timer_on_complete
	""".trimIndent()
	generatedFunctions.single { it.name == OopConstants.timerTickFunctionName("game_timer") }.toString() assertsIs """
		scoreboard players remove @e[scores={game_timer=1..}] game_timer 1
		execute as @e[scores={game_timer=0}] at @s run function timer_tests:generated_scopes/timer_game_timer_complete
	""".trimIndent()
}

class TimerTests : FunSpec({
	test("timer") {
		timerTests()
	}

	test("ifReady runs only when the timer isn't running, for a single entity or a whole group, then starts it") {
		dataPack("timer_ready") {
			val player = player("TestPlayer")
			val dash = registerTimer("dash_cd", 2.seconds)

			function("use_dash") {
				dash.ifReady(player) { say("Dash!") }
				lines[0].startsWith(
					"execute unless score @e[limit=1,name=TestPlayer,type=minecraft:player] dash_cd matches 1.. " +
						"run function timer_ready:generated_scopes/timer_dash_cd_ready_"
				) assertsIs true

				dash.ifReady(entity(limitToOne = false) { team = "red" }) { say("Dash!") }
				lines[1].startsWith(
					"execute if entity @e[team=red] unless entity @e[scores={dash_cd=1..},team=red] " +
						"run function timer_ready:generated_scopes/timer_dash_cd_ready_"
				) assertsIs true
			}

			generatedFunctions.first { it.name.startsWith(OopConstants.timerReadyHandlerPrefix("dash_cd")) }.toString() assertsIs """
				say Dash!
				scoreboard players set @e[limit=1,name=TestPlayer,type=minecraft:player] dash_cd 40
			""".trimIndent()
		}
	}

	test("a timer runs on the entity executing the command through selfEntity") {
		dataPack("timer_self") {
			val respawn = registerTimer("respawn", 5.seconds)

			function("on_death") {
				respawn.start(selfEntity())
				respawn.start(selfEntity { type = EntityTypes.PLAYER })
				lines[0] assertsIs "scoreboard players set @s respawn 100"
				lines[1] assertsIs "scoreboard players set @s[type=minecraft:player] respawn 100"

				respawn.ifReady(selfEntity()) { say("Ready!") }
				lines[2].startsWith("execute unless score @s respawn matches 1.. run function timer_self:generated_scopes/timer_respawn_ready_") assertsIs true
				val deaths = selfEntity().getScoreEntity("deaths")
				deaths += 1
				lines[3] assertsIs "scoreboard players add @s deaths 1"
				deaths.subtract(2)
				lines[4] assertsIs "scoreboard players remove @s deaths 2"
			}
		}
	}

	test("a pack rebuilt with the same name keeps its timer init") {
		repeat(2) {
			dataPack("timer_rebuild") { registerTimer("rebuild_cd", 2.seconds) }
				.generatedFunctions.any { it.name == OopConstants.timerInitFunctionName("rebuild_cd") } assertsIs true
		}
	}

	test("a timer with a boss bar fills it with the duration in ticks and hides it on completion") {
		dataPack("timer_seconds") {
			val timed = registerTimerWithBossBar("round", 5.seconds)
			timed.onComplete { say("done") }

			timed.bossBar.config.max assertsIs 100
			timed.bossBar.config.value assertsIs 100
			functions.filter { it.name.startsWith(OopConstants.timerCompleteTagName("round")) }.map { it.toString() }.sorted() assertsIs
				listOf("bossbar set timer_seconds:round_bar visible false", "say done")
			generatedFunctions.single { it.name == OopConstants.timerBarTickFunctionName("round") }.toString() assertsIs
				"execute as @e[limit=1,scores={round=0..}] store result bossbar timer_seconds:round_bar value run scoreboard players get @s round"
		}
	}
})
