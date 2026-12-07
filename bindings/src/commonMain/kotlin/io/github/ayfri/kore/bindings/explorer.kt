package io.github.ayfri.kore.bindings

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.arguments.chatcomponents.ChatComponents
import io.github.ayfri.kore.arguments.chatcomponents.textComponent
import io.github.ayfri.kore.generated.DEFAULT_PACK_FORMAT
import io.github.ayfri.kore.generation.dataRootOf
import io.github.ayfri.kore.generation.parsePackFilePath
import io.github.ayfri.kore.generation.relativeToDataRoot
import io.github.ayfri.kore.pack.*
import io.github.ayfri.kore.utils.KoreLogger.info
import io.github.ayfri.kore.utils.KoreLogger.warn
import kotlinx.io.files.Path
import kotlinx.serialization.json.*

// Debug configuration for verbose logging
internal var debugEnabled = false

private val jsonDecoder = Json { ignoreUnknownKeys = true }
private val macroPattern = Regex("""\$\(([^)]+)\)""")

/**
 * Explores an already in-memory datapack (e.g. an uploaded/downloaded zip decoded via [readZipDatapack])
 * and builds its [Datapack] model - functions, resources, and pack metadata.
 */
fun explore(datapack: InMemoryDatapack, displayName: String, displayPath: Path): Datapack {
	val tree = datapack.files.keys.toList()

	/* The data directory root may be nested like datapack_name/datapack_name/data/... */
	val dataRoot = dataRootOf(tree)

	val dataDir = if (dataRoot.isEmpty()) "data/" else "$dataRoot/data/"
	val dataFiles = tree.filter { it.length > dataDir.length && it.startsWith(dataDir) }
		// Filter out nested datapacks (e.g., data/minecraft/datapacks/trade_rebalance/...)
		// This is a special case in vanilla Minecraft datapacks
		.filter { !it.contains("/datapacks/") }

	if (debugEnabled) {
		info("[DEBUG] Data files found: ${dataFiles.size}")
	}

	val functions = dataFiles.filter { it.endsWith(".mcfunction") && "/function/" in it }.mapNotNull { exploreFunction(datapack, dataRoot, it) }

	// Auto-discover resource types by looking for directories like data/<namespace>/<type>/
	val discoveredTypes = discoverResourceTypes(dataFiles, dataRoot)
	// Filter to only valid resource types that have corresponding Kore Arguments
	val resourceTypes = discoveredTypes.filter { isValidResourceType(it) }

	if (debugEnabled && discoveredTypes.isNotEmpty()) {
		info("[DEBUG] Discovered resource types: ${
			discoveredTypes.joinToString(" | ") { type ->
				"$type ${exploreResources(dataFiles, dataRoot, type).size}"
			}
		}")
	}

	// Explore all discovered and valid resource types
	val resources = resourceTypes.associateWith { resourceType ->
		exploreResources(dataFiles, dataRoot, resourceType)
	}.filterValues { it.isNotEmpty() }

	// Parse pack.mcmeta - find the one at the root, not in subdirectories
	val packInfo = try {
		val rootPackMcMetaPattern = if (dataRoot.isEmpty()) {
			Regex("^pack\\.mcmeta$")
		} else {
			Regex("^${Regex.escape(dataRoot)}/pack\\.mcmeta$")
		}

		val packMcMetaPath = tree.firstOrNull { it.matches(rootPackMcMetaPattern) }

		if (packMcMetaPath != null) {
			val parsedPack = parsePackMcMeta(datapack, packMcMetaPath)

			if (parsedPack != null) {
				checkPackCompatibility(parsedPack)
			}

			parsedPack
		} else {
			warn("pack.mcmeta not found at root")
			null
		}
	} catch (e: Exception) {
		warn("Could not parse pack.mcmeta: ${e.message}")
		null
	}

	return Datapack(displayName, displayPath, functions = functions, resources = resources, pack = packInfo)
}

fun discoverResourceTypes(dataFiles: List<String>, dataRootString: String) = dataFiles
	.mapNotNull { parsePackFilePath(it.relativeToDataRoot(dataRootString)) }
	.filter { it.extension == ".json" && it.folder.substringBefore('/') !in setOf("function", "structures") }
	.map { it.folder }
	.distinct()
	.sorted()

