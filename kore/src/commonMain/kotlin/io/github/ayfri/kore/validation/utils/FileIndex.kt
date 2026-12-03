package io.github.ayfri.kore.validation.utils

import io.github.ayfri.kore.generation.dataRootOf
import io.github.ayfri.kore.generation.parsePackFilePath
import io.github.ayfri.kore.generation.relativeToDataRoot
import io.github.ayfri.kore.validation.PackIndex
import io.github.ayfri.kore.validation.ResourceKinds
import io.github.ayfri.kore.validation.UnreadableResource
import io.github.ayfri.kore.validation.ValidatedAdvancement
import io.github.ayfri.kore.validation.ValidatedFunction
import io.github.ayfri.kore.validation.ValidatedFunctionTag
import io.github.ayfri.kore.validation.ValidatedTagEntry
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private val ignoreFile = Regex("""#\s*kore:ignore-file\s+(.+)""")
private val separator = Regex("""[\s,]+""")

private const val PACK_MCMETA = "pack.mcmeta"

/** Whether the validation reads the file at [path]: a function, a JSON resource, or a `pack.mcmeta` for the overlays it lists. */
internal fun isValidatedFile(path: String) = path.endsWith(".mcfunction") || path.endsWith(".json") || path.substringAfterLast('/') == PACK_MCMETA

/**
 * Builds the [PackIndex] of a pack read from files, the same index [toPackIndex] builds from the model.
 *
 * [files] maps the path of each file from the root of the pack (`data/my_pack/function/main.mcfunction`) to its content, the pack
 * being allowed to sit in a folder (`repo-main/data/...`, see [dataRootOf]). The resources of the overlays listed in `pack.mcmeta`
 * only count as defined: they may target another game version, so no check reads them. Other files outside `data` (`assets`, unlisted
 * folders) and files that are neither `.mcfunction` nor `.json` are ignored. A function whose first line is
 * `# kore:ignore-file <id>...` silences those checks for the whole file.
 */
internal fun packIndexOfFiles(files: Map<String, String>, isComplete: Boolean, externalNamespaces: Set<String>): PackIndex {
	val advancements = mutableListOf<ValidatedAdvancement>()
	val definedIds = linkedMapOf<String, MutableSet<String>>()
	val functions = mutableListOf<ValidatedFunction>()
	val functionTags = mutableListOf<ValidatedFunctionTag>()
	val overlayIds = mutableMapOf<String, MutableSet<String>>()
	val unreadable = mutableListOf<UnreadableResource>()

	val normalized = files.mapKeys { it.key.replace('\\', '/').trimStart('/') }
	val shortestRoot = dataRootOf(normalized.keys)
	val parent = shortestRoot.substringBeforeLast('/', "")
	/* A pack whose `data` folders are all in overlays has one of them as the shortest folder holding `data`. */
	val dataRoot = if (shortestRoot.substringAfterLast('/') in overlaysOf(normalized, parent)) parent else shortestRoot
	val overlays = overlaysOf(normalized, dataRoot)

	normalized.forEach { (path, content) ->
		if (dataRoot.isNotEmpty() && !path.startsWith("$dataRoot/")) return@forEach

		val relativePath = path.relativeToDataRoot(dataRoot)
		val overlay = overlays.firstOrNull { relativePath.startsWith("$it/") }
		val file = parsePackFilePath(if (overlay == null) relativePath else relativePath.removePrefix("$overlay/")) ?: return@forEach
		val extension = file.extension
		val id = file.id
		val kind = file.folder
		if (extension != ".json" && !(extension == ".mcfunction" && kind == ResourceKinds.FUNCTION)) return@forEach

		if (overlay != null) {
			overlayIds.getOrPut(kind, ::mutableSetOf) += id
			return@forEach
		}

		definedIds.getOrPut(kind, ::linkedSetOf) += id

		when {
			extension == ".mcfunction" -> {
				val lines = content.lines()
				val suppressed = lines.firstOrNull()?.let { ignoreFile.matchEntire(it.trim()) }?.groupValues?.get(1)?.split(separator).orEmpty()
				functions += ValidatedFunction(id, lines, suppressed.toSet())
			}

			kind == ResourceKinds.FUNCTION_TAG -> readOrReport(kind, id, unreadable) { functionTags += readFunctionTag(id, content) }
			kind == ResourceKinds.ADVANCEMENT -> readOrReport(kind, id, unreadable) { advancements += readAdvancement(id, content) }
		}
	}

	return PackIndex(
		advancements = advancements,
		definedIds = definedIds,
		externalNamespaces = externalNamespaces,
		functions = functions,
		functionTags = functionTags,
		isComplete = isComplete,
		overlayIds = overlayIds,
		unreadableResources = unreadable,
	)
}

/** The overlay folders listed by the `pack.mcmeta` of the [root] folder of [files], none when it is missing or can't be read. */
private fun overlaysOf(files: Map<String, String>, root: String) = try {
	files[if (root.isEmpty()) PACK_MCMETA else "$root/$PACK_MCMETA"]
		?.let { Json.parseToJsonElement(it).jsonObject["overlays"]?.jsonObject?.get("entries")?.jsonArray }
		?.map { it.jsonObject.getValue("directory").jsonPrimitive.content }
		.orEmpty()
} catch (_: Exception) {
	emptyList()
}

private inline fun readOrReport(kind: String, id: String, unreadable: MutableList<UnreadableResource>, read: () -> Unit) {
	try {
		read()
	} catch (exception: Exception) {
		unreadable += UnreadableResource(id, kind, exception.message.orEmpty().lineSequence().first().ifEmpty { exception::class.simpleName.orEmpty() })
	}
}

private fun readFunctionTag(id: String, content: String): ValidatedFunctionTag {
	val values = Json.parseToJsonElement(content).jsonObject["values"]?.jsonArray.orEmpty()
	return ValidatedFunctionTag(id, values.map {
		when (it) {
			is JsonObject -> ValidatedTagEntry(it.getValue("id").jsonPrimitive.content, it["required"]?.jsonPrimitive?.boolean != false)
			else -> ValidatedTagEntry(it.jsonPrimitive.content)
		}
	})
}

private fun readAdvancement(id: String, content: String): ValidatedAdvancement {
	val root = Json.parseToJsonElement(content).jsonObject
	val rewards = root["rewards"]?.jsonObject
	val loot = when (val value = rewards?.get("loot")) {
		null -> emptyList()
		is JsonArray -> value
		else -> listOf(value)
	}.filterIsInstance<JsonPrimitive>().map { it.content }

	return ValidatedAdvancement(
		id = id,
		parent = root["parent"]?.jsonPrimitive?.content,
		rewardFunction = rewards?.get("function")?.jsonPrimitive?.content,
		rewardLoot = loot,
		rewardRecipes = rewards?.get("recipes")?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty(),
	)
}
