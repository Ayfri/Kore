package io.github.ayfri.kore.optimization.utils

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.functions.Function

private const val NAMESPACE = "[a-z0-9_.-]+"
private const val PATH = "[a-z0-9_./-]+"

/** The characters the game takes in a namespace, lowercase only. */
internal val namespacePattern = Regex(NAMESPACE)

/** The characters the game takes in the path of an id, lowercase only. */
internal val pathPattern = Regex(PATH)

/** An id whose namespace may be left out for `minecraft`, e.g. `stone` or `mod:ruby`. */
internal val resourceLocation = Regex("($NAMESPACE:)?$PATH")

/**
 * A whole `namespace:path` id, as matched in full or found in a text: `ns:foo` never matches inside `ns:foo/bar`, `xns:foo` or
 * `ns:fooBar`, the game reading no uppercase id.
 */
internal val namespacedIdToken = Regex("""(?<![\w.-])$NAMESPACE:$PATH(?![\w/.-])""")

/** Every namespaced id mentioned in [text]. */
internal fun mentionedIds(text: String) = namespacedIdToken.findAll(text).map { it.value }

/**
 * Serializes every generator once and keeps the ids appearing in it, the only reliable way to spot a function
 * referenced from a resource rather than from a command, since a function tag, an advancement reward or an item
 * modifier all store the id in their own shape.
 */
internal fun DataPack.idsReferencedByResources() = generators.flatten().flatMapTo(HashSet()) { mentionedIds(it.generateJson(this)) }

/** Every namespaced id mentioned in the commands and comments of this function, an id split by a `\` continuation included. */
internal fun Function.mentionedIds() = gameLines().asSequence().flatMap { mentionedIds(it.text) }

/** Maps each namespaced id to the functions whose lines mention it, built in a single scan of every line. */
internal fun DataPack.functionsById(): Map<String, Set<Function>> {
	val mentions = HashMap<String, MutableSet<Function>>()
	(functions + generatedFunctions).forEach { function ->
		function.mentionedIds().forEach { mentions.getOrPut(it, ::HashSet) += function }
	}
	return mentions
}
