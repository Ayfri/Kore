package io.github.ayfri.kore.validation

import io.github.ayfri.kore.generated.MINECRAFT_VERSION
import io.github.ayfri.kore.validation.checks.UnknownVanillaIdCheck
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe

private const val MAIN = "data/v/function/main.mcfunction"

/** The messages of `unknown-vanilla-id` for a pack made of [files], a `v:main` function holding [main] included when given. */
private fun unknown(main: String? = null, files: Map<String, String> = emptyMap()) =
	Validation.validatePack(files + listOfNotNull(main?.let { MAIN to it })) { this[UnknownVanillaIdCheck] = Severity.WARNING }
		.filter { it.check == UnknownVanillaIdCheck }
		.map { "${it.location.line ?: it.location} ${it.message}" }

private fun missing(label: String, id: String, hint: String = "") = "uses the $label `$id`, which doesn't exist in Minecraft $MINECRAFT_VERSION$hint"

class UnknownVanillaIdTests : FunSpec({
	test("a typo in a block, an item, an entity type and a mob effect is reported with its closest id") {
		unknown(
			"""
			setblock ~ ~ ~ minecraft:grass_blokc
			give @s diamnd_sword[damage=1]
			summon minecraft:zombi
			effect give @s minecraft:speeed 10
			""".trimIndent()
		) shouldBe listOf(
			"1 " + missing("block", "minecraft:grass_blokc", ", did you mean `minecraft:grass_block`?"),
			"2 " + missing("item", "minecraft:diamnd_sword", ", did you mean `minecraft:diamond_sword`?"),
			"3 " + missing("entity type", "minecraft:zombi", ", did you mean `minecraft:zombie`?"),
			"4 " + missing("mob effect", "minecraft:speeed", ", did you mean `minecraft:speed`?"),
		)
	}

	test("ids and tags of the game, namespaces other than minecraft and item components are never reported") {
		unknown(
			"""
			setblock ~ ~ ~ minecraft:stone[waterlogged=false]
			execute if block ~ ~ ~ #minecraft:logs run say hi
			execute if block ~ ~ ~ #minecraft:mineable/axe run say hi
			give @s mod:ruby
			give @s stick[custom_data={id:"minecraft:nothing"},item_name={text:"minecraft:nothing"}]
			clear @s *
			clear @s minecraft:stick[custom_name="x"]
			summon mod:thing
			execute as @e[type=!player] run say hi
			execute as @e[type=#minecraft:skeletons] run say hi
			setblock ~ ~ ~ ${'$'}(block)
			""".trimIndent()
		).shouldBeEmpty()
	}

	test("a tag the pack defines counts as defined, in any namespace, the one of the game included") {
		val files = mapOf(
			"data/v/tags/block/custom.json" to """{"values":["minecraft:stone"]}""",
			"data/minecraft/tags/item/extra.json" to """{"values":["minecraft:stick"]}""",
		)
		val main = "execute if block ~ ~ ~ #v:custom run say hi\nclear @s #minecraft:extra\nclear @s #minecraft:missing"

		unknown(main, files) shouldBe listOf("3 " + missing("item tag", "#minecraft:missing"))
	}

	test("a selector type is read, with its tag and its negation") {
		unknown("kill @e[type=minecraft:creepr]\nkill @e[type=!#minecraft:skeletonz]\nkill @e[type=creeper]") shouldBe listOf(
			"1 " + missing("entity type", "minecraft:creepr", ", did you mean `minecraft:creeper`?"),
			"2 " + missing("entity type tag", "#minecraft:skeletonz", ", did you mean `#minecraft:skeletons`?"),
		)
	}

	test("the entries of tags are read, the optional ones and other namespaces aside") {
		unknown(
			files = mapOf(
				"data/v/tags/block/a.json" to """{"values":["minecraft:stone","minecraft:ston","#minecraft:logz","mod:x",{"id":"minecraft:nope","required":false},{"id":"minecraft:nope2"}]}""",
				"data/v/tags/entity_type/a.json" to """{"values":["minecraft:zombi"]}""",
			)
		) shouldBe listOf(
			"tags/block v:a " + missing("block", "minecraft:ston", ", did you mean `minecraft:stone`?"),
			"tags/block v:a " + missing("block tag", "#minecraft:logz", ", did you mean `#minecraft:logs`?"),
			"tags/block v:a " + missing("block", "minecraft:nope2"),
			"tags/entity_type v:a " + missing("entity type", "minecraft:zombi", ", did you mean `minecraft:zombie`?"),
		)
	}

	test("the items of loot tables and recipes and the block of a block state condition are read, user data isn't") {
		unknown(
			files = mapOf(
				"data/v/loot_table/a.json" to """
					{"pools":[{"rolls":1,"entries":[
						{"type":"minecraft:item","name":"minecraft:diamnd","functions":[{"function":"minecraft:set_components","components":{"minecraft:custom_data":{"type":"minecraft:item","name":"minecraft:nothing"}}}]},
						{"type":"minecraft:tag","name":"minecraft:logz"},
						{"type":"minecraft:item","name":"minecraft:stick","conditions":[{"condition":"minecraft:block_state_property","block":"minecraft:whet"}]}
					]}]}
				""".trimIndent(),
				"data/v/recipe/a.json" to """
					{"type":"minecraft:crafting_shaped","key":{"#":"#minecraft:planks","S":"minecraft:stik"},"pattern":["#","S"],"result":{"id":"minecraft:stic","count":1}}
				""".trimIndent(),
				"data/v/recipe/b.json" to """{"type":"mod:machine","ingredient":"minecraft:nothing"}""",
			)
		) shouldBe listOf(
			"loot_table v:a " + missing("item", "minecraft:diamnd", ", did you mean `minecraft:diamond`?"),
			"loot_table v:a " + missing("item tag", "#minecraft:logz", ", did you mean `#minecraft:logs`?"),
			"loot_table v:a " + missing("block", "minecraft:whet", ", did you mean `minecraft:wheat`?"),
			"recipe v:a " + missing("item", "minecraft:stic", ", did you mean `minecraft:stick`?"),
			"recipe v:a " + missing("item", "minecraft:stik", ", did you mean `minecraft:stick`?"),
		)
	}

	test("the commands of run_command actions in JSON resources are read") {
		unknown(
			files = mapOf(
				"data/v/dialog/a.json" to """
					{"type":"minecraft:notice","title":"t","action":{"label":"l","action":{"type":"minecraft:run_command","command":"give @s minecraft:diamnd"}}}
				""".trimIndent(),
			)
		) shouldBe listOf("dialog v:a " + missing("item", "minecraft:diamnd", ", did you mean `minecraft:diamond`?"))
	}

	test("a pack made for other data formats isn't checked") {
		unknown("give @s minecraft:nothing", mapOf("pack.mcmeta" to """{"pack":{"pack_format":4,"description":""}}""")).shouldBeEmpty()
	}

	test("the check is off by default, and the mode set for it is the severity of every diagnostic") {
		fun severities(mode: Severity?) = Validation.validatePack(mapOf(MAIN to "give @s minecraft:nothing")) { mode?.let { this[UnknownVanillaIdCheck] = it } }
			.map { it.severity }

		severities(null).shouldBeEmpty()
		severities(Severity.OFF).shouldBeEmpty()
		severities(Severity.WARNING) shouldBe listOf(Severity.WARNING)
		severities(Severity.ERROR) shouldBe listOf(Severity.ERROR)
	}
})
