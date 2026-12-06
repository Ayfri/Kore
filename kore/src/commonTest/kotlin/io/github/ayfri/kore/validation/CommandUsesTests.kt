package io.github.ayfri.kore.validation

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe

private fun diagnostics(vararg lines: String) = Validation.validatePack(
	mapOf(
		"data/v/function/main.mcfunction" to lines.joinToString("\n"),
		"data/v/function/setup.mcfunction" to "scoreboard objectives add kills dummy",
	)
).map { "${it.check.id} ${it.location.line}: ${it.message}" }

private fun never(check: String, line: Int, what: String) = "$check $line: $what, which the pack never defines"

class CommandUsesTests : FunSpec({
	test("advancements, recipes and the predicate and advancements options of selectors are uses of the pack") {
		diagnostics(
			"execute as @e[predicate=!v:p,advancements={v:a=true}] run advancement grant @s only v:b",
			"recipe give @s v:r",
			"advancement grant @s only minecraft:story/root",
		) shouldBe listOf(
			never("undefined-reference", 1, "uses the predicate `v:p`"),
			never("undefined-reference", 1, "uses the advancement `v:a`"),
			never("undefined-reference", 1, "uses the advancement `v:b`"),
			never("undefined-reference", 2, "uses the recipe `v:r`"),
		)
	}

	test("the ids of context providers in compute and of dialogs are uses of the pack, inline values aren't") {
		diagnostics(
			"execute store result score #x kills run compute default integer v:nope",
			"execute store result score #x kills run compute entity @s float v:scale 2",
			"execute store result score #x kills run compute default integer 5",
			"execute store result score #x kills run compute default integer {type:\"minecraft:constant\",value:1}",
			"dialog show @a v:menu",
			"dialog show @a {type:\"minecraft:notice\",title:\"Hi\"}",
		) shouldBe listOf(
			never("undefined-reference", 1, "uses the context int provider `v:nope`"),
			never("undefined-reference", 2, "uses the context float provider `v:scale`"),
			never("undefined-reference", 5, "uses the dialog `v:menu`"),
		)
	}

	test("a line the tree can't read gives no reference, and its declaration words silence that kind of symbol") {
		diagnostics(
			"function v:gone extra",
			"scoreboard objectives add typo dummy \"a\" extra",
			"scoreboard players add @s other 1",
		).map { it.substringBefore(':') } shouldBe listOf("command-syntax 1", "command-syntax 2")
	}

	test("a macro line is walked with its variables standing for any argument, and never reported by command-syntax") {
		diagnostics(
			"\$tp @s ~\$(x) ~ ~",
			"\$function v:gone {a:\$(b)}",
			"\$scoreboard players add @s \$(name) 1",
			"\$scoreboard players add @s typo \$(n)",
			"\$execute \$(sub) run function v:unread",
			"\$function v:\$(id)",
			"\$say too many words in a macro line extra \$(x)",
		) shouldBe listOf(
			"undeclared-symbol 4: uses the objective `typo`, which the pack never creates",
			never("undefined-reference", 2, "calls `v:gone`"),
		)
	}

	test("a line that only mentions a symbol or a resource in a message reads nothing") {
		diagnostics("say function v:gone", "say scoreboard players add @s typo 1").shouldBeEmpty()
	}
})
