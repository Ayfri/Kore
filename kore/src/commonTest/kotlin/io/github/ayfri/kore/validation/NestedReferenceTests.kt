package io.github.ayfri.kore.validation

import io.github.ayfri.kore.arguments.actions.dynamicRunCommand
import io.github.ayfri.kore.arguments.actions.runCommand
import io.github.ayfri.kore.arguments.chatcomponents.clickEvent
import io.github.ayfri.kore.arguments.chatcomponents.textComponent
import io.github.ayfri.kore.arguments.types.literals.allPlayers
import io.github.ayfri.kore.arguments.types.resources.FunctionArgument
import io.github.ayfri.kore.commands.tellraw
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.exportAsStrings
import io.github.ayfri.kore.features.dialogs.action.action
import io.github.ayfri.kore.features.dialogs.dialogBuilder
import io.github.ayfri.kore.features.dialogs.types.action
import io.github.ayfri.kore.features.dialogs.types.notice
import io.github.ayfri.kore.features.enchantments.effects
import io.github.ayfri.kore.features.enchantments.effects.builders.runFunction
import io.github.ayfri.kore.features.enchantments.enchantment
import io.github.ayfri.kore.features.enchantments.hitBlock
import io.github.ayfri.kore.features.itemmodifiers.functions.ContentComponentTypes
import io.github.ayfri.kore.features.itemmodifiers.functions.filtered
import io.github.ayfri.kore.features.itemmodifiers.functions.modifier
import io.github.ayfri.kore.features.itemmodifiers.functions.modifyContents
import io.github.ayfri.kore.features.itemmodifiers.functions.onFail
import io.github.ayfri.kore.features.itemmodifiers.functions.onPass
import io.github.ayfri.kore.features.itemmodifiers.functions.reference
import io.github.ayfri.kore.features.itemmodifiers.functions.sequence
import io.github.ayfri.kore.features.itemmodifiers.itemModifier
import io.github.ayfri.kore.features.loottables.condition
import io.github.ayfri.kore.features.loottables.entries
import io.github.ayfri.kore.features.loottables.entries.alternatives
import io.github.ayfri.kore.features.loottables.entries.children
import io.github.ayfri.kore.features.loottables.entries.condition
import io.github.ayfri.kore.features.loottables.entries.item
import io.github.ayfri.kore.features.loottables.entries.lootTable
import io.github.ayfri.kore.features.loottables.lootTable
import io.github.ayfri.kore.features.loottables.modifier
import io.github.ayfri.kore.features.loottables.pool
import io.github.ayfri.kore.features.predicates.conditions.anyOf
import io.github.ayfri.kore.features.predicates.conditions.inverted
import io.github.ayfri.kore.features.predicates.conditions.randomChance
import io.github.ayfri.kore.features.predicates.conditions.reference
import io.github.ayfri.kore.features.predicates.predicate
import io.github.ayfri.kore.functions.function
import io.github.ayfri.kore.generated.Items
import io.github.ayfri.kore.generated.arguments.tagged.LootTableTagArgument
import io.github.ayfri.kore.generated.arguments.types.ItemModifierArgument
import io.github.ayfri.kore.generated.arguments.types.LootTableArgument
import io.github.ayfri.kore.generated.arguments.types.PredicateArgument
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

private fun diagnostics(files: Map<String, String>) = Validation.validatePack(files).map(Diagnostic::toString)

private const val MAIN = "data/v/function/main.mcfunction"
private const val NEVER = "which the pack never defines"

private fun call(location: String, id: String) = "[undefined-reference] $location: calls `$id`, $NEVER"
private fun use(location: String, what: String, id: String) = "[undefined-reference] $location: uses the $what `$id`, $NEVER"

