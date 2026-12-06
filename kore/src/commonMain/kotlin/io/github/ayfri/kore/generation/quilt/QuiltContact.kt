package io.github.ayfri.kore.generation.quilt

import io.github.ayfri.kore.generation.utils.ModContactSerializer
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable

@Serializable(with = QuiltContact.Companion.ContactSerializer::class)
data class QuiltContact(
	var email: String? = null,
	var homepage: String? = null,
	var issues: String? = null,
	var sources: String? = null,
	var additional: Map<String, String> = emptyMap(),
) {
	companion object {
		data object ContactSerializer : KSerializer<QuiltContact> by ModContactSerializer({
			listOf("email" to email, "homepage" to homepage, "issues" to issues, "sources" to sources) + additional.toList()
		})
	}
}
