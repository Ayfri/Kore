package io.github.ayfri.kore.generation

import io.github.ayfri.kore.commands.function
import io.github.ayfri.kore.commands.say
import io.github.ayfri.kore.configuration
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.functions.function
import io.github.ayfri.kore.functions.tick
import io.github.ayfri.kore.generation.platform.commonUnzipToTempDir
import io.github.ayfri.kore.pack.formatRangeString
import io.github.ayfri.kore.pack.maxFormat
import io.github.ayfri.kore.pack.minFormat
import io.github.ayfri.kore.pack.pack
import io.github.ayfri.kore.path
import io.github.ayfri.kore.validation.PackValidationException
import io.github.ayfri.kore.validation.Severity
import io.github.ayfri.kore.validation.checks.MergedPackCheck
import io.github.ayfri.kore.validation.validation
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import kotlinx.io.files.Path
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class MergePacksTests : FunSpec({
	val root = Files.createTempDirectory("kore_merge_tests").toFile()
	afterSpec { root.deleteRecursively() }

	test("merging a zip pack copies its files and removes the extraction folder") {
		dataPack("zip_other") {
			path(File(root, "zip_other").absolutePath)
			function("x") { say("x") }
		}.generateZip()

		val tempDirectory = File(System.getProperty("java.io.tmpdir"))
		val extractedBefore = tempDirectory.list { _, name -> name.startsWith("kore_unzipped_datapack_zip_other") }.orEmpty().toSet()

		dataPack("zip_main") { path(File(root, "zip_main").absolutePath) }.generate {
			mergeWithPacks(Path(File(root, "zip_other/zip_other.zip").absolutePath))
		}

		File(root, "zip_main/zip_main/data/zip_other/function/x.mcfunction").readText() shouldBe "say x"
		tempDirectory.list { _, name -> name.startsWith("kore_unzipped_datapack_zip_other") }.orEmpty().toSet() shouldBe extractedBefore
	}

	test("merging keeps the tick functions of both packs") {
		val other = dataPack("tick_other") {
			path(File(root, "tick_other").absolutePath)
			tick("t_other") { say("o") }
		}

		dataPack("tick_main") {
			path(File(root, "tick_main").absolutePath)
			tick("t_main") { say("m") }
		}.generate { mergeWithPacks(other) }

		val tickTag = File(root, "tick_main/tick_main/data/minecraft/tags/function/tick.json").readText()
		tickTag shouldContain "tick_main:generated_scopes/t_main"
		tickTag shouldContain "tick_other:generated_scopes/t_other"
	}

	test("a merged pack counts as defined what it adds, the rest is still checked") {
		fun other() = dataPack("ref_other") { function("x", namespace = "ref_merged") { say("x") } }
		val tempDirectory = File(System.getProperty("java.io.tmpdir"))
		fun otherPackCopies() = tempDirectory.list { _, name -> name.startsWith("datapack_ref_other") }.orEmpty().toSet()
		val copiesBefore = otherPackCopies()

		dataPack("ref_merged") {
			path(File(root, "ref_merged").absolutePath)
			function("main") { function("x") }
		}.generate { mergeWithPacks(other()) }

		File(root, "ref_merged/ref_merged/data/ref_merged/function/main.mcfunction").readText() shouldBe "function ref_merged:x"

		shouldThrow<PackValidationException> {
			dataPack("ref_merged_missing") {
				path(File(root, "ref_merged_missing").absolutePath)
				configuration { validation { mode = Severity.ERROR } }
				function("main") { function("missing") }
			}.generate { mergeWithPacks(other()) }
		}.diagnostics.size shouldBe 1
		otherPackCopies() shouldBe copiesBefore

		shouldThrow<PackValidationException> {
			dataPack("ref_alone") {
				path(File(root, "ref_alone").absolutePath)
				configuration { validation { mode = Severity.ERROR } }
				function("main") { function("missing") }
			}.generate()
		}.diagnostics.size shouldBe 1
		File(root, "ref_alone/ref_alone").exists() shouldBe false
	}

	test("a merged pack failing its own generation leaves no copy behind and keeps its path") {
		val tempDirectory = File(System.getProperty("java.io.tmpdir"))
		fun brokenPackCopies() = tempDirectory.list { _, name -> name.startsWith("datapack_broken_other") }.orEmpty().toSet()
		val copiesBefore = brokenPackCopies()
		val broken = dataPack("broken_other") {
			path(File(root, "broken_other").absolutePath)
			configuration { validation { mode = Severity.ERROR } }
			function("main") { function("missing") }
		}

		shouldThrow<PackValidationException> {
			dataPack("broken_main") { path(File(root, "broken_main").absolutePath) }.generate { mergeWithPacks(broken) }
		}
		brokenPackCopies() shouldBe copiesBefore
		broken.path.toString() shouldBe File(root, "broken_other").absolutePath
	}

	test("a merged pack of other data formats is reported by the validation and skipped") {
		fun old() = dataPack("old_other") {
			pack {
				minFormat(48)
				maxFormat(57)
			}
			function("x") { say("x") }
		}
		val main = dataPack("old_main") {
			path(File(root, "old_main").absolutePath)
			configuration { validation { mode = Severity.ERROR } }
		}

		shouldThrow<PackValidationException> { main.generate { mergeWithPacks(old()) } }.diagnostics.map { it.toString() } shouldBe listOf(
			"[merged-pack] file pack.mcmeta: merges `old_other`, whose formats 48..57 don't overlap ${main.pack.formatRangeString()}, so it is skipped",
		)

		main.configuration.validation[MergedPackCheck] = Severity.WARNING
		main.generate { mergeWithPacks(old()) }
		File(root, "old_main/old_main/data/old_other").exists() shouldBe false
	}

	test("merging a pack that doesn't exist fails before anything is written") {
		shouldThrow<IllegalArgumentException> {
			dataPack("ref_gone") { path(File(root, "ref_gone").absolutePath) }.generate {
				mergeWithPacks = listOf(Path(File(root, "nothing").absolutePath))
			}
		}
		File(root, "ref_gone/ref_gone").exists() shouldBe false
	}

	test("zip entries escaping the extraction folder are rejected") {
		val zip = File(root, "evil.zip")
		ZipOutputStream(zip.outputStream()).use {
			it.putNextEntry(ZipEntry("../evil.txt"))
			it.write("evil".encodeToByteArray())
			it.closeEntry()
		}

		shouldThrow<IllegalArgumentException> { commonUnzipToTempDir(Path(zip.absolutePath)) }
		File(System.getProperty("java.io.tmpdir"), "evil.txt").exists() shouldBe false
	}
})
