package io.github.ayfri.kore.validation

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.generated.DEFAULT_PACK_FORMAT
import io.github.ayfri.kore.utils.LogicalLine
import io.github.ayfri.kore.utils.logicalLines
import io.github.ayfri.kore.validation.utils.CommandSyntax
import io.github.ayfri.kore.validation.utils.CommandTree
import io.github.ayfri.kore.validation.utils.ParsedLine
import io.github.ayfri.kore.validation.utils.Reference
import io.github.ayfri.kore.validation.utils.ResourceScanner
import io.github.ayfri.kore.validation.utils.isTag
import io.github.ayfri.kore.validation.utils.supportedDataFormats
import kotlinx.serialization.json.JsonElement

/**
 * The data folders of the resources the built-in checks read or look up: the kinds [PackIndex.isDefined], [PackIndex.isMissing] and
 * [DiagnosticLocation] take. Any other data folder of the pack works too, e.g. `worldgen/biome` or `tags/block`.
 *
 * ```
 * index.isMissing(ResourceKinds.FUNCTION, "my_pack:missing") // true when my_pack is owned and has no such function
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
object ResourceKinds {
	const val ADVANCEMENT = "advancement"
	const val CONTEXT_FLOAT_PROVIDER = "context_float_provider"
	const val CONTEXT_INT_PROVIDER = "context_int_provider"
	const val DIALOG = "dialog"
	const val ENCHANTMENT = "enchantment"
	const val FUNCTION = "function"
	const val FUNCTION_TAG = "tags/function"
	const val ITEM_MODIFIER = "item_modifier"
	const val LOOT_TABLE = "loot_table"
	const val LOOT_TABLE_TAG = "tags/loot_table"
	const val PREDICATE = "predicate"
	const val RECIPE = "recipe"

	/** Not a data folder: the kind of a [DiagnosticLocation] about a file at the root of the pack, its id being the file name. */
	const val ROOT_FILE = "file"
}

/**
 * A function of the validated pack.
 *
 * @property id the namespaced id, `/` being the only path separator
 * @property lines the lines of the function as written in its file, a `#` line being a comment
 */
data class ValidatedFunction(val id: String, val lines: List<String>) {
	/** The [lines] as the game reads them, which is what the built-in checks look at. */
	internal val logicalLines by lazy { logicalLines(lines) }
}

/** A [line] of [function], read by the tree walker. */
internal data class FunctionLine(val function: ValidatedFunction, val line: LogicalLine, val parsed: ParsedLine)

/**
 * A JSON resource of the validated pack, tags and advancements included.
 *
 * @property id the namespaced id, without the `#` of a tag
 * @property json the content of the file
 * @property kind the data folder of the resource, e.g. `loot_table` or `tags/block`
 */
data class ValidatedResource(val id: String, val json: JsonElement, val kind: String)

