package io.github.ayfri.kore.serialization

import io.github.ayfri.kore.arguments.actions.*
import io.github.ayfri.kore.arguments.chatcomponents.*
import io.github.ayfri.kore.arguments.chatcomponents.hover.showEntity
import io.github.ayfri.kore.arguments.chatcomponents.hover.showItem
import io.github.ayfri.kore.arguments.chatcomponents.hover.showText
import io.github.ayfri.kore.arguments.colors.Color
import io.github.ayfri.kore.arguments.components.item.damage
import io.github.ayfri.kore.arguments.components.item.lore
import io.github.ayfri.kore.arguments.maths.vec3
import io.github.ayfri.kore.arguments.types.literals.randomPlayer
import io.github.ayfri.kore.arguments.types.literals.self
import io.github.ayfri.kore.arguments.types.literals.uuid
import io.github.ayfri.kore.arguments.types.resources.storage
import io.github.ayfri.kore.assertions.assertsIs
import io.github.ayfri.kore.assertions.assertsIsJson
import io.github.ayfri.kore.commands.function
import io.github.ayfri.kore.commands.say
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.features.predicates.conditions.matchTool
import io.github.ayfri.kore.features.predicates.predicate
import io.github.ayfri.kore.features.predicates.sub.components
import io.github.ayfri.kore.generated.Atlases
import io.github.ayfri.kore.generated.Dialogs
import io.github.ayfri.kore.generated.EntityTypes
import io.github.ayfri.kore.generated.Items
import io.github.ayfri.kore.generated.Textures
import io.github.ayfri.kore.utils.jsonSerializer
import io.github.ayfri.kore.utils.pretty
import io.github.ayfri.kore.utils.set
import io.github.ayfri.kore.utils.toSnbt
import io.kotest.assertions.throwables.shouldThrowAny
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