class NestedReferenceTests : FunSpec({
	test("the commands of run_command click events and dialog actions are read from JSON and SNBT command lines") {
		diagnostics(
			mapOf(
				MAIN to listOf(
					"""tellraw @a {"text":"x","click_event":{"action":"run_command","command":"/function v:json"}}""",
					"""tellraw @a ["",{text:"it's",click_event:{action:run_command,command:'execute if predicate v:snbt run say hi'}}]""",
					"""dialog show @s {type:"minecraft:notice",title:"t",action:{label:"l",action:{type:"minecraft:run_command",command:"function #v:dialog"}}}""",
					"""tellraw @a {click_event:{action:"run_command",command:"tellraw @s {\"click_event\":{\"action\":\"run_command\",\"command\":\"loot give @s loot v:nested\"}}"}}""",
					"""give @s written_book[written_book_content={title:"t",author:"a",pages:[{text:"p",click_event:{action:"run_command",command:"function v:book"}}]}]""",
					"\$tellraw @a {text:\"\$(name)\",click_event:{action:run_command,command:\"function v:macro_line\"}}",
				).joinToString("\n")
			)
		) shouldBe listOf(
			call("function v:main, line 1", "v:json"),
			use("function v:main, line 2", "predicate", "v:snbt"),
			"[undefined-reference] function v:main, line 3: uses the function tag `#v:dialog`, $NEVER",
			use("function v:main, line 4", "loot table", "v:nested"),
			call("function v:main, line 5", "v:book"),
			call("function v:main, line 6", "v:macro_line"),
		)
	}

	test("user data, other actions, macro ids, other namespaces and unreadable strings are silent") {
		diagnostics(
			mapOf(
				MAIN to listOf(
					"""give @s stick[custom_data={action:"run_command",command:"function v:a"}]""",
					"""give @s stick[minecraft:custom_data={x:{action:"run_command",command:"function v:b"}}]""",
					"""summon pig ~ ~ ~ {data:{tag:{action:"run_command",command:"function v:c"}}}""",
					"""tellraw @a {click_event:{action:suggest_command,command:"function v:d"}}""",
					"""tellraw @a {clickEvent:{action:"run_command",value:"/function v:e"}}""",
					"""dialog show @s {type:"notice",action:{action:{type:"minecraft:dynamic/run_command",template:"function v:f"}}}""",
					"\$tellraw @a {click_event:{action:run_command,command:\"function v:\$(id)\"}}",
					"""tellraw @a {click_event:{action:run_command,command:"function minecraft:g"}}""",
					"""tellraw @a {click_event:{action:run_command,command:"function lib:h"}}""",
					"""tellraw @a {click_event:{action:run_command,command:"function v:\u0069"}}""",
					"""say run_command function v:j""",
				).joinToString("\n")
			)
		).shouldBeEmpty()
	}

	test("what only looks like a click event in a storage or in the data of an entity isn't read") {
		diagnostics(
			mapOf(
				MAIN to listOf(
					"""data merge storage v:s {event:{action:run_command,command:"function v:a"}}""",
					"""execute as @a run data modify storage v:s list append value {action:run_command,command:"function v:b"}""",
					"""summon marker ~ ~ ~ {data:{event:{action:run_command,command:"function v:c"}}}""",
					"""data modify entity @s data.event set value {action:run_command,command:"function v:d"}""",
					"""data modify entity @s text set value {text:"x",click_event:{action:run_command,command:"function v:e"}}""",
					"""summon text_display ~ ~ ~ {data:{a:1},text:{text:"x",click_event:{action:run_command,command:"function v:f"}}}""",
				).joinToString("\n")
			)
		) shouldBe listOf(call("function v:main, line 5", "v:e"), call("function v:main, line 6", "v:f"))
	}

	test("the load conditions of mod loaders aren't predicates") {
		diagnostics(
			mapOf(
				"data/v/predicate/a.json" to """{"fabric:load_conditions":[{"condition":"v:fabric"}],""" +
					""""neoforge:conditions":[{"condition":"v:neoforge"}],"type":"minecraft:inverted","term":"v:gone"}""",
			)
		) shouldBe listOf(use("predicate v:a", "predicate", "v:gone"))
	}

	test("a macro function called by a click event is not checked for its arguments") {
		diagnostics(
			mapOf(
				MAIN to """tellraw @a {click_event:{action:run_command,command:"function v:greet {a:1}"}}""",
				"data/v/function/greet.mcfunction" to "\$say \$(name)",
			)
		).shouldBeEmpty()
	}

	test("resources are read only where an ID can't be anything else") {
		diagnostics(
			mapOf(
				MAIN to "say hi",
				"data/v/loot_table/silent.json" to """
					{"pools":[{"rolls":1,"condition":"minecraft:x","modifier":["#v:modifiers","lib:m"],"entries":[
						{"type":"minecraft:loot_table","value":"#v:tables"},
						{"type":"minecraft:loot_table","value":[{"id":"v:optional","required":false}]},
						{"type":"minecraft:tag","name":"v:items"},
						{"type":"minecraft:slots","slot_source":{"type":"minecraft:group","terms":["v:slots"]}},
						{"type":"minecraft:item","name":"minecraft:stick","modifier":[
							{"type":"minecraft:set_components","components":{"minecraft:custom_data":{"condition":"v:a"}}},
							{"type":"minecraft:set_custom_data","tag":{"condition":"v:b","modifier":"v:c"}}
						]}
					]}]}
				""",
				"data/v/worldgen/noise_settings/n.json" to """{"condition":"v:material","modifier":"v:d","type":"all_of","terms":"v:e"}""",
				"data/v/recipe/r.json" to """{"type":"minecraft:run_function","function":"v:f"}""",
				"data/v/dialog/d.json" to """{"type":"minecraft:notice","action":{"action":{"type":"minecraft:dynamic/run_command","template":"function v:g"}}}""",
				"data/v/function/notes.json" to """{"action":"run_command","command":"function v:h"}""",
			)
		).shouldBeEmpty()
	}

	test("inline loot tables are not references, what they hold is read") {
		diagnostics(
			mapOf(
				MAIN to "say hi",
				"data/v/loot_table/a.json" to """
					{"pools":[{"rolls":1,"entries":[{"type":"loot_table","value":{"pools":[{"rolls":1,"condition":"v:inner","entries":[]}]}}]}]}
				""",
				"data/v/advancement/b.json" to """{"display":{"title":{"text":"t","click_event":{"action":"run_command","command":"function v:title"}}}}""",
			)
		) shouldBe listOf(
			use("loot_table v:a", "predicate", "v:inner"),
			call("advancement v:b", "v:title"),
		)
	}

	test("the positions Kore writes IDs at are read, from the model and from its exported files alike") {
		val pack = dataPack("v") {
			function("main") {
				tellraw(allPlayers(), textComponent("x") { clickEvent { runCommand("function v:f_click") } })
			}

			predicate("p") {
				reference(PredicateArgument("p_ref", "v"))
				inverted(PredicateArgument("p_not", "v"))
				anyOf {
					reference(PredicateArgument("p_any", "v"))
					randomChance(0.5f)
				}
			}

			lootTable("table") {
				modifier {
					reference(ItemModifierArgument("m_table", "v"))
					filtered {
						onPass { reference(ItemModifierArgument("m_pass", "v")) }
						onFail { reference(ItemModifierArgument("m_fail", "v")) }
					}
					modifyContents(ContentComponentTypes.CONTAINER) { modifier { reference(ItemModifierArgument("m_contents", "v")) } }
					sequence { reference(ItemModifierArgument("m_sequence", "v")) }
				}

				pool {
					condition(PredicateArgument("p_pool", "v"))
					modifier { reference(ItemModifierArgument("m_pool", "v")) }
					entries {
						lootTable(LootTableArgument("t_one", "v"))
						lootTable(LootTableArgument("t_two", "v"), LootTableArgument("t_three", "v"))
							lootTable(LootTableTagArgument("t_tag", "v"))
						alternatives { children { item(Items.APPLE) { condition(PredicateArgument("p_entry", "v")) } } }
					}
				}
			}

			itemModifier("lone") { reference(ItemModifierArgument("m_single", "v")) }

			enchantment("zap") { effects { hitBlock { runFunction(FunctionArgument("f_zap", "v")) } } }

			dialogBuilder.notice("menu", "title") {
				action("go") { action { runCommand("function v:f_dialog") } }
			}

			dialogBuilder.notice("template", "title") {
				action("go") { action { dynamicRunCommand($$"function v:f_template {name:\"$(name)\"}") } }
			}

			configuration.validation.enabled = false
		}

		val fromModel = pack.validate().map(Diagnostic::toString)
		fromModel shouldContainExactlyInAnyOrder listOf(
			call("function v:main, line 1", "v:f_click"),
			call("enchantment v:zap", "v:f_zap"),
			call("dialog v:menu", "v:f_dialog"),
			use("predicate v:p", "predicate", "v:p_ref"),
			use("predicate v:p", "predicate", "v:p_not"),
			use("predicate v:p", "predicate", "v:p_any"),
			use("loot_table v:table", "item modifier", "v:m_table"),
			use("loot_table v:table", "item modifier", "v:m_pass"),
			use("loot_table v:table", "item modifier", "v:m_fail"),
			use("loot_table v:table", "item modifier", "v:m_contents"),
			use("loot_table v:table", "item modifier", "v:m_sequence"),
			use("loot_table v:table", "predicate", "v:p_pool"),
			use("loot_table v:table", "item modifier", "v:m_pool"),
			use("loot_table v:table", "loot table", "v:t_one"),
			use("loot_table v:table", "loot table", "v:t_two"),
			use("loot_table v:table", "loot table", "v:t_three"),
			use("loot_table v:table", "predicate", "v:p_entry"),
			use("item_modifier v:lone", "item modifier", "v:m_single"),
		)
		diagnostics(pack.exportAsStrings()) shouldBe fromModel
	}

	test("a resource that can't be written fails the validation with its own message") {
		val pack = dataPack("v") {
			function("main") { addLine("function v:main") }
			itemModifier("empty") {}
		}

		shouldThrow<IllegalArgumentException> { pack.validate() }.message shouldContain "needs at least one function"
	}

	test("a trailing comma or a comment is reported, the file being read nonetheless, and a byte order mark is nothing") {
		val result = Validation.validatePack(
			mapOf(
				MAIN to "say hi",
				"data/v/loot_table/comma.json" to """{"pools":[{"rolls":1,"condition":"v:gone","entries":[],},]}""",
				"data/v/tags/function/comment.json" to "{\n// hooks\n\"values\":[\"v:nope\"]}",
				"data/v/predicate/bom.json" to "\uFEFF{\"type\":\"minecraft:killed_by_player\"}",
				"data/v/predicate/broken.json" to "{",
			)
		)

		result.map { "${it.severity} ${it.location}" } shouldBe listOf(
			"WARNING loot_table v:comma",
			"WARNING tags/function v:comment",
			"WARNING predicate v:broken",
			"WARNING loot_table v:comma",
			"WARNING tags/function v:comment",
		)
		result[0].message shouldBe "has a trailing comma or a comment, so the game skips the file"
	}
})
