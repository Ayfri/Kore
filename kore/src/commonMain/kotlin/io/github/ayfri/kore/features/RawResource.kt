package io.github.ayfri.kore.features

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.Generator
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/**
 * A resource written from the JSON given as is, for a shape no Kore builder covers yet. Only the game checks its content.
 *
 * @property json The content of the file, re-encoded with the JSON style of the pack (`pretty()` or not).
 */
class RawResource(resourceFolder: String, override var fileName: String, val json: JsonElement) : Generator(resourceFolder) {
	override fun generateJson(dataPack: DataPack) = dataPack.jsonEncoder.encodeToString(JsonElement.serializer(), json)

	override fun generateJsonElement(dataPack: DataPack) = json
}

/**
 * Writes [json] to `data/<namespace>/<folder>/<fileName>.json`, for a resource Kore has no builder for or a field a
 * builder can't express. Malformed JSON throws here, at build time. A [Generator] subclass registered with
 * [DataPack.addGenerator] is checked by the compiler and should be preferred whenever the shape is known.
 *
 * ```
 * rawResource("enchantment", "swift") {
 *     """{"description": "Swift", "effects": {...}}"""
 * }
 * ```
 */
fun DataPack.rawResource(folder: String, fileName: String, namespace: String = name, json: () -> String) =
	rawResource(folder, fileName, namespace, Json.parseToJsonElement(json()))

/** Writes the [json] tree to `data/<namespace>/<folder>/<fileName>.json`, see [rawResource]. */
fun DataPack.rawResource(folder: String, fileName: String, namespace: String = name, json: JsonElement) =
	addGenerator(RawResource(folder, fileName, json).also { it.namespace = namespace })
