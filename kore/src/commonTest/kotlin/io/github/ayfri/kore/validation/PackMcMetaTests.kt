package io.github.ayfri.kore.validation

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.generated.DEFAULT_PACK_FORMAT
import io.github.ayfri.kore.generated.MINECRAFT_VERSION
import io.github.ayfri.kore.pack.maxFormat
import io.github.ayfri.kore.pack.minFormat
import io.github.ayfri.kore.pack.overlays
import io.github.ayfri.kore.pack.pack
import io.github.ayfri.kore.validation.checks.CommandSyntaxCheck
import io.github.ayfri.kore.validation.checks.PackMcMetaCheck
import io.github.ayfri.kore.validation.checks.TargetVersionCheck
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.string.shouldStartWith
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

private const val IGNORED = "the game ignores the whole pack"
private const val INCOMPATIBLE = "the game can't read the format of the pack and treats it as incompatible"
private const val NOT_A_FORMAT = "that is neither a positive integer nor a `[major, minor]` list"

private fun diagnostics(content: String) = Validation.validatePack(mapOf("pack.mcmeta" to content)) {
	checks.clear()
	checks += PackMcMetaCheck
}

private fun messages(content: String) = diagnostics(content).map { it.message }

private fun formats(fields: String) = messages("""{"pack":{"description":"x",$fields}}""")

private const val NEW = """"min_format":100,"max_format":121"""

