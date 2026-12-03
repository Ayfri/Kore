package io.github.ayfri.kore.validation.utils

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.generated.DEFAULT_PACK_FORMAT
import io.github.ayfri.kore.generation.dataRootOf
import io.github.ayfri.kore.generation.parsePackFilePath
import io.github.ayfri.kore.generation.relativeToDataRoot
import io.github.ayfri.kore.pack.minorOrNull
import io.github.ayfri.kore.validation.PackIndex
import io.github.ayfri.kore.validation.ResourceKinds
import io.github.ayfri.kore.validation.UnreadableResource
import io.github.ayfri.kore.validation.ValidatedAdvancement
import io.github.ayfri.kore.validation.ValidatedFunction
import io.github.ayfri.kore.validation.ValidatedFunctionTag
import io.github.ayfri.kore.validation.ValidatedResource
import io.github.ayfri.kore.validation.ValidatedTagEntry
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private val ignoreFile = Regex("""#\s*kore:ignore-file\s+(.+)""")
private val separator = Regex("""[\s,]+""")

internal const val PACK_MCMETA = "pack.mcmeta"

/** The data folders Java Edition 1.21 renamed, the old plural name by the current one: the game no longer reads the old ones. */
internal val legacyFolders = mapOf(
	ResourceKinds.ADVANCEMENT to "advancements",
	ResourceKinds.FUNCTION to "functions",
	ResourceKinds.FUNCTION_TAG to "tags/functions",
	ResourceKinds.ITEM_MODIFIER to "item_modifiers",
	ResourceKinds.LOOT_TABLE to "loot_tables",
	ResourceKinds.PREDICATE to "predicates",
	ResourceKinds.RECIPE to "recipes",
)

private val currentFolders = legacyFolders.entries.associate { (current, legacy) -> legacy to current }

/** The data folders the game reads no JSON from. */
private val foldersWithoutJson = setOf(ResourceKinds.FUNCTION, "structure")

@OptIn(ExperimentalSerializationApi::class)
private val lenientJson = Json {
	allowComments = true
	allowTrailingComma = true
}

/** Whether the validation reads the file at [path]: a function, a JSON resource or a `pack.mcmeta`. */
internal fun isValidatedFile(path: String) = path.endsWith(".mcfunction") || path.endsWith(".json") || path.substringAfterLast('/') == PACK_MCMETA

/**
 * Builds the [PackIndex] of a pack read from files, a pack built with Kore included: its files are the ones about to be written.
 *
 * [files] maps the path of each file from the root of the pack (`data/my_pack/function/main.mcfunction`) to its content, the pack
 * being allowed to sit in a folder (`repo-main/data/...`, see [dataRootOf]). The files are read as the targeted version loads
 * them: those of the overlays listed in `pack.mcmeta` for its data format replace the files of the pack at the same place. The
 * files it doesn't load, of other overlays or replaced, only count as defined, and their functions as creating objectives, teams
 * and bossbars: they may target another game version, so nothing is reported in them. When it can't be told whether an overlay is
 * loaded, neither its files nor those they would replace are read. Other files outside `data` (`assets`, unlisted folders) and files that are neither `.mcfunction` nor
 * `.json` are ignored, apart from the `pack.mcmeta`. Those of the [legacyFolders] define nothing, their
 * ids are only kept to explain a reference to them. A function whose first line is `# kore:ignore-file <id>...` silences those
 * checks for the whole file.
 *
 * [knownPacks] are the files of other packs, read like the unloaded ones: their ids count as defined and their functions as creating
 * objectives, teams and bossbars, nothing is reported in them.
 */
