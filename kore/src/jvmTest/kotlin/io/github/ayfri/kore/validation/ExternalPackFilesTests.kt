package io.github.ayfri.kore.validation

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

private val expected = listOf(
	"[undefined-advancement-reference] advancement v:a: has the parent `v:typo`, which the pack never defines",
	"[undefined-function] function v:main, line 1: calls `v:missing`, which the pack never defines",
)

class ExternalPackFilesTests : FunSpec({
	val root = Files.createTempDirectory("kore_external_pack_tests").toFile()
	afterSpec { root.deleteRecursively() }

	test("a folder is read from its data directory") {
		val folder = File(root, "folder_pack")
		files.forEach { (path, content) -> File(folder, path).apply { parentFile.mkdirs() }.writeText(content) }

		Validation.validateExternalPack(Path(folder.absolutePath)).map(Diagnostic::toString) shouldBe expected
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

		Validation.validateExternalPack(Path(zip.absolutePath)).map(Diagnostic::toString) shouldBe expected
	}

	test("a path that doesn't exist is an error") {
		shouldThrow<FileNotFoundException> { Validation.validateExternalPack(Path(File(root, "nothing").absolutePath)) }
		shouldThrow<FileNotFoundException> { Validation.validateExternalPack(Path(File(root, "nothing.zip").absolutePath)) }
	}
})
