package io.github.ayfri.kore.validation

import io.github.ayfri.kore.utils.LogicalLine
import io.github.ayfri.kore.utils.logicalLines
import io.github.ayfri.kore.validation.utils.CommandSyntax
import io.github.ayfri.kore.validation.utils.CommandTree
import io.github.ayfri.kore.validation.utils.ParsedLine
import io.github.ayfri.kore.validation.utils.ResourceReference
import io.github.ayfri.kore.validation.utils.ResourceScanner
import io.github.ayfri.kore.validation.utils.Symbol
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
data class ValidatedFunction(val id: String, val lines: List<String>, internal val suppressedChecks: Set<String> = emptySet()) {
	/** The [lines] as the game reads them, which is what the built-in checks look at. */
	internal val logicalLines by lazy { logicalLines(lines) }
}

/** A [line] of [function], read by the tree walker. */
internal data class FunctionLine(val function: ValidatedFunction, val line: LogicalLine, val parsed: ParsedLine)

/**
 * A function tag of the validated pack.
 *
 * @property id the namespaced id, without the `#`
 * @property entries the entries of the tag
 */
internal data class ValidatedFunctionTag(val id: String, val entries: List<ValidatedTagEntry>)

/**
 * An entry of a [ValidatedFunctionTag].
 *
 * @property id a function id, or a tag id starting with `#`
 * @property isRequired whether the tag fails to load when the entry doesn't exist
 */
internal data class ValidatedTagEntry(val id: String, val isRequired: Boolean = true)

/**
 * An advancement of the validated pack and the resources it points to.
 *
 * @property id the namespaced id
 * @property parent the id of the parent advancement
 * @property rewardFunction the id of the function run as a reward
 * @property rewardLoot the loot table ids given as a reward, a tag id starting with `#`
 * @property rewardRecipes the recipe ids unlocked as a reward
 */
internal data class ValidatedAdvancement(
	val id: String,
	val parent: String? = null,
	val rewardFunction: String? = null,
	val rewardLoot: List<String> = emptyList(),
	val rewardRecipes: List<String> = emptyList(),
)

/**
 * A JSON file that isn't valid JSON, or doesn't have the shape of its resource.
 *
 * @property id the namespaced id
 * @property kind the data folder of the resource
 * @property reason what is wrong with the file
 * @property isLenientJson whether only a trailing comma or a comment is wrong with it, the file being read nonetheless
 */
internal data class UnreadableResource(val id: String, val kind: String, val reason: String, val isLenientJson: Boolean = false)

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
	internal val advancements: List<ValidatedAdvancement>,
	/** The ids the `data` folder of the pack defines, by data folder (`function`, `advancement`, `tags/function`...), without those only its overlays define. */
	internal val definedIds: Map<String, Set<String>>,
	internal val externalNamespaces: Set<String>,
	val functions: List<ValidatedFunction>,
	internal val functionTags: List<ValidatedFunctionTag>,
	/** The ids of an external pack sitting in a folder the game no longer reads, by the data folder that replaced it. */
	internal val legacyIds: Map<String, Set<String>>,
	/** The functions the targeted version may not load (overlays, replaced files) and those of the known packs, only read for what they create. */
	internal val otherFunctions: List<ValidatedFunction>,
	/** The ids of the overlays and of the known packs, by data folder. */
	internal val otherIds: Map<String, Set<String>>,
	/** The content of the `pack.mcmeta`, `null` when there is none. */
	internal val packMcMeta: String?,
	val resources: List<ValidatedResource>,
	internal val unreadableResources: List<UnreadableResource>,
) {
	/** The [functions] by id. */
	internal val functionsById: Map<String, ValidatedFunction> = functions.associateBy { it.id }

	/**
	 * The namespaces the pack owns: those where its `data` folder defines at least one function or one resource other than a tag,
	 * without `minecraft` and the [Validation.externalNamespaces]. Tags alone don't count, adding to the tag of a library is the
	 * usual way to hook into its namespace. Overlays don't count either.
	 */
	internal val ownNamespaces: Set<String> by lazy {
		val namespaces = definedIds.filterKeys { !it.startsWith("tags/") }.values.flatMapTo(mutableSetOf()) { ids ->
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

	private val resourceUses by lazy { resources.map { ResourceScanner.scan(it, syntax::parse) } }

	/** Every id the [functions], then the [resources], call or use, once per place writing it. */
	internal val references: List<ResourceReference> by lazy {
		val inFunctions = functionLines.flatMap { line ->
			val location = DiagnosticLocation(line.function.id, ResourceKinds.FUNCTION, line.line.number)
			line.parsed.references.map { ResourceReference(it.id, it.kind, location) }
		}
		(inFunctions + resourceUses.flatMap { it.references }).distinct()
	}

	/** The objectives, teams and bossbars the [functions], then the [resources], create or use, with where they are written. */
	internal val symbols: List<Pair<Symbol, DiagnosticLocation>> by lazy {
		val inFunctions = functionLines.flatMap { line ->
			val location = DiagnosticLocation(line.function.id, ResourceKinds.FUNCTION, line.line.number)
			line.parsed.symbols.map { it to location }
		}
		val inResources = resources.zip(resourceUses).flatMap { (resource, uses) ->
			val location = DiagnosticLocation(resource.id, resource.kind)
			uses.symbols.map { it to location }
		}
		inFunctions + inResources
	}

	/** Whether the pack, one of its overlays or a known pack defines the [id] (without the `#` of a tag) in the data folder [kind]. */
	fun isDefined(kind: String, id: String) = id in definedIds[kind].orEmpty() || id in otherIds[kind].orEmpty()

	/**
	 * Whether the [id] (without the `#` of a tag) is certainly absent: the pack owns its namespace and defines nothing of [kind]
	 * with that id. Every reference check goes through it, so an id of another pack or of the game is never reported.
	 */
	fun isMissing(kind: String, id: String) = id.substringBefore(':', "minecraft") in ownNamespaces && !isDefined(kind, id)
}
