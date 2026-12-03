package io.github.ayfri.kore.bindings

import io.github.ayfri.kore.generation.readPackFiles
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import java.io.File

private fun Path.isZipFormat() = SystemFileSystem.metadataOrNull(this)?.isDirectory != true && File(toString()).extension == "zip"

/**
 * Resolves a local path (zip file or directory, with fallbacks for a `.zip` reference
 * whose actual data lives in a sibling directory) and explores it.
 */
fun explore(inputPath: String): Datapack {
	val input = Path(inputPath)
	var path = input
	val displayName = File(input.toString()).name

	// Fallbacks when a .zip path is provided but the file does not exist
	if (input.isZipFormat() && !SystemFileSystem.exists(path)) {
		val baseName = displayName.removeSuffix(".zip")
		val parent = input.parent
		// 1) Try <dir>/<base>/<base>.zip
		val nestedZip = parent?.let { Path(Path(it, baseName), "$baseName.zip") }
		if (nestedZip != null && SystemFileSystem.exists(nestedZip)) {
			path = nestedZip
		} else {
			// 2) Try sibling directory with same base name (possibly nested)
			val candidateDir = parent?.let { Path(it, baseName) }
			if (candidateDir != null && SystemFileSystem.metadataOrNull(candidateDir)?.isDirectory == true) {
				var chosen = candidateDir
				val nested = Path(candidateDir, baseName)
				if (SystemFileSystem.metadataOrNull(nested)?.isDirectory == true) chosen = nested
				path = chosen
			}
		}
	}

	return explore(InMemoryDatapack(readPackFiles(path)), displayName, path)
}
