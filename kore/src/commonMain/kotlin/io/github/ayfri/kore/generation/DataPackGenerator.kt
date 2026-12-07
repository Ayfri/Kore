package io.github.ayfri.kore.generation

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.arguments.types.TaggedResourceLocationArgument
import io.github.ayfri.kore.features.tags.Tag
import io.github.ayfri.kore.generation.platform.*
import io.github.ayfri.kore.generation.zip.ZipWriter
import io.github.ayfri.kore.optimization.runOptimizationPasses
import io.github.ayfri.kore.pack.PackMCMeta
import io.github.ayfri.kore.packFiles
import io.github.ayfri.kore.utils.*
import io.github.ayfri.kore.utils.KoreLogger.info
import io.github.ayfri.kore.utils.KoreLogger.warn
import io.github.ayfri.kore.validation.runValidation
import kotlinx.io.files.Path

enum class DatapackGenerationMode {
	FOLDER,
	JAR,
	ZIP,
}

/**
 * Builds the on-disk (JVM/Node.js) or in-memory (browser) representation of a [DataPack]. Use
 * [DataPack.generate]/[DataPack.generateJar]/[DataPack.generateZip] (synchronous, JVM/Node.js) or
 * [DataPack.generateZipBytes] (suspend, works everywhere including the browser) rather than this class directly.
 */
