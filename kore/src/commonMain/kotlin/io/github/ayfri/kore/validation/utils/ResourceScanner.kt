package io.github.ayfri.kore.validation.utils

import io.github.ayfri.kore.optimization.utils.namespacedIdToken
import io.github.ayfri.kore.validation.ResourceKinds
import io.github.ayfri.kore.validation.ValidatedResource
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Finds the ids the JSON of a resource calls or uses, only at the positions that can't be anything else:
 * - in every resource, the commands of `run_command` click events and dialog actions,
 * - in a function tag, its required entries, and in an advancement, its parent and its rewards,
 * - in an enchantment, the function of a `run_function` effect,
 * - in a predicate, a loot table or an item modifier, the predicates written as a bare ID in a `condition`, in the `term` of an
 *   `inverted` and in the `terms` of an `all_of` or an `any_of`,
 * - in a loot table or an item modifier, the item modifiers written as a bare ID in a `modifier`, in the `functions` of a
 *   `sequence` and in the `on_pass` and `on_fail` of a `filtered`, and the loot tables of the `value` of a `loot_table` entry.
 *
 * Other tags, user data (`components`, `custom_data`, `tag`) and the load conditions of mod loaders aren't read.
 */
internal object ResourceScanner {
	private val itemModifierHolders = setOf(ResourceKinds.ITEM_MODIFIER, ResourceKinds.LOOT_TABLE)

	/** Their `condition` names a condition type of the mod loader, not a predicate. */
	private val loaderConditionKeys = setOf("fabric:load_conditions", "neoforge:conditions")
	private val predicateHolders = itemModifierHolders + ResourceKinds.PREDICATE

	/** The fields of a recipe that hold an item or an item tag. */
	private val recipeIngredients = listOf("addition", "base", "ingredient", "ingredients", "input", "material", "template")

	/** The tags of a registry the game knows the ids of, by data folder. */
	private val tagRegistries = mapOf("tags/block" to "block", "tags/entity_type" to "entity_type", "tags/item" to "item")

	/** The references of [resource] and its symbols, the commands being read with [parse]. */
	fun scan(resource: ValidatedResource, parse: (String) -> ParsedLine): ParsedLine {
		val outdated = mutableListOf<String>()
		val references = mutableListOf<Reference>()
		val symbols = mutableListOf<Symbol>()

		/** Reports [element] when it is an ID, or each of its elements that is one when it is a list, `#` ones being [tagKind] tags. */
		fun ids(kind: String, element: JsonElement?, tagKind: String? = null, isRequired: Boolean = true) {
			(element as? JsonArray ?: listOfNotNull(element)).mapNotNull { it.string() }.forEach {
				if (tagKind != null && it.startsWith('#')) references += Reference(null, it.drop(1), tagKind, isRequired)
				else if (namespacedIdToken.matches(it)) references += Reference(null, it, kind, isRequired)
			}
		}

		val registryIds = mutableListOf<RegistryId>()

		/** Reports [element], or each of its elements when it is a list, as an id of the registry [kind]. */
		fun registry(kind: String, element: JsonElement?) {
			(element as? JsonArray ?: listOfNotNull(element)).mapNotNull { it.string() }.forEach { word ->
				registryId(kind, word)?.let { registryIds += it }
			}
		}

		val root = resource.json as? JsonObject
		val rewards = root?.get("rewards") as? JsonObject

		tagRegistries[resource.kind]?.let { kind ->
			(root?.get("values") as? JsonArray)?.forEach { value ->
				val entry = value as? JsonObject
				if ((entry?.get("required") as? JsonPrimitive)?.content != "false") registry(kind, entry?.get("id") ?: value)
			}
		}

		if (resource.kind == ResourceKinds.RECIPE && root?.get("type").string()?.removePrefix("minecraft:")?.contains(':') == false) {
			registry("item", (root?.get("result") as? JsonObject)?.get("id"))
			recipeIngredients.forEach { registry("item", root?.get(it)) }
			(root?.get("key") as? JsonObject)?.values?.forEach { registry("item", it) }
		}

		when (resource.kind) {
			ResourceKinds.ADVANCEMENT -> {
				ids(ResourceKinds.ADVANCEMENT, root?.get("parent"))
				ids(ResourceKinds.FUNCTION, rewards?.get("function"))
				ids(ResourceKinds.LOOT_TABLE, rewards?.get("loot"))
				ids(ResourceKinds.RECIPE, rewards?.get("recipes"))
			}

			ResourceKinds.FUNCTION_TAG -> (root?.get("values") as? JsonArray)?.forEach { value ->
				val entry = value as? JsonObject
				val isRequired = (entry?.get("required") as? JsonPrimitive)?.content != "false"
				ids(ResourceKinds.FUNCTION, entry?.get("id") ?: value, ResourceKinds.FUNCTION_TAG, isRequired)
			}
		}

		walk(resource.json) { json ->
			runCommand(json)?.let(parse)?.let { command ->
				outdated += command.outdatedShapes
				references += command.references
				symbols += command.symbols
			}

			read(resource.kind, json) { kind, element -> ids(kind, element) }

			if (resource.kind == ResourceKinds.LOOT_TABLE) {
				val type = json["type"].string()?.removePrefix("minecraft:")
				if (type == "item") registry("item", json["name"])
				if (type == "tag") json["name"].string()?.let { registry("item", JsonPrimitive("#$it")) }
			}

			if (resource.kind in predicateHolders && json["condition"].string()?.removePrefix("minecraft:") == "block_state_property") {
				registry("block", json["block"])
			}
		}

		return ParsedLine(null, references.distinct(), symbols, registryIds.distinct(), outdated.distinct())
	}

	/** Visits every object of [element] outside user data. */
	private fun walk(element: JsonElement, visit: (JsonObject) -> Unit) {
		when (element) {
			is JsonArray -> element.forEach { walk(it, visit) }
			is JsonObject -> {
				visit(element)
				element.forEach { (key, value) -> if (key !in loaderConditionKeys && !isUserData(key)) walk(value, visit) }
			}

			is JsonPrimitive -> {}
		}
	}

	private fun runCommand(json: JsonObject) = json["command"].string()
		?.takeIf { isRunCommand(json["action"].string(), json["type"].string()) }
		?.removePrefix("/")

	private fun read(resourceKind: String, json: JsonObject, ids: (kind: String, element: JsonElement?) -> Unit) {
		val type = json["type"].string()?.removePrefix("minecraft:")

		if (resourceKind == ResourceKinds.ENCHANTMENT && type == "run_function") ids(ResourceKinds.FUNCTION, json["function"])

		if (resourceKind in predicateHolders) {
			ids(ResourceKinds.PREDICATE, json["condition"] as? JsonPrimitive)
			when (type) {
				"all_of", "any_of" -> ids(ResourceKinds.PREDICATE, json["terms"])
				"inverted" -> ids(ResourceKinds.PREDICATE, json["term"])
			}
		}

		if (resourceKind in itemModifierHolders) {
			ids(ResourceKinds.ITEM_MODIFIER, json["modifier"])
			when (type) {
				"filtered" -> {
					ids(ResourceKinds.ITEM_MODIFIER, json["on_fail"])
					ids(ResourceKinds.ITEM_MODIFIER, json["on_pass"])
				}

				"loot_table" -> ids(ResourceKinds.LOOT_TABLE, json["value"])
				"sequence" -> ids(ResourceKinds.ITEM_MODIFIER, json["functions"])
			}
		}
	}

	private fun JsonElement?.string() = (this as? JsonPrimitive)?.takeIf { it.isString }?.content
}
