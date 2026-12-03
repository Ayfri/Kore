package io.github.ayfri.kore.validation

import io.github.ayfri.kore.validation.checks.UndeclaredSymbolCheck
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe

private const val DECLARATIONS = "scoreboard objectives add kills dummy\nteam add red\nbossbar add v:timer \"Timer\""

/** The `undeclared-symbol` messages of a pack whose `v:main` holds [main], `v:setup` creating one symbol of each kind. */
private fun undeclared(main: String, setup: String = DECLARATIONS, files: Map<String, String> = emptyMap()) =
	Validation.validateExternalPack(
		files + mapOf("data/v/function/main.mcfunction" to main, "data/v/function/setup.mcfunction" to setup)
	) {
		checks = mutableListOf(UndeclaredSymbolCheck)
		externalNamespaces += "bs"
	}.map { "${it.location.line} ${it.message}" }

private fun never(line: Int, kind: String, name: String) = "$line uses the $kind `$name`, which the pack never creates"

class SymbolChecksTests : FunSpec({
	test("every command position using an objective is read, each objective reported once") {
		val commands = listOf(
			"scoreboard players add @s a 1",
			"scoreboard players set @s b 1",
			"scoreboard players remove @s c 1",
			"scoreboard players get @s d",
			"scoreboard players reset @s e",
			"scoreboard players enable @s f",
			"scoreboard players operation @s g += #x h",
			"scoreboard players display name @s i \"x\"",
			"scoreboard objectives remove j",
			"scoreboard objectives modify k displayname \"x\"",
			"scoreboard objectives setdisplay sidebar l",
			"execute if score @s m matches 1 run say hi",
			"execute unless score @s n >= #x o run say hi",
			"execute store result score @s p run seed",
			"execute store success score @s q run seed",
			"trigger r set 1",
			"say @a[scores={s=1..,t=2},limit=1]",
			"execute as @a run return run scoreboard players add @s u 1",
			"tellraw @a {text:\"x\",click_event:{action:run_command,command:\"/trigger w\"}}",
			"execute if score run x matches 1 run scoreboard players add @s y 1",
			"scoreboard players add @s a 1",
		)
		val expected = listOf(
			1 to "a", 2 to "b", 3 to "c", 4 to "d", 6 to "f", 7 to "g", 7 to "h", 8 to "i", 10 to "k", 11 to "l", 12 to "m", 13 to "n",
			13 to "o", 14 to "p", 15 to "q", 16 to "r", 17 to "s", 17 to "t", 18 to "u", 19 to "w", 20 to "x", 20 to "y",
		).map { (line, name) -> never(line, "objective", name) }

		undeclared(commands.joinToString("\n")) shouldBe expected
	}

	test("teams and bossbars are read from their commands, selectors and execute store") {
		val commands = listOf(
			"team join a @s",
			"team modify b color red",
			"team empty c",
			"team remove d",
			"execute as @e[team=!e] run say hi",
			"bossbar set v:f visible true",
			"bossbar get v:g value",
			"bossbar remove v:h",
			"execute store result bossbar v:i value run seed",
		)
		val teams = listOf(1 to "a", 2 to "b", 3 to "c", 5 to "e").map { (line, name) -> never(line, "team", name) }
		val bossbars = listOf(6 to "v:f", 7 to "v:g", 9 to "v:i").map { (line, name) -> never(line, "bossbar", name) }

		undeclared(commands.joinToString("\n")) shouldBe teams + bossbars
	}

	test("removing the symbols of an older version isn't a use") {
		undeclared(
			listOf(
				"scoreboard objectives remove old",
				"scoreboard players reset @s old",
				"scoreboard players reset @a[scores={old=1},team=old]",
				"team remove old",
				"bossbar remove v:old",
				"execute as @a run scoreboard players reset @s old",
				"execute as @a run return run team remove old",
			).joinToString("\n")
		).shouldBeEmpty()
	}

	test("an objective or a team prefixed with a referenced namespace the pack doesn't own belongs to a sibling pack") {
		undeclared(
			listOf(
				"function core:load",
				"scoreboard players add @s core.id 1",
				"team join core.red @s",
				"scoreboard players add @s tagged.id 1",
				"scoreboard players add @s core_id 1",
				"scoreboard players add @s other.id 1",
				"function v:setup",
				"scoreboard players add @s v.id 1",
			).joinToString("\n"),
			files = mapOf("data/v/tags/function/hooks.json" to """{"values":[{"id":"#tagged:hooks","required":false}]}"""),
		) shouldBe listOf(never(5, "objective", "core_id"), never(6, "objective", "other.id"), never(8, "objective", "v.id"))
	}

	test("a symbol created anywhere in the pack is fine, and a close name is suggested") {
		undeclared("scoreboard players add @s kills 1\nteam join red @s\nbossbar set v:timer value 1").shouldBeEmpty()
		undeclared("scoreboard players add @s kils 1\nbossbar set v:timr value 1") shouldBe listOf(
			"${never(1, "objective", "kils")}, did you mean `kills`?",
			"${never(2, "bossbar", "v:timr")}, did you mean `v:timer`?",
		)
		undeclared(
			"scoreboard players add @s late 1\nscoreboard players add @s clicked 1\nteam join overlaid @s",
			files = mapOf(
				"data/v/dialog/d.json" to """{"action":{"type":"run_command","command":"scoreboard objectives add clicked dummy"}}""",
				"data/v/function/other.mcfunction" to "execute as @a run scoreboard objectives add late dummy",
				"new/data/v/function/o.mcfunction" to "team add overlaid",
				"pack.mcmeta" to """{"overlays":{"entries":[{"directory":"new"}]}}""",
			),
		).shouldBeEmpty()
	}

	test("names that can't be read, external ones and positions that aren't names are left alone") {
		undeclared(
			listOf(
				"\$scoreboard players add @s \$(name) 1",
				"scoreboard players reset *",
				"scoreboard players list @s",
				"scoreboard objectives setdisplay sidebar",
				"team leave @s",
				"team list",
				"execute as @a[team=,scores={}] run say hi",
				"execute as @a[team=!] run say hi",
				"execute as @a[team=\"quoted\"] run say hi",
				"scoreboard players add @s bs.id 1",
				"team join bs_team @s",
				"bossbar set other:bar value 1",
				"bossbar set bare value 1",
				"execute as @a run say run scoreboard players add @s typo 1",
				"say scoreboard players add @s typo 1",
				"data get storage v:undeclared value",
				"# scoreboard players add @s typo 1",
			).joinToString("\n")
		).shouldBeEmpty()
	}

	test("a kind the pack never creates, or creates from a macro variable, isn't reported") {
		val uses = "scoreboard players add @s typo 1\nteam join typo @s"

		undeclared(uses, setup = "say hi").shouldBeEmpty()
		undeclared(uses, setup = "$DECLARATIONS\n\$scoreboard objectives add $(name) dummy") shouldBe listOf(never(2, "team", "typo"))
	}
})
