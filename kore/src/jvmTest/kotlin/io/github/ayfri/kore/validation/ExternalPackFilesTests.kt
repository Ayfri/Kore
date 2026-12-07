package io.github.ayfri.kore.validation

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.generated.DEFAULT_PACK_FORMAT
import io.github.ayfri.kore.generated.MINECRAFT_VERSION
import io.github.ayfri.kore.validation.checks.UnknownVanillaIdCheck
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.io.files.FileNotFoundException
import kotlinx.io.files.Path
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private val files = mapOf(
	"pack.mcmeta" to """{"pack":{"description":"x","pack_format":1},"overlays":{"entries":[{"directory":"new","min_format":1,"max_format":2}]}}""",
	"data/v/function/main.mcfunction" to "function v:missing\nfunction v:overlaid",
	"data/v/advancement/a.json" to """{"parent":"v:typo"}""",
	"new/data/v/function/overlaid.mcfunction" to "say hi",
)

private val expected get() = listOf(
	"[command-syntax] file pack.mcmeta: declares data formats 1-1, which don't include ${DataPack.DEFAULT_PACK_FORMAT.major} " +
		"(Minecraft $MINECRAFT_VERSION), so the command syntax isn't checked",
	"[target-version] file pack.mcmeta: declares data formats 1-1, which don't include ${DataPack.DEFAULT_PACK_FORMAT.major} " +
		"(Minecraft $MINECRAFT_VERSION), so the game lists the pack as incompatible",
	"[undefined-reference] function v:main, line 1: calls `v:missing`, which the pack never defines",
	"[undefined-reference] advancement v:a: uses the advancement `v:typo`, which the pack never defines",
)

class ExternalPackFilesTests : FunSpec({
	val root = Files.createTempDirectory("kore_external_pack_tests").toFile()
	afterSpec { root.deleteRecursively() }

	test("a folder is read from its data directory") {
		val folder = File(root, "folder_pack")
		files.forEach { (path, content) -> File(folder, path).apply { parentFile.mkdirs() }.writeText(content) }

		Validation.validatePack(Path(folder.absolutePath)).map(Diagnostic::toString) shouldBe expected
	}

	test("a zip compressed by another tool is read in memory") {
		val zip = File(root, "zip_pack.zip")
		ZipOutputStream(zip.outputStream()).use { output ->
			files.forEach { (path, content) ->
				output.putNextEntry(ZipEntry(path))
				output.write(content.encodeToByteArray())
				output.closeEntry()
			}
		}

		Validation.validatePack(Path(zip.absolutePath)).map(Diagnostic::toString) shouldBe expected
	}

	test("the ids and the symbols a known pack creates count as defined and declared") {
		val main = File(root, "main_pack")
		File(main, "data/v/function/main.mcfunction").apply { parentFile.mkdirs() }
			.writeText("function v:extra\nfunction v:missing\nscoreboard objectives add kills dummy\nscoreboard players add @s hits 1")
		val library = File(root, "library_pack")
		File(library, "data/v/function/extra.mcfunction").apply { parentFile.mkdirs() }.writeText("scoreboard objectives add hits dummy")

		Validation.validatePack(main.absolutePath).map { it.message } shouldBe listOf(
			"uses the objective `hits`, which the pack never creates",
			"calls `v:extra`, which the pack never defines",
			"calls `v:missing`, which the pack never defines",
		)
		Validation.validatePack(main.absolutePath) { knownPacks += Path(library.absolutePath) }.map { it.message } shouldBe
			listOf("calls `v:missing`, which the pack never defines")
	}

	test("a tag a known pack defines isn't reported by unknown-vanilla-id") {
		val main = File(root, "tag_main_pack")
		File(main, "data/v/function/main.mcfunction").apply { parentFile.mkdirs() }.writeText("clear @s #minecraft:from_library")
		val library = File(root, "tag_library_pack")
		File(library, "data/minecraft/tags/item/from_library.json").apply { parentFile.mkdirs() }.writeText("""{"values":["minecraft:stick"]}""")

		fun messages(block: Validation.() -> Unit) = Validation.validatePack(main.absolutePath) {
			this[UnknownVanillaIdCheck] = Severity.WARNING
			block()
		}.filter { it.check == UnknownVanillaIdCheck }.map { it.message }

		messages {} shouldBe listOf("uses the item tag `#minecraft:from_library`, which doesn't exist in Minecraft $MINECRAFT_VERSION")
		messages { knownPacks += Path(library.absolutePath) } shouldBe emptyList()
	}

	test("a path that doesn't exist is an error") {
		shouldThrow<FileNotFoundException> { Validation.validatePack(Path(File(root, "nothing").absolutePath)) }
		shouldThrow<FileNotFoundException> { Validation.validatePack(Path(File(root, "nothing.zip").absolutePath)) }
	}
})
