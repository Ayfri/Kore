package io.github.ayfri.kore.generation

import io.github.ayfri.kore.generation.platform.platformExists
import io.github.ayfri.kore.generation.platform.platformReadFile
import io.github.ayfri.kore.generation.platform.platformWalk
import io.github.ayfri.kore.generation.platform.runSuspendBlocking
import io.github.ayfri.kore.generation.zip.readZipFiles
import io.github.ayfri.kore.utils.absolute
import io.github.ayfri.kore.utils.asInvariantPathSeparator
import kotlinx.io.files.FileNotFoundException
import kotlinx.io.files.Path

private val dataFilePattern = Regex("""^(?:(.*?)/)??data/[^/]+/.+""")

/**
 * Reads the files of the pack at [path], a folder or a `.zip`, as path from the root of the pack (forward slashes) to UTF-8 text
 * content, skipping the paths [accepts] refuses. A zip is read in memory, nothing is extracted. Synchronous, so only where
 * there is a real filesystem: JVM and Node.js. In the browser, read the bytes of a zip with [readZipFiles].
 * ```
 * readPackFiles(Path("my_pack.zip")) // {"pack.mcmeta": "...", "data/my_pack/function/main.mcfunction": "say hi"}
 * ```
 *
 * @throws FileNotFoundException when nothing exists at [path]
 */
fun readPackFiles(path: Path, accepts: (String) -> Boolean = { true }): Map<String, String> = runSuspendBlocking {
	if (!platformExists(path)) throw FileNotFoundException("The pack at '$path' does not exist.")

	val zip = if (path.toString().endsWith(".zip")) platformReadFile(path) else null
	if (zip != null) return@runSuspendBlocking readZipFiles(zip, accepts)

	val root = path.absolute()
	val prefix = "${root.asInvariantPathSeparator.trimEnd('/')}/"
	buildMap {
		platformWalk(root).forEach { file ->
			val relative = file.asInvariantPathSeparator.removePrefix(prefix)
			if (accepts(relative)) platformReadFile(file)?.let { put(relative, it.decodeToString()) }
		}
	}
}

/**
 * The folder holding `data` among [paths] (path to files, forward slashes): empty for a pack at the root, `repo-main` for an archive
 * like `repo-main/data/ns/...` of a pack nested in a folder. The shortest one wins, so an overlay folder (`overlay_1/data/...`) next to the
 * real `data` is never taken for the root.
 */
fun dataRootOf(paths: Iterable<String>): String {
	var root: String? = null

	for (path in paths) {
		val candidate = dataFilePattern.matchEntire(path)?.groupValues?.get(1) ?: continue
		if (root == null || candidate.length < root.length) root = candidate
		if (candidate.isEmpty()) break
	}

	return root.orEmpty()
}

/** This path without the [dataRoot] folder given by [dataRootOf], so `repo-main/data/ns/x.json` becomes `data/ns/x.json`. */
fun String.relativeToDataRoot(dataRoot: String) = if (dataRoot.isEmpty()) this else removePrefix("$dataRoot/")

/**
 * A resource file of a pack, `data/<namespace>/<folder>/<name><extension>`.
 *
 * @property extension the extension with its dot, `.json` or `.mcfunction`, empty when the file has none
 * @property folder the data folder of the resource, nested for `worldgen/biome` and `tags/block`, `tags/worldgen/biome`
 * @property name the path of the resource in its folder, without the extension
 * @property namespace the namespace of the resource
 */
data class PackFilePath(val extension: String, val folder: String, val name: String, val namespace: String) {
	/** The namespaced id of the resource, `my_pack:chests/a` for `data/my_pack/loot_table/chests/a.json`. */
	val id get() = "$namespace:$name"
}

/**
 * Parses a path from the root of the data folder (`data/<namespace>/...`, see [relativeToDataRoot]) into its parts. The folder is
 * one segment (`function`), two for `worldgen/<registry>` and `tags/<registry>`, three for `tags/worldgen/<registry>`.
 * Returns `null` for a path outside `data` or without a file name below its folder.
 * ```
 * parsePackFilePath("data/v/tags/worldgen/biome/d.json") // PackFilePath(".json", "tags/worldgen/biome", "d", "v")
 * ```
 */
fun parsePackFilePath(path: String): PackFilePath? {
	val segments = path.split('/')
	if (segments.size < 4 || segments[0] != "data") return null

	val resource = segments.drop(2)
	val depth = when {
		resource[0] == "worldgen" -> 2
		resource[0] == "tags" && resource[1] == "worldgen" -> 3
		resource[0] == "tags" -> 2
		else -> 1
	}
	if (resource.size <= depth) return null

	val file = resource.last()
	val extension = file.substring(file.lastIndexOf('.').takeIf { it >= 0 } ?: file.length)
	val name = (resource.drop(depth).dropLast(1) + file.removeSuffix(extension)).joinToString("/")
	return PackFilePath(extension, resource.take(depth).joinToString("/"), name, segments[1]).takeIf { name.isNotEmpty() && !name.endsWith("/") }
}
