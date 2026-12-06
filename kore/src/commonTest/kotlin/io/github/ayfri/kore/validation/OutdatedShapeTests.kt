package io.github.ayfri.kore.validation

import io.github.ayfri.kore.arguments.WEAPON
import io.github.ayfri.kore.arguments.types.literals.self
import io.github.ayfri.kore.commands.execute.execute
import io.github.ayfri.kore.commands.items
import io.github.ayfri.kore.commands.say
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.features.itemmodifiers.functions.explosionDecay
import io.github.ayfri.kore.features.itemmodifiers.functions.setCount
import io.github.ayfri.kore.features.predicates.conditions.randomChance
import io.github.ayfri.kore.functions.function
import io.github.ayfri.kore.generated.MINECRAFT_VERSION
import io.github.ayfri.kore.validation.checks.OutdatedShapeCheck
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe

private const val MAIN = "data/v/function/main.mcfunction"

private fun outdated(vararg lines: String, files: Map<String, String> = emptyMap()) =
	Validation.validatePack(mapOf(MAIN to lines.joinToString("\n")) + files).filter { it.check == OutdatedShapeCheck }
		.map { "${it.location.line} ${it.message}" }

private fun renamed(line: Int, label: String, old: String) =
	"$line writes an inline $label with `$old` instead of `type`, so Minecraft $MINECRAFT_VERSION doesn't load the function"

private fun blockState(line: Int, key: String) =
	"$line writes the `$key` of an entity or a block entity with `Name` and `Properties`, which Minecraft $MINECRAFT_VERSION reads as `id` and `properties`, so it gets air"

class OutdatedShapeTests : FunSpec({
	test("an inline item modifier or predicate without type and an entity block state with Name are reported") {
		outdated(
			"""item modify entity @s weapon.mainhand {function:"minecraft:set_count",count:1}""",
			"""execute if predicate {condition:"minecraft:random_chance",chance:0.5} run say hi""",
			"""summon block_display ~ ~ ~ {block_state:{Name:"minecraft:stone"}}""",
			"""item modify entity @s weapon.mainhand [{"function":"minecraft:explosion_decay"},{type:"minecraft:set_count",count:1}]""",
			"""loot give @s loot {pools:[{rolls:1,entries:[{type:"minecraft:item",name:"minecraft:stone",functions:[{function:"minecraft:set_count",count:2,conditions:[{condition:"minecraft:random_chance",chance:0.5}]}]}]}]}""",
			"""summon falling_block ~ ~ ~ {BlockState:{Name:"minecraft:sand"},Passengers:[{id:"minecraft:block_display",block_state:{Name:"minecraft:stone",Properties:{}}}]}""",
			"""item modify entity @s weapon.mainhand {count:1}""",
			"""summon minecart ~ ~ ~ {DisplayState:{Name:"minecraft:tnt"}}""",
			"""setblock ~ ~ ~ moving_piston{blockState:{Name:"minecraft:stone"}}""",
		) shouldBe listOf(
			renamed(1, "item modifier", "function"),
			renamed(2, "predicate", "condition"),
			blockState(3, "block_state"),
			renamed(4, "item modifier", "function"),
			renamed(5, "predicate", "condition"),
			renamed(5, "item modifier", "function"),
			blockState(6, "BlockState"),
			blockState(6, "block_state"),
			"7 writes an inline item modifier without `type`, which Minecraft $MINECRAFT_VERSION requires to load the function",
			blockState(8, "DisplayState"),
			blockState(9, "blockState"),
		)
	}

	test("the shapes of the targeted version, ids, user data and item components pass") {
		outdated(
			"""item modify entity @s weapon.mainhand {type:"minecraft:set_count",count:1,conditions:[{type:"minecraft:random_chance",chance:0.5}]}""",
			"item modify entity @s weapon.mainhand minecraft:some_modifier",
			"""execute if predicate {"type":"minecraft:random_chance","chance":0.5} run say hi""",
			"""summon block_display ~ ~ ~ {block_state:{id:"minecraft:oak_log",properties:{axis:"x"}}}""",
			"""summon block_display ~ ~ ~ {block_state:"minecraft:stone"}""",
			"""summon marker ~ ~ ~ {data:{block_state:{Name:"minecraft:stone"}}}""",
			"""data modify storage v:s saved set value {block_state:{Name:"minecraft:stone"}}""",
			"""give @s oak_log[block_state={axis:"x"}]""",
			"""summon item ~ ~ ~ {Item:{id:"minecraft:stone",components:{"minecraft:custom_data":{block_state:{Name:"x"}}}}}""",
		).shouldBeEmpty()
	}

	test("a click event command is read, and a pack made for other versions is never reported") {
		outdated("""tellraw @a {text:"x",click_event:{action:"run_command",command:"/item modify entity @s weapon {function:\"minecraft:set_count\",count:1}"}}""") shouldBe
			listOf(renamed(1, "item modifier", "function"))
		outdated(
			"""item modify entity @s weapon.mainhand {function:"minecraft:set_count",count:1}""",
			files = mapOf("pack.mcmeta" to """{"pack":{"pack_format":4,"description":""}}"""),
		).shouldBeEmpty()
	}

	test("the inline item modifiers and predicates Kore writes pass") {
		dataPack("v") {
			function("main") {
				items.modify(self(), WEAPON.MAINHAND) {
					setCount(1)
					explosionDecay()
				}
				execute {
					ifCondition { predicate { randomChance(0.5f) } }
					run { say("hi") }
				}
			}
		}.validate().shouldBeEmpty()
	}
})
