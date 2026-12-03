package io.github.ayfri.kore.validation

import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.pack.maxFormat
import io.github.ayfri.kore.pack.minFormat
import io.github.ayfri.kore.pack.overlays
import io.github.ayfri.kore.pack.pack
import io.github.ayfri.kore.validation.checks.PackMcMetaCheck
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.string.shouldStartWith
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

private const val IGNORED = "the game ignores the whole pack"
private const val INCOMPATIBLE = "the game can't read the format of the pack and treats it as incompatible"
private const val NOT_A_FORMAT = "that is neither a positive integer nor a `[major, minor]` list"

private fun diagnostics(content: String) = Validation.validateExternalPack(mapOf("pack.mcmeta" to content)) {
	checks = mutableListOf(PackMcMetaCheck)
}

private fun messages(content: String) = diagnostics(content).map { it.message }

private fun formats(fields: String) = messages("""{"pack":{"description":"x",$fields}}""")

private fun overlays(fields: String, vararg entries: String) =
	messages("""{"pack":{"description":"x",$fields},"overlays":{"entries":[${entries.joinToString()}]}}""")

private const val NEW = """"min_format":100,"max_format":121"""
private const val SPANNING = """"min_format":48,"max_format":121,"pack_format":48,"supported_formats":[48,121]"""

