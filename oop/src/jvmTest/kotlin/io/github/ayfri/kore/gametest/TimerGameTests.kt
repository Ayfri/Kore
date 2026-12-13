package io.github.ayfri.kore.gametest

import io.github.ayfri.kore.arguments.numbers.ticks
import io.github.ayfri.kore.arguments.types.literals.literal
import io.github.ayfri.kore.commands.scoreboard.scoreboard
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.entities.entity
import io.github.ayfri.kore.functions.function
import io.github.ayfri.kore.functions.load
import io.github.ayfri.kore.generated.EntityTypes
import io.github.ayfri.kore.timer.registerTimer
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class TimerGameTests : FunSpec({
	gameTest("a timer completes once, on its last tick") {
		load(dataPack("gt_timer") {
			load { scoreboard.objectives { add("gt_timer") } }
			val countdown = registerTimer("countdown", 5.ticks) {
				onComplete { scoreboard.objective(literal("#done"), "gt_timer") { add(1) } }
			}
			val marker = entity(EntityTypes.MARKER) { tag = "gt_timer" }

			function("start") {
				addLine("summon minecraft:marker 0 0 0 {Tags:[\"gt_timer\"]}")
				scoreboard.objective(literal("#done"), "gt_timer") { set(0) }
				countdown.start(marker)
			}
		})

		command("function gt_timer:start")
		List(7) {
			ticks(1)
			score("#done", "gt_timer")
		} shouldBe listOf(0, 0, 0, 0, 1, 1, 1)
	}
})