fun chatComponentsTests() {
	val simplePlainText = textComponent("Hello, world!")
	simplePlainText assertsIsJson "\"Hello, world!\""

	val combinedPlainText = textComponent("Hello, ") + text("world!") {
		color = Color.RED
		bold = true
	}

	combinedPlainText assertsIsJson """
		[
			{
				"type": "text",
				"text": "Hello, "
			},
			{
				"type": "text",
				"bold": true,
				"color": "red",
				"text": "world!"
			}
		]
	""".trimIndent()

	val prefix = textComponent("[Kore] ")
	prefix + text("first")
	prefix + textComponent("second")
	prefix assertsIsJson "\"[Kore] \""

	val root = text("root") { extra = textComponent("own") }
	ChatComponents(root, text("next")).toComponent().toNbtTag().toSnbt() assertsIs """{type:text,extra:[own,next],text:root}"""
	root.extra assertsIs textComponent("own")

	val entityComponent = entityComponent(self(), separator = " ")
	entityComponent assertsIsJson """
		{
			"type": "selector",
			"selector": "@s",
			"separator": " "
		}
	""".trimIndent()

	val keybindComponent = keybindComponent("key.sprint")
	keybindComponent assertsIsJson """
		{
			"type": "keybind",
			"keybind": "key.sprint"
		}
	""".trimIndent()

	val nbtComponentEntity = nbtComponent("test", self())
	nbtComponentEntity assertsIsJson """
		{
			"type": "nbt",
			"entity": "@s",
			"nbt": "test",
			"source": "entity"
		}
	""".trimIndent()

	val nbtComponentBlock = nbtComponent("test", vec3(0, 0, 0))
	nbtComponentBlock assertsIsJson """
		{
			"type": "nbt",
			"block": "0 0 0",
			"nbt": "test",
			"source": "block"
		}
	""".trimIndent()

	val nbtComponentStorage = nbtComponent("test", storage("my_storage"))
	nbtComponentStorage assertsIsJson """
		{
			"type": "nbt",
			"nbt": "test",
			"source": "storage",
			"storage": "minecraft:my_storage"
		}
	""".trimIndent()

	val objectComponent = objectComponent(Textures.Block.ACACIA_LOG, Atlases.BLOCKS)
	objectComponent assertsIsJson """
		{
			"type": "object",
			"object": "atlas",
			"atlas": "minecraft:blocks",
			"sprite": "minecraft:block/acacia_log"
		}
	""".trimIndent()

	val objectComponentNoAtlas = objectComponent(Textures.Block.ACACIA_LOG)
	objectComponentNoAtlas assertsIsJson """
		{
			"type": "object",
			"object": "atlas",
			"sprite": "minecraft:block/acacia_log"
		}
	""".trimIndent()

	val objectComponentWithFallback = objectComponent(Textures.Block.ACACIA_LOG, fallback = textComponent("acacia log"))
	objectComponentWithFallback assertsIsJson """
		{
			"type": "object",
			"object": "atlas",
			"fallback": "acacia log",
			"sprite": "minecraft:block/acacia_log"
		}
	""".trimIndent()

	val playerObject = playerObjectComponent("ayfri", hat = true) {
		player {
			property("textures", "base64_encoded_texture_data")
		}
	}
	playerObject assertsIsJson """
		{
			"type": "object",
			"object": "player",
			"player": {
				"name": "ayfri",
				"properties": [
					{
						"name": "textures",
						"value": "base64_encoded_texture_data"
					}
				]
			},
			"hat": true
		}
	""".trimIndent()

	val playerObjectWithFallback = playerObjectComponent("ayfri", fallback = textComponent("ayfri's head"))
	playerObjectWithFallback assertsIsJson """
		{
			"type": "object",
			"object": "player",
			"fallback": "ayfri's head",
			"player": {
				"name": "ayfri"
			}
		}
	""".trimIndent()

	val playerObjectWithId = playerObjectComponent(uuid("8667ba71-b85a-4004-af54-457a9734eed7"))
	playerObjectWithId assertsIsJson """
		{
			"type": "object",
			"object": "player",
			"player": {
				"id": [
					-2040022415,
					-1202044924,
					-1353431686,
					-1758138665
				]
			}
		}
	""".trimIndent()
	playerObjectWithId.toNbtTag().toSnbt() assertsIs """{type:object,object:player,player:{id:[I;-2040022415,-1202044924,-1353431686,-1758138665]}}"""

	val scoreComponent = scoreComponent("my_objective", randomPlayer())
	scoreComponent assertsIsJson """
		{
			"type": "score",
			"score": {
				"name": "@r",
				"objective": "my_objective"
			}
		}
	""".trimIndent()

	val scoreSelfComponent = scoreComponent("my_objective")
	scoreSelfComponent assertsIsJson """
		{
			"type": "score",
			"score": {
				"name": "*",
				"objective": "my_objective"
			}
		}
	""".trimIndent()

	val translatedComponent = translatedTextComponent("block.minecraft.stone")
	translatedComponent assertsIsJson """
		{
			"type": "translatable",
			"translate": "block.minecraft.stone"
		}
	""".trimIndent()

	val translatedComponentWithArgs =
		translatedTextComponent("chat.type.advancement.goal", listOf("Kore", "The best library!"))
	translatedComponentWithArgs assertsIsJson """
		{
			"type": "translatable",
			"translate": "chat.type.advancement.goal",
			"with": [
				{
					"type": "text",
					"text": "Kore"
				},
				{
					"type": "text",
					"text": "The best library!"
				}
			]
		}
	""".trimIndent()

	val translatedComponentWithComponents = translatedTextComponent(
		"chat.type.advancement.goal", listOf(
			textComponent("Kore", color = Color.AQUA),
			scoreComponent("kills", self()),
		)
	)
	translatedComponentWithComponents assertsIsJson """
		{
			"type": "translatable",
			"translate": "chat.type.advancement.goal",
			"with": [
				{
					"type": "text",
					"color": "aqua",
					"text": "Kore"
				},
				{
					"type": "score",
					"score": {
						"name": "@s",
						"objective": "kills"
					}
				}
			]
		}
	""".trimIndent()

	val hoverEventComponent = textComponent("Hover me!") {
		hoverEvent {
			showText("Hello, world!")
		}
	}

	hoverEventComponent assertsIsJson """
		{
			"type": "text",
			"hover_event": {
				"action": "show_text",
				"value": "Hello, world!"
			},
			"text": "Hover me!"
		}
	""".trimIndent()

	val hoverEventComponentWithItem = textComponent("Hover me!") {
		hoverEvent {
			showItem(Items.DIAMOND_SWORD {
				damage(5)
			}, 5)
		}
	}

	hoverEventComponentWithItem assertsIsJson """
		{
			"type": "text",
			"hover_event": {
				"action": "show_item",
				"id": "minecraft:diamond_sword",
				"count": 5,
				"components": {
					"damage": 5
				}
			},
			"text": "Hover me!"
		}
	""".trimIndent()

	textComponent("Hover me!") { hoverEvent { showItem(Items.STICK) } } assertsIsJson """
		{
			"type": "text",
			"hover_event": {
				"action": "show_item",
				"id": "minecraft:stick"
			},
			"text": "Hover me!"
		}
	""".trimIndent()

	textComponent("Hover me!") {
		hoverEvent { showEntity(EntityTypes.PIG, uuid = uuid("12345678-1234-1234-1234-123456789abc")) }
	} assertsIsJson """
		{
			"type": "text",
			"hover_event": {
				"action": "show_entity",
				"id": "minecraft:pig",
				"uuid": "12345678-1234-1234-1234-123456789abc"
			},
			"text": "Hover me!"
		}
	""".trimIndent()

	textComponent("Hover me!") {
		hoverEvent { showEntity(EntityTypes.PIG, "Bob", intArrayOf(1, 2, 3, 4)) }
	} assertsIsJson """
		{
			"type": "text",
			"hover_event": {
				"action": "show_entity",
				"id": "minecraft:pig",
				"name": {
					"type": "text",
					"text": "Bob"
				},
				"uuid": [
					1,
					2,
					3,
					4
				]
			},
			"text": "Hover me!"
		}
	""".trimIndent()


	dataPack("components_serialization") {
		pretty()

		predicate("escaped_list") {
			matchTool {
				components {
					lore("test", Color.RED)
				}
			}
		}

		predicates.last() assertsIs """
			{
				"type": "minecraft:match_tool",
				"predicate": {
					"components": {
						"lore": [
							{
								"type": "text",
								"color": "red",
								"text": "test"
							}
						]
					}
				}
			}
		""".trimIndent()

		predicate("escaped_list2") {
			matchTool {
				components {
					lore(textComponent("text1") + text("text2") + text("text3"))
				}
			}
		}

		predicates.last() assertsIs """
			{
				"type": "minecraft:match_tool",
				"predicate": {
					"components": {
						"lore": [
							"text1",
							"text2",
							"text3"
						]
					}
				}
			}
		""".trimIndent()
	}

	chatComponentsExtra()
	chatComponentsOnClick()
	chatComponentAllFields()
}