internal fun packIndexOfFiles(
	files: Map<String, String>,
	externalNamespaces: Set<String> = emptySet(),
	knownPacks: List<Map<String, String>> = emptyList(),
): PackIndex {
	val advancements = mutableListOf<ValidatedAdvancement>()
	val definedIds = linkedMapOf<String, MutableSet<String>>()
	val functions = mutableListOf<ValidatedFunction>()
	val functionTags = mutableListOf<ValidatedFunctionTag>()
	val legacyIds = mutableMapOf<String, MutableSet<String>>()
	val otherFunctions = mutableListOf<ValidatedFunction>()
	val otherIds = mutableMapOf<String, MutableSet<String>>()
	val resources = mutableListOf<ValidatedResource>()
	val unreadable = mutableListOf<UnreadableResource>()

	val normalized = files.mapKeys { it.key.replace('\\', '/').trimStart('/') }
	val shortestRoot = dataRootOf(normalized.keys)
	val parent = shortestRoot.substringBeforeLast('/', "")
	/* A pack whose `data` folders are all in overlays has one of them as the shortest folder holding `data`. */
	val isOverlayRoot = overlaysOf(normalized, parent).any { it.directory == shortestRoot.substringAfterLast('/') }
	val dataRoot = if (isOverlayRoot) parent else shortestRoot
	val overlays = overlaysOf(normalized, dataRoot)

	val packFiles = normalized.filterKeys { dataRoot.isEmpty() || it.startsWith("$dataRoot/") }.mapKeys { it.key.relativeToDataRoot(dataRoot) }
	val overrides = overriddenFiles(packFiles.keys, overlays)

	packFiles.forEach { (relativePath, content) ->
		val overlay = overlays.firstOrNull { relativePath.startsWith("${it.directory}/") }?.directory
		val innerPath = if (overlay == null) relativePath else relativePath.removePrefix("$overlay/")
		val file = parsePackFilePath(innerPath) ?: return@forEach
		val extension = file.extension
		val id = file.id
		val kind = file.folder

		/* A file of an overlay may target a version still reading these folders, so only the main pack is concerned. */
		val currentFolder = currentFolders[kind]
		if (overlay == null && currentFolder != null) {
			val expected = if (currentFolder == ResourceKinds.FUNCTION) ".mcfunction" else ".json"
			if (extension == expected) legacyIds.getOrPut(currentFolder, ::mutableSetOf) += id
			return@forEach
		}

		if (extension != ".json" && !(extension == ".mcfunction" && kind == ResourceKinds.FUNCTION)) return@forEach

		if (overlay == null) definedIds.getOrPut(kind, ::linkedSetOf) += id
		else otherIds.getOrPut(kind, ::mutableSetOf) += id

		/* The game reads the copy of the winning overlay, else the file of the pack itself. */
		val isRead = if (overlay == null) innerPath !in overrides else overrides[innerPath] == overlay && currentFolder == null
		if (!isRead) {
			if (extension == ".mcfunction") otherFunctions += ValidatedFunction(id, content.lines())
			return@forEach
		}

		if (extension == ".mcfunction") {
			val lines = content.lines()
			val suppressed = lines.firstOrNull()?.let { ignoreFile.matchEntire(it.trim()) }?.groupValues?.get(1)?.split(separator).orEmpty()
			functions += ValidatedFunction(id, lines, suppressed.toSet())
			return@forEach
		}

		if (kind in foldersWithoutJson) return@forEach
		val json = readJson(kind, id, content, unreadable) ?: return@forEach
		resources += ValidatedResource(id, json, kind)

		when (kind) {
			ResourceKinds.FUNCTION_TAG -> readOrReport(kind, id, unreadable) { functionTags += readFunctionTag(id, json) }
			ResourceKinds.ADVANCEMENT -> readOrReport(kind, id, unreadable) { advancements += readAdvancement(id, json) }
		}
	}

	knownPacks.map { packIndexOfFiles(it) }.forEach { known ->
		(known.definedIds.asSequence() + known.otherIds.asSequence()).forEach { (kind, ids) -> otherIds.getOrPut(kind, ::mutableSetOf) += ids }
		otherFunctions += known.functions + known.otherFunctions
	}

	return PackIndex(
		advancements = advancements,
		definedIds = definedIds,
		externalNamespaces = externalNamespaces,
		functions = functions,
		functionTags = functionTags,
		legacyIds = legacyIds,
		otherFunctions = otherFunctions,
		otherIds = otherIds,
		packMcMeta = packMcMetaOf(normalized, dataRoot),
		resources = resources,
		unreadableResources = unreadable,
	)
}

