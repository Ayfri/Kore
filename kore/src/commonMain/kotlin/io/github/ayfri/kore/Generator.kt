package io.github.ayfri.kore

import io.github.ayfri.kore.generation.fabric.conditions.FABRIC_LOAD_CONDITIONS_KEY
import io.github.ayfri.kore.generation.fabric.conditions.ResourceCondition
import io.github.ayfri.kore.utils.KoreLogger.warn
import io.github.ayfri.kore.utils.resolve
import kotlinx.io.files.Path
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
* Base class for all generators.
*
* A generator is a class that can generate a JSON file.
*
* @param resourceFolder the folder where the generated file is stored
*/
@Serializable
abstract class Generator(@Transient val resourceFolder: String = "") {
	@Transient
	var namespace: String? = null

	/**
	 * Fabric API resource conditions injected as a [FABRIC_LOAD_CONDITIONS_KEY] array at the JSON root during
	 * generation. Set via [io.github.ayfri.kore.generation.fabric.conditions.fabricLoadConditions].
	 */
	@Transient
	var fabricLoadConditions: List<ResourceCondition> = emptyList()

	/** The ids of the checks silenced for this resource, set via [io.github.ayfri.kore.validation.suppress]. Never written in the pack. */
	@Transient
	internal val suppressedChecks = mutableSetOf<String>()

	abstract var fileName: String

	/** Generates the JSON content for the generator. */
	abstract fun generateJson(dataPack: DataPack): String

	/** Generates the JSON content as a [JsonElement], parsed from [generateJson] unless a generator builds it directly. */
	open fun generateJsonElement(dataPack: DataPack): JsonElement = dataPack.jsonEncoder.parseToJsonElement(generateJson(dataPack))

	/**
	 * Generates the JSON content, wrapping it with the Fabric [FABRIC_LOAD_CONDITIONS_KEY] array when [loadConditions]
	 * is set. Conditions are only applied when the generated JSON root is an object; resources with another root (a
	 * constant context provider file, written as a bare number) emit a warning and are left untouched.
	 */
	fun generateJsonWithLoadConditions(dataPack: DataPack): String {
		if (fabricLoadConditions.isEmpty()) return generateJson(dataPack)

		val element = generateJsonElement(dataPack)
		if (element !is JsonObject) {
			warn(
				"Cannot attach Fabric load conditions to '${namespace ?: dataPack.name}:$fileName' ($resourceFolder): " +
					"its JSON root is not an object, so conditions are ignored."
			)
			return dataPack.jsonEncoder.encodeToString(JsonElement.serializer(), element)
		}

		val conditions =
			dataPack.jsonEncoder.encodeToJsonElement(ListSerializer(ResourceCondition.serializer()), fabricLoadConditions)
		val merged = JsonObject(mapOf(FABRIC_LOAD_CONDITIONS_KEY to conditions) + element)
		return dataPack.jsonEncoder.encodeToString(JsonObject.serializer(), merged)
	}

	/** Returns the final path of the generated file, relative to the datapack output directory. */
	fun getFinalPath(dataPack: DataPack): Path {
		val dataFolder = dataPack.cleanPath.resolve(dataPack.folderName ?: dataPack.name, "data")
		val namespace = namespace ?: dataPack.name
		return getPathFromDataDir(dataFolder, namespace)
	}

	/** Returns the path of the generated file, relative to the datapack output directory, is open because some generators have a different path. */
	open fun getPathFromDataDir(dir: Path, namespace: String): Path = dir.resolve(namespace, resourceFolder, "$fileName.json")
}

/** Adds [generator] to [generators] and returns its id, read after the block ran so a renamed file or namespace gives the final id. */
internal inline fun <G : Generator, A> DataPack.register(
	generators: MutableList<in G>,
	generator: G,
	argument: (name: String, namespace: String) -> A,
): A {
	generators += generator
	return argument(generator.fileName, generator.namespace ?: name)
}
