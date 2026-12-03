package io.github.ayfri.kore.generation

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe

class PackFilesTests : FunSpec({
	test("the data root is the shortest folder holding data, empty for a pack at the root") {
		dataRootOf(listOf("pack.mcmeta", "repo-main/pack.mcmeta", "repo-main/data/v/function/a.mcfunction")) shouldBe "repo-main"
		dataRootOf(listOf("overlay_1/data/v/function/a.mcfunction", "data/v/function/a.mcfunction")) shouldBe ""
		dataRootOf(listOf("pack.mcmeta", "assets/v/lang/en_us.json")) shouldBe ""
		"repo-main/data/v/x.json".relativeToDataRoot("repo-main") shouldBe "data/v/x.json"
	}

	test("a resource path gives its data folder, namespace, name and extension") {
		parsePackFilePath("data/v/function/a/b.c.mcfunction") shouldBe PackFilePath(".mcfunction", "function", "a/b.c", "v")
		parsePackFilePath("data/v/loot_table/chests/a.json") shouldBe PackFilePath(".json", "loot_table", "chests/a", "v")
		parsePackFilePath("data/v/worldgen/biome/b.json") shouldBe PackFilePath(".json", "worldgen/biome", "b", "v")
		parsePackFilePath("data/v/tags/block/c.json") shouldBe PackFilePath(".json", "tags/block", "c", "v")
		parsePackFilePath("data/v/tags/worldgen/biome/d.json") shouldBe PackFilePath(".json", "tags/worldgen/biome", "d", "v")
		parsePackFilePath("data/v/loot_table/chests/a.json")!!.id shouldBe "v:chests/a"
	}

	test("a path outside data or without a file below its folder is not a resource") {
		parsePackFilePath("pack.mcmeta").shouldBeNull()
		parsePackFilePath("assets/v/lang/en_us.json").shouldBeNull()
		parsePackFilePath("data/v/function").shouldBeNull()
		parsePackFilePath("data/v/worldgen/biome.json").shouldBeNull()
		parsePackFilePath("data/v/tags/worldgen/d.json").shouldBeNull()
	}
})
