package io.github.ayfri.kore.features

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.Generator
import io.github.ayfri.kore.assertions.assertsIs
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.exportAsStrings
import io.github.ayfri.kore.utils.pretty
import io.kotest.assertions.throwables.shouldThrowAny
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.maps.shouldContainKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

@Serializable
private data class Battery(@Transient override var fileName: String = "", val capacity: Int) : Generator("battery") {
	override fun generateJson(dataPack: DataPack) = dataPack.jsonEncoder.encodeToString(serializer(), this)
}

class RawResourceTests : FunSpec({
	test("raw resource") {
		dataPack("raw_resource") {
			pretty()

			rawResource("enchantment", "swift", "ra") {
				"""{"description":"Swift","max_level":3}"""
			}

			customGenerators.last() assertsIs """
				{
					"description": "Swift",
					"max_level": 3
				}
			""".trimIndent()

			rawResource("my_folder", "tree", json = buildJsonObject { put("power", JsonPrimitive(1.5)) })

			customGenerators.last() assertsIs """
				{
					"power": 1.5
				}
			""".trimIndent()

			exportAsStrings().apply {
				shouldContainKey("data/ra/enchantment/swift.json")
				shouldContainKey("data/raw_resource/my_folder/tree.json")
			}

			shouldThrowAny { rawResource("enchantment", "broken") { "{" } }
		}
	}

	test("custom generator") {
		dataPack("custom_generator") {
			pretty()

			addGenerator(Battery("small", 100))

			customGenerators.last() assertsIs """
				{
					"capacity": 100
				}
			""".trimIndent()

			exportAsStrings() shouldContainKey "data/custom_generator/battery/small.json"
		}
	}
})
