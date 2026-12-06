package io.github.ayfri.kore.commands

import io.github.ayfri.kore.arguments.components.predicate
import io.github.ayfri.kore.arguments.types.literals.allPlayers
import io.github.ayfri.kore.arguments.types.literals.self
import io.github.ayfri.kore.assertions.assertsIs
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.functions.load
import io.github.ayfri.kore.generated.ItemComponentTypes
import io.github.ayfri.kore.generated.Items
import io.kotest.core.spec.style.FunSpec

fun Function.clearTests() {
	clear() assertsIs "clear"
	clear(self()) assertsIs "clear @s"
	clear(self(), Items.STONE) assertsIs "clear @s minecraft:stone"
	clear(self(), Items.STONE, 1) assertsIs "clear @s minecraft:stone 1"
	clear(item = Items.STONE) assertsIs "clear @s minecraft:stone"
	clear(allPlayers(), maxCount = 0) assertsIs "clear @a * 0"
	clear(maxCount = 0) assertsIs "clear @s * 0"
	clear(self(), Items.STONE.predicate {
		!ItemComponentTypes.DAMAGE
	}) assertsIs "clear @s minecraft:stone[!damage]"
}

class ClearCommandTests : FunSpec({
	test("clear") {
		dataPack("unit_tests") {
			load { clearTests() }
		}
	}
})
