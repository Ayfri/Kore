package io.github.ayfri.kore

import io.github.ayfri.kore.arguments.numbers.seconds
import io.github.ayfri.kore.arguments.numbers.ticks
import io.github.ayfri.kore.assertions.assertsIs
import io.github.ayfri.kore.commands.say
import io.github.ayfri.kore.entities.player
import io.github.ayfri.kore.functions.function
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