/**
 * A JSON file as read.
 *
 * @property json its tree, `null` when even a lenient parse fails
 * @property failure why it isn't strict JSON, `null` when it is
 */
internal class ParsedJson(val json: JsonElement?, val failure: String?)

/** Reads the JSON file [content], leniently when it isn't strict JSON: a trailing comma or a comment. */
internal fun parseJson(content: String): ParsedJson {
	/* The JSON reader of the game skips a byte order mark. */
	val text = content.removePrefix("﻿")
	val failure = try {
		return ParsedJson(Json.parseToJsonElement(text), null)
	} catch (exception: Exception) {
		exception.reason
	}

	return try {
		ParsedJson(lenientJson.parseToJsonElement(text), failure)
	} catch (_: Exception) {
		ParsedJson(null, failure)
	}
}

/** The tree of the JSON file [content], reporting it when it isn't strict JSON, `null` when a lenient parse fails too. */
private fun readJson(kind: String, id: String, content: String, unreadable: MutableList<UnreadableResource>): JsonElement? {
	val parsed = parseJson(content)
	parsed.failure?.let { unreadable += UnreadableResource(id, kind, it, isLenientJson = parsed.json != null) }
	return parsed.json
}

private val Exception.reason get() = message.orEmpty().lineSequence().first().ifEmpty { this::class.simpleName.orEmpty() }

/** The content of the `pack.mcmeta` of the [root] folder of [files]. */
private fun packMcMetaOf(files: Map<String, String>, root: String) = files[if (root.isEmpty()) PACK_MCMETA else "$root/$PACK_MCMETA"]

/** The overlays with a folder listed by the `pack.mcmeta` of the [root] folder of [files], none when it is missing or can't be read. */
private fun overlaysOf(files: Map<String, String>, root: String): List<Overlay> {
	val json = packMcMetaOf(files, root)?.let { parsePackMcMeta(it).json } as? JsonObject
	val entries = (json?.get("overlays") as? JsonObject)?.get("entries") as? JsonArray
	return entries.orEmpty().mapNotNull { entry -> (entry as? JsonObject)?.let(::Overlay)?.takeIf { it.directory != null } }
}

/**
 * The files of [paths] some of the [overlays] may replace, by path inside the overlay folder, with the folder the targeted version
 * reads them from, a later overlay winning over an earlier one. The folder is `null` when it can't be told whether it is loaded.
 */
private fun overriddenFiles(paths: Collection<String>, overlays: List<Overlay>): Map<String, String?> {
	val current = DataPack.DEFAULT_PACK_FORMAT.let { Format(it.major, it.minorOrNull() ?: 0) }

	return buildMap {
		overlays.forEach { overlay ->
			val isActive = overlay.isActive(current)
			if (isActive == false) return@forEach

			val prefix = "${overlay.directory}/"
			paths.forEach { if (it.startsWith(prefix)) put(it.removePrefix(prefix), overlay.directory.takeIf { isActive == true }) }
		}
	}
}

private inline fun readOrReport(kind: String, id: String, unreadable: MutableList<UnreadableResource>, read: () -> Unit) {
	try {
		read()
	} catch (exception: Exception) {
		unreadable += UnreadableResource(id, kind, exception.reason)
	}
}

private fun readFunctionTag(id: String, json: JsonElement): ValidatedFunctionTag {
	val values = json.jsonObject["values"]?.jsonArray.orEmpty()
	return ValidatedFunctionTag(id, values.map {
		when (it) {
			is JsonObject -> ValidatedTagEntry(it.getValue("id").jsonPrimitive.content, it["required"]?.jsonPrimitive?.boolean != false)
			else -> ValidatedTagEntry(it.jsonPrimitive.content)
		}
	})
}

private fun readAdvancement(id: String, json: JsonElement): ValidatedAdvancement {
	val root = json.jsonObject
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
