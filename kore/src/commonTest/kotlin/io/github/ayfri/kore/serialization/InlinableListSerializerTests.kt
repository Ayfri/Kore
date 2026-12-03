package io.github.ayfri.kore.serialization

import io.github.ayfri.kore.arguments.types.ItemOrTagArgument
import io.github.ayfri.kore.assertions.assertsIs
import io.github.ayfri.kore.generated.Items
import io.github.ayfri.kore.generated.Tags
import io.github.ayfri.kore.serializers.InlinableListSerializer
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.string.shouldContain
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

class InlinableListSerializerTests : FunSpec({
	val serializer = InlinableListSerializer(serializer<ItemOrTagArgument>())

	test("a tag alone is written bare and a list of ids stays a list") {
		Json.encodeToString(serializer, listOf(Tags.Item.ARROWS)) assertsIs "\"#minecraft:arrows\""
		Json.encodeToString(serializer, listOf(Items.APPLE, Items.CARROT)) assertsIs "[\"minecraft:apple\",\"minecraft:carrot\"]"
	}

	test("a tag next to other entries is refused") {
		shouldThrow<IllegalArgumentException> {
			Json.encodeToString(serializer, listOf(Tags.Item.ARROWS, Items.APPLE))
		}.message shouldContain "#minecraft:arrows"
	}
})
