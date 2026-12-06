package io.github.ayfri.kore.commands

import io.github.ayfri.kore.arguments.CONTAINER
import io.github.ayfri.kore.arguments.HOTBAR
import io.github.ayfri.kore.arguments.PLAYER
import io.github.ayfri.kore.arguments.chatcomponents.textComponent
import io.github.ayfri.kore.arguments.colors.Color
import io.github.ayfri.kore.arguments.components.predicate
import io.github.ayfri.kore.arguments.enums.DataType
import io.github.ayfri.kore.arguments.enums.HeightMap
import io.github.ayfri.kore.arguments.maths.Axes
import io.github.ayfri.kore.arguments.maths.vec3
import io.github.ayfri.kore.arguments.numbers.PosNumber
import io.github.ayfri.kore.arguments.numbers.ranges.rangeOrInt
import io.github.ayfri.kore.arguments.numbers.ranges.rangeOrIntEnd
import io.github.ayfri.kore.arguments.numbers.relativeRot
import io.github.ayfri.kore.arguments.numbers.rot
import io.github.ayfri.kore.arguments.scores.score
import io.github.ayfri.kore.arguments.selector.Sort
import io.github.ayfri.kore.arguments.selector.scores
import io.github.ayfri.kore.arguments.types.literals.allEntities
import io.github.ayfri.kore.arguments.types.literals.allPlayers
import io.github.ayfri.kore.arguments.types.literals.literal
import io.github.ayfri.kore.arguments.types.literals.nearestEntity
import io.github.ayfri.kore.arguments.types.literals.nearestPlayer
import io.github.ayfri.kore.arguments.types.literals.rotation
import io.github.ayfri.kore.arguments.types.literals.self
import io.github.ayfri.kore.arguments.types.literals.uuid
import io.github.ayfri.kore.arguments.types.resources.FunctionArgument
import io.github.ayfri.kore.assertions.assertsIs
import io.github.ayfri.kore.commands.execute.Anchor
import io.github.ayfri.kore.commands.execute.BlocksTestMode
import io.github.ayfri.kore.commands.execute.Relation
import io.github.ayfri.kore.commands.execute.execute
import io.github.ayfri.kore.commands.scoreboard.scoreboard
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.features.predicates.conditions.randomChance
import io.github.ayfri.kore.features.predicates.predicate
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.functions.function
import io.github.ayfri.kore.functions.generatedFunction
import io.github.ayfri.kore.functions.generatedFunctionName
import io.github.ayfri.kore.functions.load
import io.github.ayfri.kore.generated.*
import io.github.ayfri.kore.utils.debugEntity
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