/**
 * What the checks know about a pack, built once per validation run from the files about to be written and shared by every [PackCheck].
 *
 * It holds plain data, so the same checks run whatever the pack was read from.
 *
 * @property functions the functions of the pack, in pack order. For an external pack, as the targeted version loads them: those of
 * an overlay it applies are included, instead of the files they replace
 * @property resources the JSON resources of the pack, in pack order, with the same overlays as [functions]
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
class PackIndex internal constructor(
	/** The ids the `data` folder of the pack defines, by data folder (`function`, `advancement`, `tags/function`...), without those only its overlays define. */
	internal val definedIds: Map<String, Set<String>>,
	internal val externalNamespaces: Set<String>,
	val functions: List<ValidatedFunction>,
	/** The ids of an external pack sitting in a folder the game no longer reads, by the data folder that replaced it. */
	internal val legacyIds: Map<String, Set<String>>,
	/** The functions the targeted version may not load (overlays, replaced files) and those of the known packs, only read for what they create. */
	internal val otherFunctions: List<ValidatedFunction>,
	/** The ids of the overlays and of the known packs, by data folder. */
	internal val otherIds: Map<String, Set<String>>,
	/** The name and the `pack.mcmeta` content of each pack merged into this one as it is written. */
	internal val mergedPacks: List<Pair<String, String?>>,
	/** The content of the `pack.mcmeta`, `null` when there is none. */
	internal val packMcMeta: String?,
	val resources: List<ValidatedResource>,
	/** The JSON files the game can't read as they are, with what is wrong. */
	internal val invalidJson: List<Pair<DiagnosticLocation, String>>,
) {
	internal val functionsById: Map<String, ValidatedFunction> = functions.associateBy { it.id }

	/**
	 * The namespaces the pack owns: those where its `data` folder defines at least one function or one resource other than a tag,
	 * without `minecraft` and the [Validation.externalNamespaces]. Tags alone don't count, adding to the tag of a library is the
	 * usual way to hook into its namespace. Overlays don't count either.
	 */
	internal val ownNamespaces: Set<String> by lazy {
		val namespaces = definedIds.filterKeys { !isTag(it) }.values.flatMapTo(mutableSetOf()) { ids ->
			ids.map { it.substringBefore(':', "minecraft") }
		}
		namespaces - "minecraft" - externalNamespaces
	}

	/** Reads the commands, each distinct line once for every check. */
	internal val syntax = CommandSyntax(CommandTree.vanilla)

	/** The lines of the [functions] as the game reads them, in function order then line order. */
	internal val functionLines: List<FunctionLine> by lazy {
		functions.flatMap { function -> function.logicalLines.map { FunctionLine(function, it, syntax.parse(it.text)) } }
	}

	/** What each line of the [functions], then each of the [resources], says, with where it is written. */
	private val uses: List<Pair<DiagnosticLocation, ParsedLine>> by lazy {
		functionLines.map { DiagnosticLocation(it.function.id, ResourceKinds.FUNCTION, it.line.number) to it.parsed } +
			resources.map { DiagnosticLocation(it.id, it.kind) to ResourceScanner.scan(it, syntax::parse) }
	}

	private fun <T> located(select: (ParsedLine) -> List<T>) = uses.flatMap { (location, parsed) -> select(parsed).map { it to location } }

	/** Every id the [functions], then the [resources], call or use, once per place writing it. */
	internal val references by lazy { located(ParsedLine::references).distinct() }

	private val functionTagEntries: Map<String, List<Reference>> by lazy {
		uses.filter { (location, _) -> location.kind == ResourceKinds.FUNCTION_TAG }.associate { (location, parsed) -> location.id to parsed.references }
	}

	/** The ids of the functions the function tag [id] runs, the tags it lists included (a cycle is followed once). */
	internal fun functionsOfTag(id: String): Set<String> {
		val functions = linkedSetOf<String>()
		val seen = mutableSetOf(id)
		val pending = ArrayDeque(listOf(id))

		while (pending.isNotEmpty()) functionTagEntries[pending.removeFirst()].orEmpty().forEach { entry ->
			if (entry.kind == ResourceKinds.FUNCTION) functions += entry.id else if (seen.add(entry.id)) pending += entry.id
		}

		return functions
	}

	/** What the [functions], then the commands of the [resources], write in a shape the targeted version no longer reads. */
	internal val outdatedShapes by lazy { located(ParsedLine::outdatedShapes) }

	/** Every id of the game the [functions], then the [resources], name where only a block, an item, an entity type or a mob effect can be. */
	internal val registryIds by lazy { located(ParsedLine::registryIds).distinct() }

	/** The objectives, teams and bossbars the [functions], then the [resources], create or use, with where they are written. */
	internal val symbols by lazy { located(ParsedLine::symbols) }

	/**
	 * The data formats the `pack.mcmeta` declares when they don't include the targeted one, `null` otherwise: the checks reading
	 * commands for the targeted version then report nothing.
	 */
	internal val otherVersionFormats by lazy { packMcMeta?.let(::supportedDataFormats)?.takeIf { DataPack.DEFAULT_PACK_FORMAT.major !in it } }

	/** Whether the pack, one of its overlays or a known pack defines the [id] (without the `#` of a tag) in the data folder [kind]. */
	fun isDefined(kind: String, id: String) = id in definedIds[kind].orEmpty() || id in otherIds[kind].orEmpty()

	/**
	 * Whether the [id] (without the `#` of a tag) is certainly absent: the pack owns its namespace and defines nothing of [kind]
	 * with that id. Every reference check goes through it, so an id of another pack or of the game is never reported.
	 */
	fun isMissing(kind: String, id: String) = id.substringBefore(':', "minecraft") in ownNamespaces && !isDefined(kind, id)
}
