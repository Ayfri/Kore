package io.github.ayfri.kore.helpers

import io.github.ayfri.kore.commands.scoreboard.scoreboard
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.entities.FakePlayer
import io.github.ayfri.kore.entities.player
import io.github.ayfri.kore.functions.function
import io.github.ayfri.kore.functions.load
import io.github.ayfri.kore.functions.tick
import io.github.ayfri.kore.helpers.maths.*
import io.github.ayfri.kore.helpers.sidebar.sidebar
import io.github.ayfri.kore.scoreboard.ScoreboardEntity
import io.github.ayfri.kore.validation.checks.UndeclaredSymbolCheck
import io.github.ayfri.kore.validation.validate
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty

class HelpersValidationTests : FunSpec({
	test("the objectives the math and sidebar helpers create for themselves are never reported as undeclared") {
		val pack = dataPack("helpers_validation") {
			val math = registerMath()
			val lobby = sidebar("lobby") {
				line("Map: Castle")
			}

			load {
				listOf("angle", "length", "sin").forEach { scoreboard.objectives.add(it) }
				lobby.create()
			}
			tick { lobby.refresh() }

			function("compute") {
				val holder = FakePlayer("#p")
				val angle = ScoreboardEntity("angle", holder)
				math.sin(angle, ScoreboardEntity("sin", holder))
				math.atan2(ScoreboardEntity("sin", holder), angle, angle)

				val vector = math.vector("velocity", player("Ayfri"))
				vector.length(ScoreboardEntity("length", holder))
				vector.normalize()
			}
		}

		pack.validate().filter { it.check == UndeclaredSymbolCheck }.shouldBeEmpty()
	}
})
