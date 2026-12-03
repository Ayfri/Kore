package io.github.ayfri.kore.arguments

import io.github.ayfri.kore.arguments.components.item.damageType
import io.github.ayfri.kore.arguments.types.literals.self
import io.github.ayfri.kore.arguments.types.resources.item
import io.github.ayfri.kore.commands.execute.execute
import io.github.ayfri.kore.commands.say
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.exportAsStrings
import io.github.ayfri.kore.features.damagetypes.damageType
import io.github.ayfri.kore.features.damagetypes.types.Scaling
import io.github.ayfri.kore.features.predicates.predicate
import io.github.ayfri.kore.features.tags.functionTag
import io.github.ayfri.kore.functions.function
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

class BackslashIdTests : FunSpec({
	test("a resource named with a backslash is referenced by the id of the file it is written to") {
		val pack = dataPack("v") {
			val night = predicate("time\\night")
			val hooks = functionTag("game\\hooks")
			val sharp = damageType("hurt\\sharp", messageId = "sharp", scaling = Scaling.NEVER)

			night.asId() shouldBe "v:time/night"
			hooks.asId() shouldBe "#v:game/hooks"
			item("stick") { damageType(sharp) }.asString() shouldContain "\"v:hurt/sharp\""

			function("main") {
				execute {
					ifCondition(night)
					run { say("night") }
				}
			}
		}

		val files = pack.exportAsStrings()
		files.getValue("data/v/function/main.mcfunction") shouldBe "execute if predicate v:time/night run say night"
		("data/v/predicate/time/night.json" in files) shouldBe true
	}
})
