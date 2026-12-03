package io.github.ayfri.kore.validation

import io.github.ayfri.kore.utils.logicalLines
import io.github.ayfri.kore.validation.utils.CommandScanner
import io.github.ayfri.kore.validation.utils.LineReference
import io.github.ayfri.kore.validation.utils.ResourceReference
import io.github.ayfri.kore.validation.utils.ResourceScanner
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
 * @property lines the lines of the function, a `#` line being a comment
 * @property suppressedChecks the [PackCheck.id]s that are silenced for the whole function
 */
data class ValidatedFunction(val id: String, val lines: List<String>, val suppressedChecks: Set<String> = emptySet()) {
	/** The [lines] as the game reads them, which is what the built-in checks look at. */
	internal val logicalLines by lazy { logicalLines(lines) }
}

/**
 * A function tag of the validated pack.
 *
 * @property id the namespaced id, without the `#`
 * @property entries the entries of the tag
 */
data class ValidatedFunctionTag(val id: String, val entries: List<ValidatedTagEntry>)

/**
 * An entry of a [ValidatedFunctionTag].
 *
 * @property id a function id, or a tag id starting with `#`
 * @property isRequired whether the tag fails to load when the entry doesn't exist
 */
data class ValidatedTagEntry(val id: String, val isRequired: Boolean = true)

/**
 * An advancement of the validated pack and the resources it points to.
 *
 * @property id the namespaced id
 * @property parent the id of the parent advancement
 * @property rewardFunction the id of the function run as a reward
 * @property rewardLoot the loot table ids given as a reward, a tag id starting with `#`
 * @property rewardRecipes the recipe ids unlocked as a reward
 */
data class ValidatedAdvancement(
	val id: String,
	val parent: String? = null,
	val rewardFunction: String? = null,
	val rewardLoot: List<String> = emptyList(),
	val rewardRecipes: List<String> = emptyList(),
)

/**
 * A JSON file of an external pack that isn't valid JSON, or doesn't have the shape of its resource.
 *
 * @property id the namespaced id
 * @property kind the data folder of the resource
 * @property reason what is wrong with the file
 * @property isLenientJson whether only a trailing comma or a comment is wrong with it, the file being read nonetheless
 */
data class UnreadableResource(val id: String, val kind: String, val reason: String, val isLenientJson: Boolean = false)

/**
 * A JSON resource of the validated pack, tags and advancements included.
 *
 * @property id the namespaced id, without the `#` of a tag
 * @property json the content of the file
 * @property kind the data folder of the resource, e.g. `loot_table` or `tags/block`
 */
data class ValidatedResource(val id: String, val json: JsonElement, val kind: String)

/**
 * What the checks know about a pack, built once per validation run and shared by every [PackCheck].
 *
 * It holds plain data, so the same checks run whatever the pack was read from.
 *
 * @property advancements the advancements of the pack
 * @property definedIds the ids the `data` folder of the pack defines, by data folder (`function`, `advancement`,
 * `tags/function`...), in pack order, without those only its overlays define
 * @property functions the functions of the pack, in pack order. For an external pack, as the targeted version loads them: those of
 * an overlay it applies are included, instead of the files they replace
 * @property functionTags the function tags of the pack, in pack order
 * @property isComplete `false` when files are merged into the pack after it is validated, so an id the pack doesn't define may still exist
 * @property resources the JSON resources of the pack, in pack order, with the same overlays as [functions]. For a pack built with
 * Kore they are serialized on the first read, and one that can't be serialized is left out. For an external pack, the files no JSON parser
 * reads are in [unreadableResources] instead
 * @property unreadableResources the JSON files of an external pack that are malformed or wrongly shaped, always empty for a pack
 * built with Kore
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
class PackIndex internal constructor(
	val advancements: List<ValidatedAdvancement>,
	val definedIds: Map<String, Set<String>>,
	internal val externalNamespaces: Set<String>,
	val functions: List<ValidatedFunction>,
	val functionTags: List<ValidatedFunctionTag>,
	val isComplete: Boolean,
	/** The ids of an external pack sitting in a folder the game no longer reads, by the data folder that replaced it. */
	internal val legacyIds: Map<String, Set<String>>,
	/** The functions of an external pack the targeted version may not load, of its overlays or replaced by one, only read for what they create. */
	internal val overlayFunctions: List<ValidatedFunction>,
	private val overlayIds: Map<String, Set<String>>,
	lazyPackMcMeta: Lazy<String?>,
	lazyResources: Lazy<List<ValidatedResource>>,
	val unreadableResources: List<UnreadableResource>,
) {
	/** The content of the `pack.mcmeta`, `null` when there is none. */
	internal val packMcMeta: String? by lazyPackMcMeta

	val resources: List<ValidatedResource> by lazyResources

	/** The [functions] by id. */
	val functionsById: Map<String, ValidatedFunction> = functions.associateBy { it.id }

	/**
	 * The namespaces the pack owns: those where its `data` folder defines at least one function or one resource other than a tag,
	 * without `minecraft` and the [Validation.externalNamespaces]. Tags alone don't count, adding to the tag of a library is the
	 * usual way to hook into its namespace. Overlays don't count either.
	 */
	val ownNamespaces: Set<String> by lazy {
		val namespaces = definedIds.filterKeys { !it.startsWith("tags/") }.values.flatMapTo(mutableSetOf()) { ids ->
			ids.map { it.substringBefore(':', "minecraft") }
		}
		namespaces - "minecraft" - externalNamespaces
	}

	/** The commands of the [functions] that call a function or use a resource, in function order then line order. */
	internal val lineReferences: List<LineReference> by lazy { functions.flatMap(CommandScanner::references) }

	/** Every id the [functions], then the [resources], call or use, once per place writing it. */
	internal val references: List<ResourceReference> by lazy {
		val inFunctions = lineReferences.map { ResourceReference(it.id, it.kind, DiagnosticLocation(it.function.id, ResourceKinds.FUNCTION, it.line)) }
		/* Nothing is missing from an incomplete pack, so its resources aren't even serialized. */
		(inFunctions + if (isComplete) resources.flatMap(ResourceScanner::references) else emptyList()).distinct()
	}

	/** Whether the pack, or one of its overlays, defines the [id] (without the `#` of a tag) in the data folder [kind]. */
	fun isDefined(kind: String, id: String) = id in definedIds[kind].orEmpty() || id in overlayIds[kind].orEmpty()

	/**
	 * Whether the [id] (without the `#` of a tag) is certainly absent: the pack is complete, owns its namespace and defines
	 * nothing of [kind] with that id. Every reference check goes through it, so an id of another pack or of the game is never reported.
	 */
	fun isMissing(kind: String, id: String) = isComplete && id.substringBefore(':', "minecraft") in ownNamespaces && !isDefined(kind, id)
}
