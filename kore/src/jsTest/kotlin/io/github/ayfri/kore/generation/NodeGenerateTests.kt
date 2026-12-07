package io.github.ayfri.kore.generation

import io.github.ayfri.kore.commands.say
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.functions.function
import io.github.ayfri.kore.generation.zip.parseLocalEntries
import io.github.ayfri.kore.path
import io.github.ayfri.kore.utils.TemporaryFiles
import io.github.ayfri.kore.utils.deleteRecursively
import io.github.ayfri.kore.utils.exists
import io.github.ayfri.kore.utils.readBytes
import io.github.ayfri.kore.utils.readText
import io.github.ayfri.kore.utils.resolveSafe
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.io.files.Path

// SystemFileSystem only works in the Node subtarget; the browser subtarget has no filesystem and throws at runtime.
private val isNodeJs: Boolean = js("typeof process !== 'undefined' && !!(process.versions && process.versions.node)") as Boolean

class NodeGenerateTests : FunSpec({
	val outDirs = mutableListOf<Path>()
	fun outDir(name: String) = TemporaryFiles.createTempDirectory(name).also(outDirs::add)
	afterSpec { outDirs.forEach { it.deleteRecursively() } }

	test("generate() writes real files through Node's fs module").config(enabled = isNodeJs) {
		val outDir = outDir("kore_node_generate_test")

		val dp = dataPack("node_generate_test") {
			path(outDir)
			function("hello") { say("Hello from Node!") }
		}
		dp.generate()

		val functionFile = outDir.resolveSafe("node_generate_test", "data", "node_generate_test", "function", "hello.mcfunction")
		functionFile.exists() shouldBe true
		functionFile.readText() shouldBe "say Hello from Node!"
	}

	test("generateZip() writes a real zip file through Node's fs module").config(enabled = isNodeJs) {
		val outDir = outDir("kore_node_generate_zip_test")

		val dp = dataPack("node_generate_zip_test") {
			path(outDir)
			function("hello") { say("Hello from a Node zip!") }
		}
		dp.generateZip()

		val zipFile = outDir.resolveSafe("node_generate_zip_test.zip")
		zipFile.exists() shouldBe true

		val entries = parseLocalEntries(zipFile.readBytes())
		entries.any { it.name == "data/node_generate_zip_test/function/hello.mcfunction" } shouldBe true
	}
})
