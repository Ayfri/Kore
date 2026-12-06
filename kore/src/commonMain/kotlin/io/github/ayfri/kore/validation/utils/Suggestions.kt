package io.github.ayfri.kore.validation.utils

import io.github.ayfri.kore.validation.PackIndex
import kotlin.math.abs

private const val MAX_EDITS = 2

internal fun isTag(kind: String) = kind.startsWith("tags/")

/** How a message names the data folder [kind], e.g. `loot table` or `block tag`. */
internal fun kindLabel(kind: String) = kind.removePrefix("tags/").replace('_', ' ') + if (isTag(kind)) " tag" else ""

/** The [id] of the data folder [kind] as a command writes it, with a `#` for a tag. */
internal fun shownId(kind: String, id: String) = if (isTag(kind)) "#$id" else id

/**
 * What the message about the missing [id] (without the `#` of a tag) of the data folder [kind] ends with: where its file is when it
 * sits in a folder the game no longer reads, else the closest of the defined ids that may be the one meant, nothing without any.
 * An id may be meant when it is two edits away or less, has the same path in another own namespace, or the same file name in
 * another folder of the same namespace. The closest one has the fewest edits, then comes first alphabetically.
 * ```
 * index.undefinedHint(ResourceKinds.FUNCTION, "my_pack:mian") // ", did you mean `my_pack:main`?"
 * ```
 */
internal fun PackIndex.undefinedHint(kind: String, id: String): String {
	val namespace = id.substringBefore(':', "minecraft")
	val path = id.substringAfter(':')

	if (id in legacyIds[kind].orEmpty()) {
		val folder = legacyFolders.getValue(kind)
		return ", the file is in `data/$namespace/$folder/`, a folder the game no longer reads, move it to `data/$namespace/$kind/`"
	}

	val closest = definedIds[kind].orEmpty().mapNotNull { candidate ->
		val candidateNamespace = candidate.substringBefore(':', "minecraft")
		val candidatePath = candidate.substringAfter(':')
		val isMoved = if (candidateNamespace == namespace) candidatePath.substringAfterLast('/') == path.substringAfterLast('/')
		else candidatePath == path && candidateNamespace in ownNamespaces

		if (!isMoved && abs(candidate.length - id.length) > MAX_EDITS) return@mapNotNull null
		val edits = editDistance(id, candidate)
		(candidate to edits).takeIf { isMoved || edits <= MAX_EDITS }
	}.minWithOrNull(compareBy({ it.second }, { it.first }))?.first ?: return ""

	return ", did you mean `${shownId(kind, closest)}`?"
}

/**
 * What a message about the unknown [name] ends with: the one of [candidates] two edits away or less with the fewest edits, then
 * the first alphabetically, nothing without any. As many edits as a name has characters leave nothing of it, so it isn't meant.
 * ```
 * didYouMean("kils", listOf("deaths", "kills")) // ", did you mean `kills`?"
 * didYouMean("a", listOf("b"))                  // ""
 * ```
 */
internal fun didYouMean(name: String, candidates: Collection<String>): String {
	val closest = candidates.filter { abs(it.length - name.length) <= MAX_EDITS }
		.map { it to editDistance(name, it) }
		.filter { (candidate, edits) -> edits <= MAX_EDITS && edits < minOf(name.length, candidate.length) }
		.minWithOrNull(compareBy({ it.second }, { it.first }))?.first ?: return ""

	return ", did you mean `$closest`?"
}

/** The Levenshtein distance: the fewest characters to insert, remove or replace to turn [from] into [to]. */
private fun editDistance(from: String, to: String): Int {
	var previous = IntArray(to.length + 1) { it }
	var current = IntArray(to.length + 1)

	from.forEachIndexed { row, char ->
		current[0] = row + 1
		to.forEachIndexed { column, other ->
			current[column + 1] = minOf(previous[column] + if (char == other) 0 else 1, previous[column + 1] + 1, current[column] + 1)
		}
		previous = current.also { current = previous }
	}

	return previous[to.length]
}
