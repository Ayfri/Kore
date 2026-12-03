package io.github.ayfri.kore.validation

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private fun messages(files: Map<String, String>) = Validation.validateExternalPack(files).map { it.message }

private const val MAIN = "data/v/function/main.mcfunction"
private const val NEVER = "which the pack never defines"

private fun legacy(folder: String, current: String) =
	", the file is in `data/v/$folder/`, a folder the game no longer reads, move it to `data/v/$current/`"

class SuggestionTests : FunSpec({
	test("the closest defined id of the same kind is suggested, ties going to the first one") {
		messages(
			mapOf(
				MAIN to "function v:tick\nfunction v:setup\nfunction v:nothing_alike\nexecute if predicate v:mian run say hi",
				"data/v/function/tack.mcfunction" to "say hi",
				"data/v/function/tic.mcfunction" to "say hi",
				"data/v/function/game/state/setup.mcfunction" to "say hi",
				"data/v/function/set_up.mcfunction" to "say hi",
			)
		) shouldBe listOf(
			"calls `v:tick`, $NEVER, did you mean `v:tack`?",
			"calls `v:setup`, $NEVER, did you mean `v:set_up`?",
			"calls `v:nothing_alike`, $NEVER",
			"uses the predicate `v:mian`, $NEVER",
		)
	}

	test("the same path in another own namespace and the same file name in another folder are suggested") {
		messages(
			mapOf(
				MAIN to "function v:combat/attack\nfunction v:old/deeply/nested\nfunction v:shared/long/path",
				"data/v/function/combat/other.mcfunction" to "say hi",
				"data/v/function/nested.mcfunction" to "say hi",
				"data/other_namespace/function/shared/long/path.mcfunction" to "say hi",
				"data/v/function/weapons/attack.mcfunction" to "say hi",
			)
		) shouldBe listOf(
			"calls `v:combat/attack`, $NEVER, did you mean `v:weapons/attack`?",
			"calls `v:old/deeply/nested`, $NEVER, did you mean `v:nested`?",
			"calls `v:shared/long/path`, $NEVER, did you mean `other_namespace:shared/long/path`?",
		)
	}

	test("function tags, tag entries and advancement references are suggested too") {
		messages(
			mapOf(
				MAIN to "function #v:hook",
				"data/v/tags/function/hooks.json" to """{"values":["v:mian"]}""",
				"data/v/tags/function/outer.json" to """{"values":["#v:hookz"]}""",
				"data/v/advancement/root.json" to "{}",
				"data/v/advancement/child.json" to """{"parent":"v:rot"}""",
			)
		) shouldBe listOf(
			"has the parent `v:rot`, $NEVER, did you mean `v:root`?",
			"entry `v:mian` is not defined, did you mean `v:main`?",
			"entry `#v:hookz` is not defined, did you mean `#v:hooks`?",
			"calls the function tag `#v:hook`, $NEVER, did you mean `#v:hooks`?",
		)
	}

	test("a missing id whose file is in a folder renamed in 1.21 says so, and only a missing one") {
		messages(
			mapOf(
				MAIN to "function v:old\nexecute if predicate v:night run say hi\nfunction #v:hooks",
				"data/v/functions/old.mcfunction" to "function v:ignored",
				"data/v/functions/unused.mcfunction" to "say hi",
				"data/v/predicates/night.json" to "{",
				"data/v/tags/functions/hooks.json" to """{"values":[]}""",
				"data/v/advancement/a.json" to """{"rewards":{"loot":"v:chest","recipes":["v:cake"]}}""",
				"data/v/loot_tables/chest.json" to "{}",
				"data/v/recipes/cake.json" to "{}",
			)
		) shouldBe listOf(
			"rewards the loot table `v:chest`, $NEVER${legacy("loot_tables", "loot_table")}",
			"rewards the recipe `v:cake`, $NEVER${legacy("recipes", "recipe")}",
			"calls `v:old`, $NEVER${legacy("functions", "function")}",
			"calls the function tag `#v:hooks`, $NEVER${legacy("tags/functions", "tags/function")}",
			"uses the predicate `v:night`, $NEVER${legacy("predicates", "predicate")}",
		)
	}
})
