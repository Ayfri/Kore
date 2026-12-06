package io.github.ayfri.kore.generation

import io.github.ayfri.kore.assertions.assertsIs
import io.github.ayfri.kore.generation.fabric.FabricContact
import io.github.ayfri.kore.generation.quilt.QuiltContact
import io.kotest.core.spec.style.FunSpec
import kotlinx.serialization.json.Json

class ModContactTests : FunSpec({
	test("a Fabric contact writes its set fields in order, irc second, then the additional entries") {
		val contact = FabricContact(email = "a@b.c", irc = "irc://x", sources = "https://git", additional = mapOf("discord" to "https://d"))
		Json.encodeToString(FabricContact.serializer(), contact) assertsIs
			"""{"email":"a@b.c","irc":"irc://x","sources":"https://git","discord":"https://d"}"""
	}

	test("a Quilt contact writes its set fields, then the additional entries") {
		val contact = QuiltContact(homepage = "https://h", issues = "https://i", additional = mapOf("wiki" to "https://w"))
		Json.encodeToString(QuiltContact.serializer(), contact) assertsIs """{"homepage":"https://h","issues":"https://i","wiki":"https://w"}"""
	}
})