class PackMcMetaTests : FunSpec({
	test("a file the game can't read at all is reported") {
		diagnostics("{").single().toString() shouldStartWith "[pack-mcmeta] file pack.mcmeta: isn't valid JSON, $IGNORED: "
		messages("{}") shouldBe listOf("has no `pack` object, $IGNORED")
		messages("""{"pack":[]}""") shouldBe listOf("has no `pack` object, $IGNORED")
		messages("""{"pack":{"min_format":121,"max_format":121}}""") shouldBe listOf("has no `pack.description`, $IGNORED")
	}

	test("a trailing comma or a comment is reported, the file being checked nonetheless") {
		val found = diagnostics("""{"pack":{"description":"x","pack_format":121,},}""")

		found.map { it.severity } shouldBe listOf(Severity.WARNING, Severity.WARNING, Severity.WARNING)
		found.first().message shouldBe "has a trailing comma or a comment, $IGNORED"
		listOf(
			"""/* a */{"pack":{"description":"x",$NEW}}""",
			"""{"pack":{"description":"x",$NEW} // a
				|}""".trimMargin(),
		).forEach { messages(it) shouldBe listOf("has a trailing comma or a comment, $IGNORED") }
	}

	test("a decimal format of the pack or of an overlay is a warning, even in the error mode") {
		val content = """{"pack":{"description":"x","min_format":94.1,"max_format":95},"overlays":{"entries":[{"directory":"a","min_format":95.5,"max_format":95}]}}"""

		Validation.validatePack(mapOf("pack.mcmeta" to content)) {
			checks.clear()
			checks += PackMcMetaCheck
			mode = Severity.ERROR
		}.map { it.severity to it.message } shouldBe listOf(
			Severity.WARNING to "has a decimal `min_format`, which the game reads as `94`, write `[94, minor]` for a minor version",
			Severity.WARNING to "has a decimal `min_format` in the overlay `a`, which the game reads as `95`, write `[95, minor]` for a minor version",
		)
	}

	test("nothing after the first object is read, like in the game") {
		listOf(" // made by me", "\n/* } */\n", ",", "}").forEach {
			messages("""{"pack":{"description":"} /* \" {",$NEW}}$it""").shouldBeEmpty()
		}
	}

	test("a format above 81 needs a readable min_format and max_format, in order") {
		val missing = listOf("has no `min_format`, $INCOMPATIBLE", "has no `max_format`, $INCOMPATIBLE")
		formats(""""pack_format":82""") shouldBe missing
		formats(""""other":1""") shouldBe missing
		formats(""""min_format":88""") shouldBe listOf("has no `max_format`, $INCOMPATIBLE")
		formats(""""pack_format":48,"max_format":88""") shouldBe listOf("has no `min_format`, $INCOMPATIBLE")
		listOf("\"88\"", "[]", "[88,\"0\"]", "{}", "-1").forEach {
			formats(""""min_format":$it,"max_format":121""") shouldBe listOf("has a `min_format` $NOT_A_FORMAT, $INCOMPATIBLE")
		}
		listOf("100,\"max_format\":99", "[100,1],\"max_format\":[100,0]").forEach {
			formats(""""min_format":$it""") shouldBe listOf("has a `min_format` greater than its `max_format`, $INCOMPATIBLE")
		}
	}

	test("every accepted form of a format, and a pack only declaring older formats, are fine") {
		listOf(
			""""min_format":82,"max_format":121""",
			""""min_format":[82],"max_format":[121,0]""",
			""""min_format":[82,5],"max_format":82""",
			""""min_format":[82,0,7],"max_format":121""",
			""""min_format":48,"max_format":121,"pack_format":48,"supported_formats":[48,121]""",
			""""pack_format":48""",
			""""pack_format":48,"supported_formats":[48,81]""",
			""""pack_format":48,"min_format":50,"max_format":49""",
			""""supported_formats":[48,60]""",
		).forEach { formats(it).shouldBeEmpty() }
	}

	test("the pack.mcmeta Kore writes with newer overlays only is fine, without formats") {
		val pack = dataPack("v") {
			overlays {
				entry("new") {
					minFormat(100)
					maxFormat(121)
				}
			}
		}

		pack.validate().shouldBeEmpty()
		pack.generatePackMCMetaFile() shouldNotContain "formats"
	}

	test("a Kore pack mixing an overlay for older versions with a newer one only writes formats in both") {
		val pack = dataPack("v") {
			pack {
				minFormat(48)
				maxFormat(121)
			}
			overlays {
				entry("old") {
					minFormat(48)
					maxFormat(81)
				}
				entry("new") {
					minFormat(100)
					maxFormat(121)
				}
			}
		}

		pack.validate().shouldBeEmpty()
		val entries = Json.parseToJsonElement(pack.generatePackMCMetaFile()).jsonObject.getValue("overlays").jsonObject.getValue("entries")
		entries.jsonArray.map { it.jsonObject["formats"].toString() } shouldBe listOf(
			"""{"min_inclusive":48,"max_inclusive":81}""",
			"""{"min_inclusive":100,"max_inclusive":121}""",
		)
	}

	test("a range set on the default pack never writes a pack_format outside it") {
		fun packFormat(min: Int, max: Int) = Json.parseToJsonElement(
			dataPack("v") { pack { minFormat(min); maxFormat(max) } }.generatePackMCMetaFile()
		).jsonObject.getValue("pack").jsonObject["pack_format"]

		packFormat(48, 60) shouldBe JsonPrimitive(48)
		packFormat(90, 94) shouldBe null
	}

	test("a pack without pack.mcmeta isn't reported, a Kore pack with a minimum above its maximum is") {
		Validation.validatePack(mapOf("data/v/function/main.mcfunction" to "say hi")).shouldBeEmpty()
		dataPack("v") {}.validate().shouldBeEmpty()
		dataPack("v") {
			pack {
				minFormat(100)
				maxFormat(99)
			}
		}.validate().map { it.message } shouldBe listOf("has a `min_format` greater than its `max_format`, $INCOMPATIBLE")
	}

	test("a pack whose formats don't include the targeted version's is reported by target-version") {
		val target = DataPack.DEFAULT_PACK_FORMAT.major
		fun targetVersion(content: String) = Validation.validatePack(mapOf("pack.mcmeta" to content)) {
			checks.clear()
			checks += TargetVersionCheck
		}

		targetVersion("""{"pack":{"description":"x","min_format":48,"max_format":48}}""").map { it.toString() } shouldBe listOf(
			"[target-version] file pack.mcmeta: declares data formats 48-48, which don't include $target (Minecraft $MINECRAFT_VERSION), so the game lists the pack as incompatible",
		)
		targetVersion("""{"pack":{"description":"x","min_format":48,"max_format":999}}""").shouldBeEmpty()
		targetVersion("""{"pack":{"description":"x","pack_format":48}}""").single().check shouldBe TargetVersionCheck
		dataPack("v") {
			pack {
				minFormat(48)
				maxFormat(48)
			}
		}.validate().map { it.check } shouldBe listOf(CommandSyntaxCheck, TargetVersionCheck)
	}
})
