package io.github.ayfri.kore.generation.fabric

import io.github.ayfri.kore.generation.utils.ModContactSerializer
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable

@Serializable(with = FabricContact.Companion.ContactSerializer::class)
data class FabricContact(
	var email: String? = null,
	var irc: String? = null,
	var homepage: String? = null,
	var issues: String? = null,
	var sources: String? = null,
	var additional: Map<String, String> = emptyMap(),
) {
	companion object {
		data object ContactSerializer : KSerializer<FabricContact> by ModContactSerializer({
			listOf("email" to email, "irc" to irc, "homepage" to homepage, "issues" to issues, "sources" to sources) + additional.toList()
		})
	}
}