private fun chatComponentsExtra() {
	val withExtraMultiple = entityComponent(self()) {
		extra = textComponent("test1") + text("test2")
	}
	withExtraMultiple assertsIs """{type:selector,extra:[test1,test2],selector:"@s"}"""

	val withExtraSingle = entityComponent(self()) {
		extra = textComponent("test1")
	}
	withExtraSingle assertsIs """{type:selector,extra:[test1],selector:"@s"}"""
}

private fun chatComponentsOnClick() {
	textComponent("change page") {
		clickEvent {
			changePage(2)
		}
	} assertsIsJson """
		{
			"type": "text",
			"click_event": {
				"action": "change_page",
				"page": 2
			},
			"text": "change page"
		}
	""".trimIndent()

	textComponent("copy to clipboard") {
		clickEvent {
			copyToClipboard("test")
		}
	} assertsIsJson """
		{
			"type": "text",
			"click_event": {
				"action": "copy_to_clipboard",
				"value": "test"
			},
			"text": "copy to clipboard"
		}
	""".trimIndent()

	textComponent("custom") {
		clickEvent {
			custom("test") {
				this["data"] = "thing"
			}
		}
	} assertsIsJson """
		{
			"type": "text",
			"click_event": {
				"action": "custom",
				"id": "test",
				"payload": {
					"data": "thing"
				}
			},
			"text": "custom"
		}
	""".trimIndent()

	textComponent("open url") {
		clickEvent {
			openUrl("https://www.google.com")
		}
	} assertsIsJson """
		{
			"type": "text",
			"click_event": {
				"action": "open_url",
				"url": "https://www.google.com"
			},
			"text": "open url"
		}
	""".trimIndent()

	textComponent("show dialog") {
		clickEvent {
			showDialog(Dialogs.CUSTOM_OPTIONS)
		}
	} assertsIsJson """
		{
			"type": "text",
			"click_event": {
				"action": "show_dialog",
				"dialog": "minecraft:custom_options"
			},
			"text": "show dialog"
		}
	""".trimIndent()

	textComponent("suggest command") {
		clickEvent {
			suggestCommand {
				say("Suggest command")
			}
		}
	} assertsIsJson """
		{
			"type": "text",
			"click_event": {
				"action": "suggest_command",
				"command": "/say Suggest command"
			},
			"text": "suggest command"
		}
	""".trimIndent()

	textComponent("run command") {
		clickEvent {
			runCommand {
				say("Run command")
			}
		}
	} assertsIsJson """
		{
			"type": "text",
			"click_event": {
				"action": "run_command",
				"command": "say Run command"
			},
			"text": "run command"
		}
	""".trimIndent()

	textComponent("run function") {
		clickEvent {
			runCommand {
				function("arena:join")
			}
		}
	} assertsIsJson """
		{
			"type": "text",
			"click_event": {
				"action": "run_command",
				"command": "function arena:join"
			},
			"text": "run function"
		}
	""".trimIndent()

	shouldThrowAny {
		textComponent("unresolvable function") {
			clickEvent {
				runCommand {
					function("join")
				}
			}
		}
	}
}

