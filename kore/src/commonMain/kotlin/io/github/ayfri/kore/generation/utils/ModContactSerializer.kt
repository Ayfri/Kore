package io.github.ayfri.kore.generation.utils

import kotlinx.serialization.KSerializer
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Writes a Fabric or Quilt contact as one flat JSON object: the non-null [fields] in order, the free-form entries last. */
internal class ModContactSerializer<T>(private val fields: T.() -> List<Pair<String, String?>>) : KSerializer<T> {
	override val descriptor = JsonObject.serializer().descriptor

	override fun deserialize(decoder: Decoder): T = error("Contact cannot be deserialized")

	override fun serialize(encoder: Encoder, value: T) {
		if (encoder !is JsonEncoder) error("Contact can only be serialized as Json")
		encoder.encodeJsonElement(buildJsonObject {
			value.fields().forEach { (key, field) -> field?.let { put(key, it) } }
		})
	}
}
