package io.github.ayfri.kore.validation

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.arguments.chatcomponents.textComponent
import io.github.ayfri.kore.arguments.maths.vec3
import io.github.ayfri.kore.arguments.types.literals.allPlayers
import io.github.ayfri.kore.arguments.types.literals.literal
import io.github.ayfri.kore.arguments.types.literals.self
import io.github.ayfri.kore.assertions.assertsIs
import io.github.ayfri.kore.assertions.assertsIsInvalid
import io.github.ayfri.kore.commands.PlaySoundMixer
import io.github.ayfri.kore.commands.command
import io.github.ayfri.kore.commands.effect
import io.github.ayfri.kore.commands.execute.execute
import io.github.ayfri.kore.commands.kill
import io.github.ayfri.kore.commands.playSound
import io.github.ayfri.kore.commands.say
import io.github.ayfri.kore.commands.setBlock
import io.github.ayfri.kore.commands.summon
import io.github.ayfri.kore.commands.teleport
import io.github.ayfri.kore.commands.tellraw
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.functions.function
import io.github.ayfri.kore.generated.Blocks
import io.github.ayfri.kore.generated.DEFAULT_PACK_FORMAT
import io.github.ayfri.kore.generated.Effects
import io.github.ayfri.kore.generated.EntityTypes
import io.github.ayfri.kore.generated.MINECRAFT_VERSION
import io.github.ayfri.kore.generated.SoundEvents
import io.github.ayfri.kore.pack.maxFormat
import io.github.ayfri.kore.pack.minFormat
import io.github.ayfri.kore.pack.pack
import io.github.ayfri.kore.validation.checks.CommandSyntaxCheck
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

private val current get() = DataPack.DEFAULT_PACK_FORMAT.major

private fun diagnosticsOfFile(content: String) =
	Validation.validatePack(mapOf("data/v/function/main.mcfunction" to content))
		.filter { it.check == CommandSyntaxCheck }
		.map(Diagnostic::toString)

private fun errorOf(command: String) = diagnosticsOfFile(command).map { it.removePrefix("[command-syntax] function v:main, line 1: ") }

private const val CONTINUED_AT_END = "the last line ends with `\\`, with no line to continue it, the game drops the whole function"