class PackMcMetaTests : FunSpec({
	test("a file the game can't read at all is reported") {
		diagnostics("{").single().toString() shouldStartWith "[pack-mcmeta] file pack.mcmeta: isn't valid JSON, $IGNORED: "
		messages("{}") shouldBe listOf("has no `pack` object, $IGNORED")
		messages("""{"pack":[]}""") shouldBe listOf("has no `pack` object, $IGNORED")
		messages("""{"pack":{"min_format":121,"max_format":121}}""") shouldBe listOf("has no `pack.description`, $IGNORED")
	}

	test("a trailing comma or a comment is an error, the file being checked nonetheless") {
		val found = diagnostics("""{"pack":{"description":"x","pack_format":121,},}""")

		found.map { it.severity } shouldBe listOf(Severity.ERROR, Severity.ERROR)
		found.first().message shouldBe "has a trailing comma or a comment, $IGNORED"
		listOf(
			"""/* a */{"pack":{"description":"x",$NEW}}""",
			"""{"pack":{"description":"x",$NEW} // a
				|}""".trimMargin(),
		).forEach { messages(it) shouldBe listOf("has a trailing comma or a comment, $IGNORED") }
	}

	test("nothing after the first object is read, like in the game") {
		listOf(" // made by me", "\n/* } */\n", ",", "}").forEach {
			messages("""{"pack":{"description":"} /* \" {",$NEW}}$it""").shouldBeEmpty()
		}
	}

	test("a format above 81 needs a readable min_format and max_format, in order") {
		formats(""""pack_format":82""") shouldBe listOf("has the `pack_format` 82 without `min_format` and `max_format`, required above 81, $INCOMPATIBLE")
		formats(""""other":1""") shouldBe listOf("declares no format, `min_format` and `max_format` are missing, $INCOMPATIBLE")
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
			""""min_format":[82,0,7],"max_format":121.5""",
			""""pack_format":48""",
			""""pack_format":48,"supported_formats":[48,81]""",
			""""pack_format":48,"min_format":48""",
			""""pack_format":48,"min_format":50,"max_format":49""",
			""""supported_formats":[48,60]""",
		).forEach { formats(it).shouldBeEmpty() }
	}

	test("a format range spanning 81 needs a matching supported_formats and a pack_format") {
		formats(""""min_format":48,"max_format":121""") shouldBe listOf(
			"has no `supported_formats`, required when `min_format` is 81 or below, $INCOMPATIBLE",
			"has no `pack_format`, required when `min_format` is 81 or below, $INCOMPATIBLE",
		)
		formats(""""min_format":48,"max_format":121,"pack_format":48,"supported_formats":[50,100]""") shouldBe listOf(
			"has `supported_formats` starting at 50 instead of the `min_format` major 48, $INCOMPATIBLE",
			"has `supported_formats` ending at 100, neither the `max_format` major 121 nor 81, $INCOMPATIBLE",
		)
		formats(""""min_format":6,"max_format":121,"pack_format":6,"supported_formats":[6,121]""") shouldBe
			listOf("has the `pack_format` 6, which must be 15 or above, $INCOMPATIBLE")
		listOf(SPANNING, """"min_format":48,"max_format":121,"pack_format":81,"supported_formats":{"min_inclusive":48,"max_inclusive":81}""")
			.forEach { formats(it).shouldBeEmpty() }
	}

	test("above 81, supported_formats is rejected and a pack_format must be in the range") {
		formats("""$NEW,"supported_formats":[100,121]""") shouldBe
			listOf("has `supported_formats`, rejected when `min_format` is above 81, $INCOMPATIBLE")
		formats("""$NEW,"pack_format":48""") shouldBe
			listOf("has the `pack_format` 48 outside of its `min_format` and `max_format`, 100 to 121, $INCOMPATIBLE")
		formats("""$NEW,"pack_format":110""").shouldBeEmpty()
		formats(""""pack_format":48,"supported_formats":[48,99]""") shouldBe
			listOf("has `supported_formats` up to 99 without `min_format` and `max_format`, required above 81, $INCOMPATIBLE")
		formats(""""min_format":48,"max_format":60,"pack_format":10,"supported_formats":[1,2]""").shouldBeEmpty()
	}

	test("a broken overlay entry of a pack declaring a format above 81 is reported") {
		overlays(
			NEW,
			"""{"min_format":100,"max_format":101}""",
			"""{"directory":"a/b","min_format":100,"max_format":101}""",
			"""{"directory":"one","min_format":100}""",
			"""{"directory":"reversed","min_format":101,"max_format":100}""",
			"""{"directory":"kept","min_format":100,"max_format":101,"formats":[100,101]}""",
			"""{"directory":"formats","formats":[90,99]}""",
			"1",
		) shouldBe listOf(
			"has no `directory` in the overlay entry 1",
			"has the overlay `a/b`, whose directory only takes `a-z A-Z 0-9 _ - .`",
			"has only one of `min_format` and `max_format` in the overlay `one`",
			"has a `min_format` greater than its `max_format` in the overlay `reversed`",
			"has `formats` in the overlay `kept`, rejected when every overlay starts above 81",
			"has `formats` up to 99 without `min_format` and `max_format` in the overlay `formats`, required above 81",
			"has an overlay entry 7 that isn't an object",
		).map { "$it, $IGNORED" }
		overlays(
			SPANNING,
			"""{"directory":"old","formats":[48,60]}""",
			"""{"directory":"new","min_format":90,"max_format":121}""",
			"""{"directory":"off","min_format":48,"max_format":121,"formats":[50,81]}""",
		) shouldBe listOf(
			"has no `formats` in the overlay `new`, required in every overlay when one starts at 81 or below",
			"has `formats` in the overlay `off` starting at 50 instead of the `min_format` major 48",
		).map { "$it, $IGNORED" }
		messages("""{"pack":{"description":"x",$NEW},"overlays":{}}""") shouldBe listOf("has `overlays` without an `entries` list, $IGNORED")
	}

	test("valid overlays, entries the game skips and overlays of a pack only declaring older formats are fine") {
		overlays(NEW, """{"directory":"a","min_format":100,"max_format":[101,2]}""", """{"directory":"skipped"}""").shouldBeEmpty()
		overlays(
			SPANNING,
			"""{"directory":"old","formats":[48,60]}""",
			"""{"directory":"all","min_format":48,"max_format":121,"formats":[48,121]}""",
			"""{"directory":"later","min_format":90,"max_format":121,"formats":[90,121]}""",
		).shouldBeEmpty()
		overlays(""""pack_format":48""", """{"directory":"a","min_format":48,"max_format":60}""", """{"directory":"b","formats":[57,999]}""")
			.shouldBeEmpty()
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

	test("a pack without pack.mcmeta isn't reported, a Kore pack with a minimum above its maximum is") {
		Validation.validateExternalPack(mapOf("data/v/function/main.mcfunction" to "say hi")).shouldBeEmpty()
		dataPack("v") {}.validate().shouldBeEmpty()
		dataPack("v") {
			pack {
				minFormat(100)
				maxFormat(99)
			}
		}.validate().map { it.message } shouldBe listOf("has a `min_format` greater than its `max_format`, $INCOMPATIBLE")
	}
})