class DataPackGenerator(
	val datapack: DataPack,
	val options: DataPackGenerationCommonOptions = DataPackGenerationOptions(),
	val mode: DatapackGenerationMode = DatapackGenerationMode.FOLDER,
) {
	private companion object {
		val tagsToMerge = setOf("minecraft/tags/function/load.json", "minecraft/tags/function/tick.json")
	}

	/** On the browser there is no real filesystem to resolve/create against, only the logical configured path. */
	/** Resolved once, [DataPack.cleanPath] hits the filesystem on each access and every written file needs it. */
	val dataPackPath: Path by lazy { if (platformRequiresSuspension) datapack.path else datapack.cleanPath }

	val outputPath: Path by lazy {
		val folderName = datapack.folderName ?: datapack.name
		when (mode) {
			DatapackGenerationMode.FOLDER -> dataPackPath.resolve(folderName)
			DatapackGenerationMode.JAR -> dataPackPath.resolve("$folderName.jar")
			DatapackGenerationMode.ZIP -> dataPackPath.resolve("$folderName.zip")
		}
	}

	val outputDataPath by lazy { outputPath.resolve("data") }

	private val archive: ZipWriter? = when (mode) {
		DatapackGenerationMode.JAR, DatapackGenerationMode.ZIP -> ZipWriter()
		DatapackGenerationMode.FOLDER -> null
	}
	private val writtenArchiveEntries = mutableSetOf<String>()
	private val createdDirectories = mutableSetOf<Path>()

	/**
	 * Generates the datapack. Returns the built archive bytes for [DatapackGenerationMode.JAR]/`.ZIP`
	 * (also written to [outputPath] as a side effect on JVM/Node.js), or `null` for [DatapackGenerationMode.FOLDER].
	 */
	suspend fun generate(): ByteArray? = try {
		generatePack()
	} finally {
		options.deleteTemporaryPaths()
	}

	private suspend fun generatePack(): ByteArray? {
		if (datapack.generated) {
			warn("Trying to generate the already generated datapack '${datapack.name}' in $dataPackPath.")
			return null
		}

		options.mergeWithPacks.forEach { require(platformExists(it)) { "The pack at '$it' does not exist." } }

		datapack.runOptimizationPasses()
		val packFiles = datapack.packFiles()
		datapack.runValidation(packFiles, options.mergeWithPacks)
		val files = packFiles.files

		init()
		writeFile("pack.mcmeta", files.getValue("pack.mcmeta"))

		datapack.iconPath?.let { path -> platformReadFile(path)?.let { writeFile("pack.png", it) } }

		files.forEach { (path, content) ->
			if (path == "pack.mcmeta" || options.mergeWithPacks.isNotEmpty() && path.removePrefix("data/") in tagsToMerge) return@forEach
			writeFile(path, content)
		}

		if (options.mergeWithPacks.isNotEmpty()) mergeWithOtherPacks()

		val bytes = archive?.toByteArray()
		if (bytes != null) {
			createParentDirectoriesOnce(outputPath)
			platformWriteFile(outputPath, bytes)
		}

		datapack.generated = true
		return bytes
	}

	private suspend fun mergeWithOtherPacks() {
		val mergeWithPacks = options.mergeWithPacks.sortedBy { it.name }
		info("Merging datapack with other packs: ${mergeWithPacks.joinToString(", ")}")

		val foundTags = tagsToMerge.associateWith { mutableListOf<Tag<TaggedResourceLocationArgument>>() }

		mergeWithPacks.forEach { otherPath ->
			var otherPackFile = otherPath
			if (otherPath.toString().endsWith(".zip")) {
				otherPackFile = platformUnzipToTempDir(otherPath).also { options.temporaryPaths += it }
				info("Unzipped pack '$otherPath' to: ${otherPackFile.absolute()}")
			}

			if (otherPackFile == dataPackPath) {
				info("Skipping merging with the current datapack.")
				return@forEach
			}

			val otherPackMCMetaFile = otherPackFile.resolve("pack.mcmeta")
			val otherPackMCMetaBytes = platformReadFile(otherPackMCMetaFile)
				?: error("The pack at '$otherPath' does not contain a pack.mcmeta file.")

			val otherPackMCMeta =
				datapack.jsonEncoder.decodeFromString<PackMCMeta>(otherPackMCMetaBytes.decodeToString())
			if (!datapack.isCompatibleWith(otherPackMCMeta)) return@forEach

			val otherDataDir = otherPackFile.resolve("data")
			if (!platformExists(otherDataDir)) {
				info("The pack at '$otherPath' does not contain a data directory, skipping merge.")
				return@forEach
			}

			copyDirectoryRecursively(otherDataDir, tagsToMerge, foundTags)
		}

		foundTags.forEach tags@{ (tagPath, tags) ->
			if (tags.isEmpty()) return@tags

			info("Merging tags of: $tagPath")

			val namespace = tagPath.substringBefore("/")
			val tagFilename = tagPath.substringAfterLast("/").removeSuffix(".json")
			val tagType = tagPath.substringAfter("/tags/").substringBefore("/")

			val targetTag =
				datapack.tags.find { it.namespace == namespace && it.fileName == tagFilename && it.type == tagType }

			val newTag = Tag<TaggedResourceLocationArgument>(fileName = tagFilename, type = tagType)
			newTag.namespace = namespace
			newTag.values = ((targetTag?.values ?: emptyList()) + tags.flatMap { it.values }).distinct()
			writeFile(tagPath, datapack.jsonEncoder.encodeToString(newTag), to = outputDataPath)
		}
	}

	private suspend fun copyDirectoryRecursively(
		otherDataDir: Path,
		tagsToMerge: Set<String>,
		foundTags: Map<String, MutableList<Tag<TaggedResourceLocationArgument>>>,
	) {
		platformWalk(otherDataDir).forEach { file ->
			val relativePath = file.relativeTo(otherDataDir).asInvariantPathSeparator

			if (relativePath in tagsToMerge) {
				val content = platformReadFile(file) ?: return@forEach
				val tag =
					datapack.jsonEncoder.decodeFromString<Tag<TaggedResourceLocationArgument>>(content.decodeToString())
				foundTags[relativePath]?.add(tag)
				return@forEach
			}

			val content = platformReadFile(file) ?: return@forEach
			writeFile(relativePath, content, to = outputDataPath)
		}
	}

	suspend fun init() {
		when (mode) {
			DatapackGenerationMode.FOLDER -> platformCreateDirectories(outputPath)

			DatapackGenerationMode.JAR -> {
				val options = options as? DataPackJarGenerationOptions ?: return
				options.providers.forEach { it.generateAdditionalFiles(this, options) }
			}

			DatapackGenerationMode.ZIP -> {}
		}
	}

	suspend fun writeFile(path: String, content: String, to: Path = outputPath) =
		writeFile(path, content.encodeToByteArray(), to)

	suspend fun writeFile(path: String, content: ByteArray, to: Path = outputPath) {
		val finalPath = to.resolve(path.normalizePath())

		when (mode) {
			DatapackGenerationMode.FOLDER -> {
				createParentDirectoriesOnce(finalPath)
				platformWriteFile(finalPath, content)
			}

			DatapackGenerationMode.JAR, DatapackGenerationMode.ZIP -> archive?.let {
				val entryPath = finalPath.archiveRelativePath()
				check(writtenArchiveEntries.add(entryPath)) {
					"Cannot write duplicate archive entry '$entryPath' while generating datapack '${datapack.name}'."
				}
				it.addEntry(entryPath, content)
			}
		}
	}

	/** Skipped on OPFS, whose writes create their parents: kotlinx-io's `Path.parent` needs Node's `path` module, which browsers lack. */
	private suspend fun createParentDirectoriesOnce(file: Path) {
		if (platformRequiresSuspension) return
		val directory = file.parent ?: return
		if (createdDirectories.add(directory)) platformCreateDirectories(directory)
	}

	private fun String.normalizePath() = replace("\\", "/")

	private fun Path.archiveRelativePath() = toString()
		.removePrefix(outputPath.toString())
		.replace("\\", "/")
		.removePrefix("/")
}