fun exploreFunction(datapack: InMemoryDatapack, dataRootString: String, functionFile: String): Function? {
	val content = datapack.files[functionFile] ?: return null

	val function = parsePackFilePath(functionFile.relativeToDataRoot(dataRootString))?.takeIf { it.folder == "function" && it.extension == ".mcfunction" } ?: run {
		warn("Function file $functionFile doesn't match the expected `data/<namespace>/function/<path>.mcfunction` pattern - skipping")
		return null
	}

	/** A macro line starts with `$` once trimmed, as the game trims every line, its arguments are the `$(name)` patterns it contains. */
	val macroArguments = content.lines()
		.filter { it.trimStart().startsWith("$") }
		.flatMap { line -> macroPattern.findAll(line).map { it.groupValues[1] } }
		.distinct()

	return Function(function.id, macroArguments)
}

fun exploreResources(dataFiles: List<String>, dataRootString: String, resourceType: String) = dataFiles.mapNotNull {
	parsePackFilePath(it.relativeToDataRoot(dataRootString))
		?.takeIf { file -> file.extension == ".json" && file.folder == resourceType }
		?.let { file -> Resource(file.id, resourceType) }
}

fun parsePackMcMeta(datapack: InMemoryDatapack, packMcMetaFile: String): PackMCMeta? = try {
	val content = datapack.files[packMcMetaFile] ?: return null
	val json = jsonDecoder.parseToJsonElement(content).jsonObject
	val packObj = json["pack"]?.jsonObject ?: return null

	val description = packObj["description"]?.let {
		jsonDecoder.decodeFromJsonElement(ChatComponents.serializer(), it)
	} ?: textComponent("Imported datapack")

	val minFormat = packObj["min_format"]?.let { jsonDecoder.decodeFromJsonElement<PackFormat>(it) } ?: return null
	val maxFormat = packObj["max_format"]?.let { jsonDecoder.decodeFromJsonElement<PackFormat>(it) } ?: return null
	val packFormat = packObj["pack_format"]?.let { jsonDecoder.decodeFromJsonElement<PackFormat>(it) }
	val supportedFormats = packObj["supported_formats"]?.let { jsonDecoder.decodeFromJsonElement<SupportedFormats>(it) }

	val overlays = json["overlays"]?.jsonObject?.let { overlaysObj ->
		val entries = overlaysObj["entries"]?.jsonArray?.mapNotNull { entry ->
			val entryObj = entry.jsonObject
			val directory = entryObj["directory"]?.jsonPrimitive?.content ?: return@mapNotNull null
			val entryMin =
				entryObj["min_format"]?.let { jsonDecoder.decodeFromJsonElement<PackFormat>(it) } ?: return@mapNotNull null
			val entryMax =
				entryObj["max_format"]?.let { jsonDecoder.decodeFromJsonElement<PackFormat>(it) } ?: return@mapNotNull null
			val entryFormats = entryObj["formats"]?.let { jsonDecoder.decodeFromJsonElement<SupportedFormats>(it) }
			PackOverlayEntry(directory, entryMin, entryMax, entryFormats)
		} ?: emptyList()
		entries.takeIf { it.isNotEmpty() }?.let { PackOverlays(it) }
	}

	val pack = PackSection(description, minFormat, maxFormat, packFormat, supportedFormats)
	PackMCMeta(pack, overlays)
} catch (e: Exception) {
	warn("Error parsing pack.mcmeta")
	null
}

/**
 * Checks if the imported datapack is compatible with the current project's pack format.
 * Uses the same logic as DataPack.isCompatibleWith().
 */
fun checkPackCompatibility(importedPack: PackMCMeta): Boolean {
	val currentPack = PackSection(
		description = textComponent("Current pack"),
		minFormat = DataPack.DEFAULT_PACK_FORMAT,
		maxFormat = DataPack.DEFAULT_PACK_FORMAT,
	)

	if (importedPack.pack.isCompatibleWith(currentPack)) return true

	val packFormatPrint =
		"Format range: current: ${currentPack.minFormat.asFormatString()}..${currentPack.maxFormat.asFormatString()} imported: ${importedPack.pack.minFormat.asFormatString()}..${importedPack.pack.maxFormat.asFormatString()}."
	warn("The pack format range of the imported datapack is different from the current one. This may cause issues.")
	warn(packFormatPrint)
	return false
}