fun Function.executeTests() {
	val testEntity = debugEntity()
	val scores = listOf("a", "b", "c")
	scores.forEachIndexed { index, it ->
		scoreboard.objectives.add(it)
		scoreboard.players.set(testEntity.selector, it, index)
	}

	val selectorAsString = testEntity.selector.asString()
	execute {
		ifCondition {
			scores.forEachIndexed { index, it -> score(testEntity.selector, it, rangeOrInt(index)) }
		}

		run {
			debug("Validated ifCondition with multiple scores", Color.GREEN)
		}
	} assertsIs """
		execute if score $selectorAsString a matches 0 if score $selectorAsString b matches 1 if score $selectorAsString c matches 2 run tellraw @a {type:text,color:green,text:"Validated ifCondition with multiple scores"}
	""".trimIndent()

	val testFunction = datapack.function("test_execute_direct_return") {
		say("is executing test_execute_direct_return")
	}

	execute {
		asTarget(allEntities(true) {
			sort = Sort.RANDOM
		})

		run(testFunction)
	} assertsIs """
		execute as @e[limit=1,sort=random] run function ${testFunction.namespace}:${testFunction.name}
	""".trimIndent()

	execute {
		ifCondition {
			entity(allPlayers())
			inverted { score(self(), "frozen", rangeOrInt(1)) }
		}
		unlessCondition {
			inverted { entity(allEntities()) }
		}
		run { say("inverted") }
	} assertsIs """
		execute if entity @a unless score @s frozen matches 1 if entity @e run say inverted
	""".trimIndent()

	execute {
		at(self())
		run("named_run") {
			say("a")
			say("b")
		}
	} assertsIs """
		execute at @s run function ${datapack.name}:${datapack.configuration.generatedFunctionsFolder}/named_run
	""".trimIndent()

	execute {
		at(testEntity.selector)

		run {
			say("test")
		}
	} assertsIs """
		execute at $selectorAsString run say test
	""".trimIndent()

	execute {
		align(Axes.XY)
		anchored(Anchor.EYES)
		facing(vec3())

		run {
			say("test")
		}
	} assertsIs """
		execute align xy anchored eyes facing ~ ~ ~ run say test
	""".trimIndent()

	execute {
		facingEntity(testEntity.selector, Anchor.FEET)
		inDimension(Dimensions.THE_END)
		on(Relation.ATTACKER)
		positioned(vec3(1, 2, 3))

		run {
			say("test")
		}
	} assertsIs """
		execute facing entity $selectorAsString feet in minecraft:the_end on attacker positioned 1.0 2.0 3.0 run say test
	""".trimIndent()

	execute {
		positionedAs(testEntity.selector)
		positionedOver(HeightMap.OCEAN_FLOOR)
		rotated(rotation(1.relativeRot, 2.rot))

		run {
			say("test")
		}
	} assertsIs """
		execute positioned as $selectorAsString positioned over ocean_floor rotated ~1 2 run say test
	""".trimIndent()

	execute {
		rotatedAs(testEntity.selector)
		summon(EntityTypes.BLOCK_DISPLAY)

		run {
			say("test")
		}
	} assertsIs """
		execute rotated as $selectorAsString summon minecraft:block_display run say test
	""".trimIndent()

	execute {
		ifCondition {
			biome(vec3(), Tags.Worldgen.Biome.HasStructure.ANCIENT_CITY)
			block(vec3(), Blocks.AIR)
			block(vec3(), Tags.Block.CORAL_BLOCKS)
			blocks(vec3(PosNumber.Type.LOCAL), vec3(1, 2, 3), vec3(4, 5, 6), BlocksTestMode.MASKED)
			data(self(), "test")
			dimension(Dimensions.THE_END)
			entity(testEntity.selector)
			items(vec3(), PLAYER.CURSOR, Items.AIR.predicate())
			function(FunctionArgument("test", datapack.name))
			loaded(vec3(-2, -2, -2))
			predicate("test")
			slots(self(), HOTBAR)
			slots(vec3(1.5, 64.2, -0.5), CONTAINER)
		}

		unlessCondition {
			score(testEntity.selector, "test", rangeOrIntEnd(1))
		}

		storeResult {
			block(vec3(), "test", DataType.BYTE, 1.0)
		}

		run {
			say("test")
		}
	} assertsIs """
		execute
			if biome ~ ~ ~ #minecraft:has_structure/ancient_city
			if block ~ ~ ~ minecraft:air
			if block ~ ~ ~ #minecraft:coral_blocks
			if blocks ^ ^ ^ 1 2 3 4 5 6 masked
			if data entity @s test
			if dimension minecraft:the_end
			if entity $selectorAsString
			if items block ~ ~ ~ player.cursor minecraft:air
			if function ${datapack.name}:test
			if loaded -2 -2 -2
			if predicate test
			if slots entity @s hotbar.*
			if slots block 1 64 -1 container.*
			unless score $selectorAsString test matches ..1
			store result block ~ ~ ~ test byte 1
		run
			say test
	""".trimIndent().replace(Regex("\\s*\n\\s*"), " ")

	val scoreName = "test"

	fun ifScoreMatches(matches: String) = "if score $selectorAsString $scoreName matches $matches"
	fun ifScoreRelation(relation: String) =
		"if score $selectorAsString $scoreName $relation $selectorAsString $scoreName"

	execute {
		ifCondition {
			val score = score(testEntity.selector, scoreName)

			score lessThan 1
			score lessThanOrEqualTo 1
			score equalTo 1
			score greaterThanOrEqualTo 1
			score greaterThan 1

			score lessThan score
			score lessThanOrEqualTo score
			score equalTo score
			score greaterThanOrEqualTo score
			score greaterThan score

			score matches 1..5
			score matches rangeOrInt(1)
		}

		run {
			say("test")
		}
	} assertsIs """
		execute ${ifScoreMatches("..0")} ${ifScoreMatches("..1")} ${ifScoreMatches("1")} ${ifScoreMatches("1..")} ${
		ifScoreMatches(
			"2.."
		)
	}
		${ifScoreRelation("<")} ${ifScoreRelation("<=")} ${ifScoreRelation("=")} ${ifScoreRelation(">=")} ${
		ifScoreRelation(
			">"
		)
	}
		${ifScoreMatches("1..5")} ${ifScoreMatches("1")}
		run say test
	""".trimIndent().replace("\n", " ")

	execute {
		storeSuccess {
			bossBarValue("test")
		}

		run {
			say("test")
		}
	} assertsIs """
		execute store success bossbar test value run say test
	""".trimIndent()

	execute {
		ifCondition(datapack.predicate("random_chance") {
			randomChance(0.5f)
		})

		run {
			say("Hello 50% of the time!")
		}
	} assertsIs """
		execute if predicate ${datapack.name}:random_chance run say Hello 50% of the time!
	""".trimIndent()


	execute {
		storeResult {
			score(literal("#temp"), "simplenergy.data")
		}
		ifCondition {
			entity(allEntities {
				scores {
					score("energy.transfer_rate") greaterThanOrEqualTo 1
				}
			})
		}
	} assertsIs """
		execute store result score #temp simplenergy.data if entity @e[scores={energy.transfer_rate=1..}]
	""".trimIndent()

	execute {
		ifCondition {
			predicate {
				randomChance(0.5f)
			}
		}

		run {
			say("Using inline predicate")
		}
	} assertsIs """
		execute if predicate {type:"minecraft:random_chance",chance:0.5d} run say Using inline predicate
	""".trimIndent()

	execute {
		run(testFunction)

		run {
			say("hello")
		}

		asTarget(allEntities())

		run {
			say("hi")
		}
	} assertsIs """
		execute as @e run say hi
	""".trimIndent()

	execute {
		asTarget(allPlayers())

		run {
			tellraw(allPlayers(), textComponent("test"))
		}
	} assertsIs """
		execute as @a run tellraw @a test
	""".trimIndent()

	execute {
		asTarget(allEntities(true))

		run {
			tellraw(allEntities(true), textComponent("test"))
		}
	} assertsIs """
		execute as @e[limit=1] run tellraw @s test
	""".trimIndent()

	execute {
		asTarget(allEntities(true) { tag = "a" })
		run { kill(allEntities(true) { tag = "a" }) }
	} assertsIs "execute as @e[limit=1,tag=a] run kill @s"

	execute {
		asTarget(allEntities(true))
		run { kill(allPlayers(true)) }
	} assertsIs "execute as @e[limit=1] run kill @a[limit=1]"

	execute {
		asTarget(allEntities(true) { sort = Sort.NEAREST })
		at(allEntities(true) { sort = Sort.NEAREST })
		run { kill(allEntities(true) { sort = Sort.NEAREST }) }
	} assertsIs "execute as @e[limit=1,sort=nearest] at @s run kill @e[limit=1,sort=nearest]"

	execute {
		asTarget(allEntities(true))
		positioned(vec3(0, 64, 0))
		run { kill(allEntities(true)) }
	} assertsIs "execute as @e[limit=1] positioned 0 64 0 run kill @s"

	execute {
		asTarget(allEntities(true))
		on(Relation.OWNER)
		run { kill(allEntities(true)) }
	} assertsIs "execute as @e[limit=1] on owner run kill @e[limit=1]"

	execute {
		asTarget(uuid("00000000-0000-0000-0000-000000000000"))
		summon(EntityTypes.PIG)
		run { kill(uuid("00000000-0000-0000-0000-000000000000")) }
	} assertsIs "execute as 00000000-0000-0000-0000-000000000000 summon minecraft:pig run kill 00000000-0000-0000-0000-000000000000"

	execute {
		asTarget(uuid("00000000-0000-0000-0000-000000000000"))

		run {
			tellraw(uuid("00000000-0000-0000-0000-000000000000"), textComponent("test"))
		}
	} assertsIs """
		execute as 00000000-0000-0000-0000-000000000000 run tellraw @s test
	""".trimIndent()

	execute {
		asTarget(uuid("00000000-0000-0000-0000-000000000000"))

		run {
			tellraw(allPlayers(), textComponent("test"))
		}
	} assertsIs """
		execute as 00000000-0000-0000-0000-000000000000 run tellraw @a test
	""".trimIndent()

	execute {
		run { say("hi") }
	} assertsIs "execute run say hi"

	execute {
		asTarget(allPlayers())
		at(allPlayers())
		asTarget(allEntities { type = EntityTypes.ZOMBIE })
		at(allEntities { type = EntityTypes.ZOMBIE })
		asTarget(nearestEntity())
		at(nearestEntity())
		asTarget(nearestPlayer())
		at(nearestPlayer())
		asTarget(self())
		at(self())
		run { say("hi") }
	} assertsIs "execute as @a at @a as @e[type=minecraft:zombie] at @e[type=minecraft:zombie] as @n at @n as @p at @p as @s at @s run say hi"

	val tracerPositions = "execute positioned ~ ~2 ~ positioned ~-3 ~ ~5 positioned 10 64 -5 rotated 90 -30 " +
		"in minecraft:the_nether in minecraft:overworld in minecraft:the_end run say hi"
	execute {
		positioned(vec3(0, 2, 0).relative)
		positioned(vec3(-3, 0, 5).relative)
		positioned(vec3(10, 64, -5))
		rotated(rotation(90, -30))
		inDimension(Dimensions.THE_NETHER)
		inDimension(Dimensions.OVERWORLD)
		inDimension(Dimensions.THE_END)
		run { say("hi") }
	}.also { it.toString() shouldBe tracerPositions } assertsIs tracerPositions

	execute {
		ifCondition {
			stopwatch(stopWatch("my_timer"), rangeOrInt(100))
		}

		run {
			say("stopwatch reached 100")
		}
	} assertsIs """
		execute if stopwatch unit_tests:my_timer 100 run say stopwatch reached 100
	""".trimIndent()

	execute {
		ifCondition {
			entity(testEntity.selector)
		}

		run {
			if (false) say("never")
		}
	} assertsIs """
		execute if entity $selectorAsString
	""".trimIndent()

	val condition = true

	execute {
		at(testEntity.selector)

		run {
			if (condition) say("test")
		}
	} assertsIs """
		execute at $selectorAsString run say test
	""".trimIndent()

	val things = listOf("a", "b", "c")

	execute {
		run {
			things.forEach { say(it) }
		}
	} assertsIs "execute run function ${datapack.name}:${datapack.configuration.generatedFunctionsFolder}/load_3ffa686c"

	datapack.generatedFunctions.last().commandLines assertsIs listOf("say a", "say b", "say c")

	datapack.function("machines/process", "other_ns") {
		execute {
			run {
				say("x")
				say("y")
			}
		}
	}
	datapack.generatedFunctions.last().asId() assertsIs "other_ns:generated_scopes/${generatedFunctionName("process", listOf("say x", "say y"))}"

	datapack.generatedFunction("process_1a2b3c", "other_ns") {
		execute {
			run {
				say("nested")
				say("twice")
			}
		}
	}
	datapack.generatedFunctions.first { it.lines == listOf("say nested", "say twice") }.asId() assertsIs
		"other_ns:generated_scopes/${generatedFunctionName("process", listOf("say nested", "say twice"))}"

	datapack.function("outer", "other_ns") {
		execute {
			run {
				say("a")
				execute {
					run {
						say("b")
						say("c")
					}
				}
			}
		}
	}
	datapack.generatedFunctions.first { it.lines == listOf("say b", "say c") }.asId() assertsIs
		"other_ns:generated_scopes/${generatedFunctionName("outer", listOf("say b", "say c"))}"
}

class ExecuteCommandTests : FunSpec({
	test("execute") {
		dataPack("unit_tests") {
			load { executeTests() }
		}
	}
})
