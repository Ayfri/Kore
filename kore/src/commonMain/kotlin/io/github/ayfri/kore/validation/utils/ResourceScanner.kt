package io.github.ayfri.kore.validation.utils

import io.github.ayfri.kore.validation.DiagnosticLocation
import io.github.ayfri.kore.validation.ResourceKinds
import io.github.ayfri.kore.validation.ValidatedResource
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * An id called or used somewhere in the pack.
 *
 * @property id the id, without the `#` of a tag
 * @property kind the data folder of [id], as [io.github.ayfri.kore.validation.PackIndex.isDefined] takes it
 * @property location where it is written
 * @property isRequired `false` for a tag entry the game skips when it doesn't exist
 */
internal data class ResourceReference(val id: String, val kind: String, val location: DiagnosticLocation, val isRequired: Boolean)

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

	/** The references of [resource] and its symbols, the commands being read with [parse]. */
	fun scan(resource: ValidatedResource, parse: (String) -> ParsedLine): ParsedLine {
		val references = mutableListOf<Reference>()
		val symbols = mutableListOf<Symbol>()

		/** Reports [element] when it is an ID, or each of its elements that is one when it is a list, `#` ones being [tagKind] tags. */
		fun ids(kind: String, element: JsonElement?, tagKind: String? = null, isRequired: Boolean = true) {
			(element as? JsonArray ?: listOfNotNull(element)).mapNotNull { it.string() }.forEach {
				if (tagKind != null && it.startsWith('#')) references += Reference(null, it.drop(1), tagKind, isRequired)
				else if (idPattern.matches(it)) references += Reference(null, it, kind, isRequired)
			}
		}

		val root = resource.json as? JsonObject
		val rewards = root?.get("rewards") as? JsonObject

		when (resource.kind) {
			ResourceKinds.ADVANCEMENT -> {
				ids(ResourceKinds.ADVANCEMENT, root?.get("parent"))
				ids(ResourceKinds.FUNCTION, rewards?.get("function"))
				ids(ResourceKinds.LOOT_TABLE, rewards?.get("loot"), ResourceKinds.LOOT_TABLE_TAG)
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
				references += command.references
				symbols += command.symbols
			}

			read(resource.kind, json) { kind, element -> ids(kind, element) }
		}

		return ParsedLine(null, references.distinct(), symbols)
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
