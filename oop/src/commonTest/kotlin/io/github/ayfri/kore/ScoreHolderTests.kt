package io.github.ayfri.kore

import io.github.ayfri.kore.arguments.components.item.enchantment
import io.github.ayfri.kore.arguments.components.item.enchantments
import io.github.ayfri.kore.arguments.enums.Relation
import io.github.ayfri.kore.arguments.numbers.ranges.rangeOrInt
import io.github.ayfri.kore.arguments.numbers.ranges.rangeOrIntStart
import io.github.ayfri.kore.assertions.assertsIs
import io.github.ayfri.kore.commands.execute.execute
import io.github.ayfri.kore.commands.say
import io.github.ayfri.kore.data.item.builders.itemStack
import io.github.ayfri.kore.entities.FakePlayer
import io.github.ayfri.kore.entities.entity
import io.github.ayfri.kore.entities.fakePlayer
import io.github.ayfri.kore.entities.player
import io.github.ayfri.kore.entities.setScore
import io.github.ayfri.kore.functions.function
import io.github.ayfri.kore.generated.Enchantments
import io.github.ayfri.kore.generated.Items
import io.github.ayfri.kore.items.toNbt
import io.github.ayfri.kore.scoreboard.*
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class ScoreHolderTests : FunSpec({
	test("fake players are emitted as bare score holders instead of name selectors") {
		val datapack = dataPack("oop_tests") {}

		val scores = datapack.function("fake_player_scores") {
			val total = fakePlayer("total")
			val line = FakePlayer("§0")

			total.setScore("game", 5)
			line.setScore("sidebar", -1)
			ScoreboardEntity("game", total).add(3)
		}

		scores.toString() assertsIs """
			scoreboard players set #total game 5
			scoreboard players set §0 sidebar -1
			scoreboard players add #total game 3
		""".trimIndent()
	}

	test("fake players refuse to produce an entity selector") {
		shouldThrow<IllegalStateException> { fakePlayer("total").asSelector() }
	}

	test("score operations cover both score operands and int constants") {
		val datapack = dataPack("oop_tests") {}

		val operations = datapack.function("score_operations") {
			val wave = ScoreboardEntity("game", fakePlayer("wave"))
			val kills = ScoreboardEntity("game", player("Ayfri"))

			wave += kills
			wave *= 2
			wave /= 2
			wave %= 2
			wave maxWith kills
			wave swapWith kills
		}

		operations.toString() assertsIs """
			scoreboard players operation #wave game += @e[limit=1,name=Ayfri,type=minecraft:player] game
			scoreboard objectives add kore_constants dummy
			scoreboard players set #2 kore_constants 2
			scoreboard players operation #wave game *= #2 kore_constants
			scoreboard players operation #wave game /= #2 kore_constants
			scoreboard players operation #wave game %= #2 kore_constants
			scoreboard players operation #wave game > @e[limit=1,name=Ayfri,type=minecraft:player] game
			scoreboard players operation #wave game >< @e[limit=1,name=Ayfri,type=minecraft:player] game
		""".trimIndent()
	}

	test("score conditions test a handle against a range or another handle") {
		val datapack = dataPack("oop_tests") {}

		val conditions = datapack.function("score_conditions") {
			val wave = ScoreboardEntity("game", fakePlayer("wave"))
			val kills = ScoreboardEntity("game", player("Ayfri"))
			val team = ScoreboardEntity("game", entity(limitToOne = false) { team = "red" })

			execute {
				ifCondition {
					score(wave, rangeOrIntStart(3))
					score(kills, Relation.GREATER_THAN, wave)
					score(team, rangeOrInt(1))
				}
				run { say("go") }
			}
		}

		conditions.toString() assertsIs "execute if score #wave game matches 3.. " +
			"if score @e[limit=1,name=Ayfri,type=minecraft:player] game > #wave game " +
			"if entity @e[scores={game=1},team=red] run say go"
	}

	test("comparing the score of several entities fails, the game reads a single holder on each side") {
		dataPack("oop_tests") {
			function("group_comparison") {
				val wave = ScoreboardEntity("game", fakePlayer("wave"))
				val team = ScoreboardEntity("game", entity(limitToOne = false) { team = "red" })
				shouldThrow<IllegalArgumentException> {
					execute { ifCondition { score(team, Relation.GREATER_THAN, wave) } }
				}
			}
		}
	}

	test("item stacks expose the item nbt compound used by data commands") {
		val stack = itemStack(Items.DIAMOND_SWORD, 3) {
			enchantments {
				enchantment(Enchantments.SHARPNESS, 5)
			}
		}

		stack.toNbt().toString() shouldBe
			"""{id:"minecraft:diamond_sword",count:3,components:{enchantments:{"minecraft:sharpness":5}}}"""
	}
})