private fun chatComponentAllFields() {
	val component = textComponent("Hello, world!") {
		bold = true
		italic = true
		underlined = true
		strikethrough = true
		obfuscated = true
		color = Color.RED
		shadowColor = Color.BLUE
		insertion = "insertion"
		clickEvent {
			runCommand {
				say("Run command")
			}
		}
		hoverEvent {
			showText("show_text")
		}
	}

	component assertsIsJson """
		{
			"type": "text",
			"bold": true,
			"click_event": {
				"action": "run_command",
				"command": "say Run command"
			},
			"color": "red",
			"hover_event": {
				"action": "show_text",
				"value": "show_text"
			},
			"insertion": "insertion",
			"italic": true,
			"obfuscated": true,
			"shadow_color": -11184641,
			"strikethrough": true,
			"text": "Hello, world!",
			"underlined": true
		}
	""".trimIndent()
}

class ChatComponentsSerializationTests : FunSpec({
	test("chat components") {
		chatComponentsTests()
	}

	test("a styled first component gets an empty root so its style stays its own") {
		val components = textComponent("a", Color.RED) + text("b")
		components.asString() assertsIs """[{type:text,text:""},{type:text,color:red,text:a},{type:text,text:b}]"""
		jsonSerializer.encodeToString(components) assertsIs """["",{"text":"a","color":"red"},"b"]"""
		jsonSerializer.decodeFromString<ChatComponents>(jsonSerializer.encodeToString(components)) shouldBe components

		(textComponent("a") + text("b", Color.RED)).asString() assertsIs """[{type:text,text:a},{type:text,color:red,text:b}]"""
		text("a") { extra = ChatComponents(text("b")) }.toNbtTag().toSnbt() assertsIs """{type:text,extra:[b],text:a}"""
		jsonSerializer.encodeToString(text("a") { extra = ChatComponents(text("b")) }) assertsIs """{"text":"a","extra":["b"]}"""
		components.toNbtList().toSnbt() assertsIs """[{type:text,color:red,text:a},{type:text,text:b}]"""
	}
})
