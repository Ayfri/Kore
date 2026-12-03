package io.github.ayfri.kore.validation

import io.github.ayfri.kore.arguments.types.resources.FunctionArgument
import io.github.ayfri.kore.commands.function
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.exportAsStrings
import io.github.ayfri.kore.features.advancements.AdvancementReward
import io.github.ayfri.kore.features.advancements.advancement
import io.github.ayfri.kore.features.tags.functionTag
import io.github.ayfri.kore.functions.function
import io.github.ayfri.kore.generated.arguments.tagged.LootTableTagArgument
import io.github.ayfri.kore.generated.arguments.types.AdvancementArgument
import io.github.ayfri.kore.generated.arguments.types.LootTableArgument
import io.github.ayfri.kore.generated.arguments.types.RecipeArgument
import io.github.ayfri.kore.validation.checks.PackMcMetaCheck
import io.github.ayfri.kore.validation.checks.UndefinedReferenceCheck
import io.github.ayfri.kore.validation.utils.packIndexOfFiles
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith

private fun diagnostics(files: Map<String, String>, block: Validation.() -> Unit = {}) =
	Validation.validatePack(files, block).map(Diagnostic::toString)

private const val MAIN = "data/v/function/main.mcfunction"

class ExternalPackTests : FunSpec({
	test("a function file is checked line by line, with the line above or the first line able to ignore a check") {
		diagnostics(
			mapOf(
				MAIN to "function v:missing\n\$say hi\n# kore:ignore undefined-reference\nfunction v:also_missing\nsay ok",
				"data/v/function/legacy.mcfunction" to "# kore:ignore-file undefined-reference, macro\nfunction v:nope\n\$say hi",
			)
		) shouldBe listOf(
			"[macro] function v:main, line 2: starts with `\$` but uses no `\$(variable)`, the game drops the whole function",
			"[undefined-reference] function v:main, line 1: calls `v:missing`, which the pack never defines",
		)
	}

	test("a macro function called without one of its variables is reported") {
		diagnostics(
			mapOf(
				MAIN to "function v:greet {name:\"Steve\"}",
				"data/v/function/greet.mcfunction" to "\$say \$(name) \$(title)",
			)
		) shouldBe listOf("[macro] function v:main, line 1: calls `v:greet` without `title`, the call does nothing")
	}

	test("a function tag with a missing required entry is reported, a missing optional one is not") {
		diagnostics(
			mapOf(
				MAIN to "say hi",
				"data/v/tags/function/hooks.json" to """{"values":["v:nope",{"id":"v:main"},{"id":"v:gone","required":false}]}""",
				"data/v/tags/function/outer.json" to """{"values":["#v:hooks","#v:ghost"]}""",
				"data/v/tags/function/fine.json" to """{"values":[{"id":"v:gone","required":false},"v:main"]}""",
			)
		) shouldBe listOf(
			"[undefined-reference] tags/function v:hooks: calls `v:nope`, which the pack never defines",
			"[undefined-reference] tags/function v:outer: uses the function tag `#v:ghost`, which the pack never defines",
		)
	}

	test("an advancement pointing to a parent, function, loot table or recipe the pack never defines is reported") {
		diagnostics(
			mapOf(
				MAIN to "say hi",
				"data/v/advancement/a.json" to """{"parent":"v:typo","rewards":{"function":"v:nofn","loot":"v:l","recipes":["v:r","minecraft:stick"]}}""",
				"data/v/advancement/b.json" to """{"rewards":{"loot":["v:l1","minecraft:chests/igloo_chest"]}}""",
				"data/v/advancement/c.json" to """{"rewards":{"loot":["#v:lt",{"pools":[]}]}}""",
				"data/v/advancement/d.json" to """{"rewards":{"loot":{"pools":[]}}}""",
			)
		) shouldBe listOf(
			"[undefined-reference] advancement v:a: uses the advancement `v:typo`, which the pack never defines",
			"[undefined-reference] advancement v:a: calls `v:nofn`, which the pack never defines",
			"[undefined-reference] advancement v:a: uses the loot table `v:l`, which the pack never defines",
			"[undefined-reference] advancement v:a: uses the recipe `v:r`, which the pack never defines",
			"[undefined-reference] advancement v:b: uses the loot table `v:l1`, which the pack never defines",
			"[undefined-reference] advancement v:c: uses the loot table tag `#v:lt`, which the pack never defines",
		)
	}

	test("a namespace or a path with a character the game rejects is reported") {
		diagnostics(
			mapOf(
				"data/v/function/Bad Name.mcfunction" to "say hi",
				"data/Other NS/function/f.mcfunction" to "say hi",
			)
		) shouldBe listOf(
			"[invalid-path] function v:Bad Name: path `Bad Name` has characters outside `a-z 0-9 _ . - /`, the game skips the file",
			"[invalid-path] function Other NS:f: namespace `Other NS` has characters outside `a-z 0-9 _ . -`, the game skips the file",
		)
	}

	test("a command split with a backslash is checked as one line and reported on its first one") {
		diagnostics(
			mapOf(MAIN to "say hi\r\nexecute as @a run \\\r\n    function v:missing\r\n\$execute as @a \\\r\n    run tp @s \$(x) ~ ~")
		) shouldBe listOf("[undefined-reference] function v:main, line 2: calls `v:missing`, which the pack never defines")
	}

	test("a malformed file is a diagnostic and the rest of the pack is still checked, a wrongly shaped one is skipped") {
		val result = diagnostics(
			mapOf(
				MAIN to "function v:missing",
				"data/v/advancement/broken.json" to "{",
				"data/v/tags/function/bad.json" to """{"values":{}}""",
				"data/v/tags/function/no_id.json" to """{"values":[{"required":false}]}""",
			)
		)

		result.size shouldBe 2
		result[0] shouldStartWith "[invalid-json] advancement v:broken: can't be read as JSON: "
		result[1] shouldBe "[undefined-reference] function v:main, line 1: calls `v:missing`, which the pack never defines"
	}

	test("what the overlays listed in pack.mcmeta define counts as defined, without being checked or owning a namespace") {
		val files = mapOf(
			"repo/pack.mcmeta" to """{"pack":{"description":"v","min_format":121,"max_format":121},"overlays":{"entries":[{"directory":"new","min_format":100,"max_format":101}]}}""",
			"repo/data/v/function/main.mcfunction" to
				"function v:only_new\nfunction #v:new_tag\nexecute if predicate v:new_predicate run say hi\nfunction lib:other\nfunction v:unlisted",
			"repo/data/v/tags/function/hooks.json" to """{"values":["v:only_new","#v:new_tag"]}""",
			"repo/new/data/lib/function/api.mcfunction" to "say hi",
			"repo/new/data/v/function/Bad Name.mcfunction" to "say hi",
			"repo/new/data/v/function/only_new.mcfunction" to "\$say broken\nfunction v:nope",
			"repo/new/data/v/predicate/new_predicate.json" to "{}",
			"repo/new/data/v/tags/function/new_tag.json" to """{"values":["v:nope"]}""",
			"repo/unlisted/data/v/function/unlisted.mcfunction" to "say hi",
		)

		diagnostics(files) shouldBe listOf("[undefined-reference] function v:main, line 5: calls `v:unlisted`, which the pack never defines")

		val withoutOverlays = listOf(
			"[undefined-reference] function v:main, line 1: calls `v:only_new`, which the pack never defines",
			"[undefined-reference] function v:main, line 2: uses the function tag `#v:new_tag`, which the pack never defines",
			"[undefined-reference] function v:main, line 3: uses the predicate `v:new_predicate`, which the pack never defines",
			"[undefined-reference] function v:main, line 5: calls `v:unlisted`, which the pack never defines",
			"[undefined-reference] tags/function v:hooks: calls `v:only_new`, which the pack never defines",
			"[undefined-reference] tags/function v:hooks: uses the function tag `#v:new_tag`, which the pack never defines",
		)
		diagnostics(files - "repo/pack.mcmeta") shouldBe withoutOverlays
		diagnostics(files + ("repo/pack.mcmeta" to "{")) { this -= PackMcMetaCheck } shouldBe withoutOverlays

		diagnostics(
			mapOf(
				"pack.mcmeta" to files.getValue("repo/pack.mcmeta"),
				"new/data/v/function/a.mcfunction" to "\$say broken",
			)
		).shouldBeEmpty()
	}

	test("an overlay loaded by the targeted version is checked instead of the files it replaces, a later one winning") {
		val files = mapOf(
			MAIN to "function v:old_only",
			"data/v/tags/function/hooks.json" to """{"values":["v:old_tag_entry"]}""",
			"first/data/v/function/main.mcfunction" to "function v:first",
			"first/data/v/function/added.mcfunction" to "function v:from_added",
			"first/data/v/tags/function/hooks.json" to """{"values":["v:main"]}""",
			"second/data/v/function/main.mcfunction" to "function v:second",
		)
		fun missing(function: String, id: String) = "[undefined-reference] function v:$function, line 1: calls `v:$id`, which the pack never defines"
		val oldTagEntry = "[undefined-reference] tags/function v:hooks: calls `v:old_tag_entry`, which the pack never defines"
		fun check(first: String, second: String) = diagnostics(
			files + ("pack.mcmeta" to """{"overlays":{"entries":[{"directory":"first",$first},{"directory":"second",$second}]}}""")
		) { this -= PackMcMetaCheck }

		val active = """"min_format":82,"max_format":121"""
		val inactive = """"min_format":82,"max_format":120"""
		check(active, active) shouldBe listOf(missing("added", "from_added"), missing("main", "second"))
		check(active, inactive) shouldBe listOf(missing("main", "first"), missing("added", "from_added"))
		check(inactive, inactive) shouldBe listOf(missing("main", "old_only"), oldTagEntry)
		/* An entry that can't be read may or may not replace the files, unless a later one certainly does. */
		check(inactive, """"min_format":82""") shouldBe listOf(oldTagEntry)
		check(""""min_format":82""", active) shouldBe listOf(missing("main", "second"))
	}

	test("files outside the data folder, unlisted overlays and other file types are ignored") {
		diagnostics(
			mapOf(
				MAIN to "say hi",
				"pack.mcmeta" to "{",
				"assets/v/lang/en_us.json" to "{",
				"overlay_1/data/v/function/x.mcfunction" to "function v:missing",
				"data/v/structure/house.nbt" to "function v:missing",
				"data/v/function/readme.txt" to "function v:missing",
			)
		) { this -= PackMcMetaCheck }.shouldBeEmpty()
	}

	test("a pack nested in a folder is found, and an overlay listed first is not taken for it") {
		diagnostics(
			mapOf(
				"repo-main/overlay_1/data/v/function/o.mcfunction" to "function v:overlay_missing",
				"repo-main/pack.mcmeta" to "{",
				"repo-main/data/v/function/main.mcfunction" to "function v:missing",
			)
		) { this -= PackMcMetaCheck } shouldBe listOf("[undefined-reference] function v:main, line 1: calls `v:missing`, which the pack never defines")

		diagnostics(
			mapOf(
				"overlay_1/data/v/function/o.mcfunction" to "function v:overlay_missing",
				MAIN to "function v:missing",
			)
		).size shouldBe 1
	}

	test("the data folder of a resource is everything between its namespace and its path") {
		val index = packIndexOfFiles(
			mapOf(
				MAIN to "say hi",
				"data/v/loot_table/chests/a.json" to "{}",
				"data/v/worldgen/biome/b.json" to "{}",
				"data/v/tags/block/c.json" to "{}",
				"data/v/tags/worldgen/biome/d.json" to "{}",
				"data\\v\\predicate\\e.json" to "{}",
			),
		)

		index.definedIds shouldBe mapOf(
			"function" to setOf("v:main"),
			"loot_table" to setOf("v:chests/a"),
			"worldgen/biome" to setOf("v:b"),
			"tags/block" to setOf("v:c"),
			"tags/worldgen/biome" to setOf("v:d"),
			"predicate" to setOf("v:e"),
		)
	}

	test("the configuration block removes a check and declares the namespaces of other packs") {
		val files = mapOf(MAIN to "function v:missing")

		diagnostics(files) { externalNamespaces += "v" }.shouldBeEmpty()
		diagnostics(files) { this -= UndefinedReferenceCheck }.shouldBeEmpty()
		diagnostics(files) { this[UndefinedReferenceCheck] = Severity.WARNING }.size shouldBe 1
		Validation.validatePack(files) { this[UndefinedReferenceCheck] = Severity.WARNING }.single().severity shouldBe Severity.WARNING
	}

	test("a pack built with Kore gives the diagnostics of its exported files") {
		val pack = dataPack("v") {
			function("main") {
				function("missing")
				addLine("\$say hi")
				addLine("say \$(x)")
				addLine("function v:greet {name:\"Steve\"}")
			}
			function("greet") { addLine("\$say \$(name) \$(title)") }
			function("Bad Name") {}
			function("x", namespace = "minecraft") {}
			functionTag("hooks") {
				add("nope", "v")
				add("main", "v")
				add("gone", "v", required = false)
			}
			functionTag("outer") { add("hooks", "v", tag = true) }
			advancement("orphan") {
				parent = AdvancementArgument("typo", "v")
				rewards = AdvancementReward(function = FunctionArgument("nofn", "v"), recipes = listOf(RecipeArgument("r", "v")))
			}
			advancement("tagged") { rewards = AdvancementReward(loot = listOf(LootTableTagArgument("lt", "v"), LootTableArgument("l", "v"))) }
			configuration.validation.enabled = false
		}

		val fromPack = pack.validate().map(Diagnostic::toString)
		fromPack.size shouldBe 11
		diagnostics(pack.exportAsStrings()) shouldBe fromPack
	}
})
