package io.github.ayfri.kore.functions

import io.github.ayfri.kore.arguments.types.resources.tagged.FunctionTagArgument
import io.github.ayfri.kore.dataPack
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class FunctionTagTests : FunSpec({
	test("setTag adds the directory of the function to its tag entry") {
		val pack = dataPack("v") {
			function("f", directory = "dir/sub") {
				setTag("hooks")
				setTag(FunctionTagArgument("other", "lib"), entryNamespace = "alias")
			}
			function("g", directory = "back\\slash") { setTag("hooks") }
		}

		pack.tags.associate { tag -> "${tag.namespace}:${tag.fileName}" to tag.values.map { it.name } } shouldBe mapOf(
			"v:hooks" to listOf("v:dir/sub/f", "v:back/slash/g"),
			"lib:other" to listOf("alias:dir/sub/f"),
		)
	}
})