class CommandSyntaxTests : FunSpec({
	test("commands the game reads are silent") {
		diagnosticsOfFile(
			listOf(
				"execute as @a at @s if score @s o matches 1.. run tp @s ~ ~1 ~",
				"execute if entity @s",
				"tell @a hi",
				"return run function a:b",
				"tp @s ^ ^ ^1",
				"scoreboard players set \$x[ o 1",
				"tellraw @a {text:\"]\"}",
				"loot give @s loot {pools:[]}",
				"data get entity @s Inventory[{Slot:0b}].id",
				"schedule function a:b 1t append",
				"playsound minecraft:block.note_block.pling master @a ~ ~ ~ 1 2",
				"say  two  spaces",
				"tellraw @a  {text:\"x\"}",
				"\$tp @s $(position)",
				"# tp @s extra words",
				"   execute as @a \\",
				"      run kill @s",
			).joinToString("\n")
		).shouldBeEmpty()
	}

	test("assertsIs refuses a command the game can't read and assertsIsInvalid accepts it") {
		val invalid = command("kill", literal("not a target"))

		shouldThrow<IllegalStateException> { invalid assertsIs "kill not a target" }.message!! shouldContain "Use assertsIsInvalid"
		invalid assertsIsInvalid "kill not a target"
		shouldThrow<AssertionError> { invalid assertsIsInvalid "kill" }
	}

	test("numbers and coordinates are read like the game does, on every platform") {
		diagnosticsOfFile(
			listOf(
				"tp @s 5. .5 -.5",
				"setblock ~ ~1.5 ~ stone",
				"playsound a:b master @a ~ ~ ~ 1 2.00000001",
				"tp @s @e[limit = 1 , type=pig]",
				"tp @s @e[nbt={a:\"],\"},limit=1]",
				"tp @s @p",
			).joinToString("\n")
		).shouldBeEmpty()
	}

	test("a number outside its bounds or of the wrong shape is reported") {
		errorOf("playsound minecraft:block.note_block.pling master @a ~ ~ ~ 1 3") shouldBe
			listOf("column 62: expected a number of at most 2.0, found `3`")
		errorOf("effect give @s speed 10 256") shouldBe listOf("column 25: expected an integer of at most 255, found `256`")
		errorOf("effect give @s speed 5.") shouldBe listOf("column 22: expected `infinite` or an integer, found `5.`")
		errorOf("setblock ~ ~ 1.5 stone") shouldBe listOf("column 14: expected an integer, found `1.5`")
		errorOf("setblock ~ ~ 1e2 stone") shouldBe listOf("column 15: expected a space, found `e2`")
	}

	test("coordinates mixing `^` with others are reported") {
		errorOf("tp @s ~ ^ ~") shouldBe listOf("column 9: expected a coordinate without `^` or the end of the line, found `^`")
		errorOf("setblock ^ ~ ^ stone") shouldBe listOf("column 12: expected a `^` coordinate, found `~`")
		errorOf("execute rotated ^ ^ run say hi") shouldBe listOf("column 17: expected `as` or a coordinate without `^`, found `^`")
	}

	test("a selector of several entities is reported where a single one is expected") {
		val single = "expected a number, a single entity (`limit=1`) or the end of the line"
		errorOf("tp @s @e") shouldBe listOf("column 7: $single, found `@e`")
		errorOf("tp @s @e[limit=2]") shouldBe listOf("column 7: $single, found `@e[limit=2]`")
		errorOf("tp @s @p[limit=2]") shouldBe listOf("column 7: $single, found `@p[limit=2]`")
		errorOf("tp @s @a[nbt={limit:1}]") shouldBe listOf("column 7: $single, found `@a[nbt={limit:1}]`")
	}

	test("a selector that may select other entities than players is reported where only players are accepted") {
		val players = "a selector of players only (`@a`, `@p`, `@r`, `@s` or `type=player`)"
		listOf("@e", "@e[team=red]", "@n", "@e[scores={a=1}]", "@e[type=!player]", "@e[type=zombie]").forEach {
			errorOf("bossbar set a:b players $it") shouldBe listOf("column 25: expected $players, found `$it`")
		}
		diagnosticsOfFile(
			listOf("@a", "@p", "@r", "@s", "@e[type=player]", "@e[type=minecraft:player]", "@e[level=1..]", "@e[gamemode=!creative]", "@n[advancements={a:b=true}]", "Steve")
				.joinToString("\n") { "bossbar set a:b players $it" }
		).shouldBeEmpty()
	}

	test("an option the game takes once is reported when it is repeated, a negated one can be repeated") {
		fun team(options: String) = errorOf("kill @e[$options]")
		team("team=red,team=") shouldBe listOf("column 6: expected no second `team` option, found `@e[team=red,team=]`")
		team("limit=1,limit=2") shouldBe listOf("column 6: expected no second `limit` option, found `@e[limit=1,limit=2]`")
		team("type=!zombie,type=skeleton").size shouldBe 1
		team("team=!a,team=b").size shouldBe 1
		team("name=!a,name=b").size shouldBe 1
		listOf("team=!a,team=!b", "type=!zombie,type=!skeleton", "type=#a,type=#b", "type=#a,type=!zombie", "tag=a,tag=b", "nbt={},nbt={}", "predicate=a:b,predicate=a:c").forEach {
			team(it).shouldBeEmpty()
		}
	}

	test("ids, ranges, times, inline data and fixed words are read like the game does") {
		diagnosticsOfFile(
			listOf(
				"function #a:b/c.d-e_f",
				"data merge storage a..b/ {}",
				"data merge entity @s  {Tags:[\"a b\"]}",
				"execute if score @s o matches ..-1 run say a",
				"execute if score @s o matches 1.. run say a",
				"execute if stopwatch a:b .5..1.5 run say a",
				"execute if stopwatch a:b 5. run say a",
				"execute align zx anchored eyes if biome ~ ~ ~ #minecraft:is_forest run say a",
				"execute if predicate {condition:\"a b\"} run say a",
				"execute unless predicate [{condition:\"a\"}] run say a",
				"loot give @s loot a:b",
				"dialog show @s a:b",
				"schedule function a:b 0.5s",
				"title @a times 0 1.5d 0t",
				"time add -5",
				"scoreboard players operation @s a >< @p b",
				"team join red @a",
				"op Steve",
			).joinToString("\n")
		).shouldBeEmpty()
	}

	test("a malformed id, range, time, compound tag or fixed word is reported") {
		errorOf("function A:b") shouldBe listOf("column 10: expected an id, found `A:b`")
		errorOf("function a:b:c") shouldBe listOf("column 10: expected an id, found `a:b:c`")
		errorOf("execute if score @s o matches 5..1") shouldBe
			listOf("column 31: expected an integer range with its minimum first, found `5..1`")
		errorOf("execute if score @s o matches 1.5") shouldBe listOf("column 31: expected an integer range, found `1.5`")
		errorOf("execute if score @s o matches ..") shouldBe listOf("column 31: expected an integer range, found `..`")
		errorOf("weather clear 1x") shouldBe listOf("column 15: expected a time in `d`, `s` or `t`, found `1x`")
		errorOf("weather clear 0.4t") shouldBe listOf("column 15: expected a time of 1 or more ticks, found `0.4t`")
		errorOf("execute align xx run say a") shouldBe listOf("column 15: expected axes among `x`, `y` and `z`, found `xx`")
		errorOf("execute anchored head run say a") shouldBe listOf("column 18: expected `eyes` or `feet`, found `head`")
		errorOf("scoreboard players operation @s a == @s b") shouldBe listOf("column 35: expected an operation, found `==`")
		errorOf("data merge entity @s []") shouldBe listOf("column 22: expected a compound tag, found `[]`")
		errorOf("data merge entity @s {a:1") shouldBe
			listOf("column 26: expected balanced brackets and quotes, found the end of the line")
	}

	test("a lone parenthesis in an NBT path doesn't take the rest of the line, those of SNBT keep their spaces") {
		diagnosticsOfFile(
			listOf(
				"data modify storage a:b x) set value 1",
				"data modify storage a:b x(.y set value bool( 1 )",
				"data modify storage a:b \"[\" set value \"{\"",
			).joinToString("\n")
		).shouldBeEmpty()
	}

	test("a bracket or a quote left open in a block, an item, a text component or NBT is reported") {
		fun unbalanced(column: Int) = listOf("column $column: expected balanced brackets and quotes, found the end of the line")
		errorOf("tellraw @a {text:\"a\"") shouldBe unbalanced(21)
		errorOf("setblock ~ ~ ~ stone[facing=") shouldBe unbalanced(29)
		errorOf("give @s stick[custom_data={a:1}") shouldBe unbalanced(32)
		errorOf("data modify storage a:b x set value 'a") shouldBe unbalanced(39)
		errorOf("data get storage a:b x[0") shouldBe unbalanced(25)
	}

	test("a mistyped word of a command is reported with the one probably meant") {
		errorOf("scoreboard player add @s o 1") shouldBe
			listOf("column 12: expected `objectives` or `players`, found `player`, did you mean `players`?")
	}

	test("a command the game doesn't have is left to unknown-command, the rest of a line is still read") {
		listOf("tellrw @a \"x\"", "execute run tellrw", "tpa Steve", "mymod_cmd foo", "execute run mymod:reload all", "execute as @a run mymod:x y")
			.forEach { errorOf(it).shouldBeEmpty() }
		errorOf("execute foo @s run mymod:x") shouldBe listOf("column 9: expected `align`, `anchored`, `as` or `at`, found `foo`")
		errorOf("execute run kill @s extra") shouldBe listOf("column 21: expected the end of the line, found `extra`")
	}

	test("a leading slash, a missing command and a space where a command goes are reported") {
		errorOf("/say hi") shouldBe listOf("column 1: expected a command, found `/say`, a command in a function doesn't start with `/`")
		errorOf("// note") shouldBe listOf("column 1: expected a command, found `//`, a comment starts with `#`")
		errorOf("execute run  say hi") shouldBe listOf("column 13: expected a command, found a space")
		errorOf("execute run") shouldBe listOf("column 12: expected a command, found the end of the line")
	}

	test("a pack only declaring formats of other versions gets a single remark instead") {
		fun diagnosticsWith(packMcMeta: String) = Validation.validatePack(
			mapOf("data/v/function/main.mcfunction" to "kill @s extra\nsay a \\", "pack.mcmeta" to packMcMeta)
		).filter { it.check == CommandSyntaxCheck }

		diagnosticsWith("""{"pack":{"description":"x","pack_format":48,"supported_formats":[41,48]}}""").map(Diagnostic::toString) shouldBe
			listOf("[command-syntax] file pack.mcmeta: declares data formats 41-48, which don't include $current (Minecraft $MINECRAFT_VERSION), so the command syntax isn't checked")
		diagnosticsWith("""{"pack":{"description":"x","pack_format":48}}""").map { it.severity } shouldBe listOf(Severity.INFO)
		diagnosticsWith("""{"pack":{"description":"x","min_format":48,"max_format":$current}}""").size shouldBe 2
		diagnosticsWith("""{"pack":{"description":"x"}}""").size shouldBe 2
		diagnosticsWith("not json").size shouldBe 2
	}

	test("a Kore pack is checked when its pack.mcmeta is for the targeted version") {
		fun diagnosticsOfPack(block: DataPack.() -> Unit) = dataPack("v") {
			block()
			function("main") {
				effect(self()) { give(Effects.SPEED, 10, 1) }
				execute {
					asTarget(allPlayers())
					at(self())
					run { say("hi") }
				}
				kill(self())
				playSound(SoundEvents.Block.NoteBlock.PLING, PlaySoundMixer.MASTER, allPlayers(), vec3(), 1.0, 2.0)
				setBlock(vec3(), Blocks.STONE)
				summon(EntityTypes.PIG)
				tellraw(allPlayers(), textComponent("a b"))
				teleport(self(), vec3())
			}
		}.validate().filter { it.check == CommandSyntaxCheck }

		diagnosticsOfPack {}.shouldBeEmpty()
		diagnosticsOfPack {
			pack {
				minFormat(48)
				maxFormat(48)
			}
		}.map { it.severity } shouldBe listOf(Severity.INFO)
	}

	test("an incomplete command, a missing separator and extra words are reported") {
		errorOf("execute as @a") shouldBe listOf("column 14: expected `align`, `anchored`, `as` or `at`, found the end of the line")
		errorOf("execute run") shouldBe listOf("column 12: expected a command, found the end of the line")
		errorOf("tp  @s") shouldBe listOf("column 5: expected a number, found `@s`")
		errorOf("kill @s extra") shouldBe listOf("column 9: expected the end of the line, found `extra`")
		errorOf("kill @x") shouldBe listOf("column 7: expected a selector type, found `x`")
		errorOf("kill @e[type=pig") shouldBe listOf("column 17: expected `]`, found the end of the line")
	}

	test("a continued command is reported on its first line, and an ignore comment silences it") {
		diagnosticsOfFile("say hi\nkill @s \\\n  extra\n# kore:ignore command-syntax\nkill @s extra") shouldBe
			listOf("[command-syntax] function v:main, line 2: column 9: expected the end of the line, found `extra`")
	}

	test("a last line continued with `\\` is reported, whatever it holds and with or without a final line break") {
		val reported = listOf("[command-syntax] function v:main, line 2: $CONTINUED_AT_END")
		diagnosticsOfFile("say hi\nsay a \\") shouldBe reported
		diagnosticsOfFile("say hi\nsay a \\\n") shouldBe reported
		diagnosticsOfFile("say hi\r\n# a comment \\\r\n") shouldBe reported
		diagnosticsOfFile("say hi\nsay a \\\n\n").shouldBeEmpty()
	}
})
