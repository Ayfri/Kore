package io.github.ayfri.kore.gametest

import io.github.ayfri.kore.arguments.numbers.ticks
import io.github.ayfri.kore.arguments.types.literals.literal
import io.github.ayfri.kore.commands.schedule
import io.github.ayfri.kore.commands.scoreboard.Operation
import io.github.ayfri.kore.commands.scoreboard.scoreboard
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.features.damagetypes.damageType
import io.github.ayfri.kore.features.damagetypes.types.Scaling
import io.github.ayfri.kore.functions.function
import io.github.ayfri.kore.functions.load
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

class CommandGameTests : FunSpec({
	gameTest("scoreboard operations") {
		load(dataPack("gt_scores") {
			load { scoreboard.objectives { add("gt") } }
			function("run") {
				scoreboard.objective(literal("#a"), "gt") { set(6) }
				scoreboard.objective(literal("#b"), "gt") { set(7) }
				scoreboard.objective(literal("#a"), "gt") { operation(Operation.MULTIPLY, literal("#b"), "gt") }
			}
		})

		command("function gt_scores:run")
		score("#a", "gt") shouldBe 42
	}

	gameTest("schedule runs after its delay") {
		load(dataPack("gt_schedule") {
			load { scoreboard.objectives { add("gt_schedule") } }
			function("run") {
				scoreboard.objective(literal("#fired"), "gt_schedule") { set(0) }
				schedule(5.ticks) { scoreboard.objective(literal("#fired"), "gt_schedule") { set(1) } }
			}
		})

		command("function gt_schedule:run")
		List(6) {
			ticks(1)
			score("#fired", "gt_schedule")
		} shouldBe listOf(0, 0, 0, 0, 1, 1)
	}

	gameTest("load reports what the game refuses") {
		shouldThrow<AssertionError> {
			load(dataPack("gt_broken") { function("broken") { addLine("not_a_command") } })
		}.message shouldContain "gt_broken:broken"
	}

	gameTest("load refuses the resources only read when the world starts") {
		shouldThrow<IllegalArgumentException> {
			load(dataPack("gt_world_only") { damageType("hit", "hit", Scaling.NEVER) })
		}.message shouldContain "damage_type"
	}
})
