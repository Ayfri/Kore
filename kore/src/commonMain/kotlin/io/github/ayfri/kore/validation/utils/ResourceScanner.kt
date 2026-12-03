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
 */
internal data class ResourceReference(val id: String, val kind: String, val location: DiagnosticLocation)

/**
 * Finds the ids the JSON of a resource calls or uses, only at the positions that can't be anything else:
 * - in every resource, the commands of `run_command` click events and dialog actions,
 * - in an enchantment, the function of a `run_function` effect,
 * - in a predicate, a loot table or an item modifier, the predicates written as a bare ID in a `condition`, in the `term` of an
 *   `inverted` and in the `terms` of an `all_of` or an `any_of`,
 * - in a loot table or an item modifier, the item modifiers written as a bare ID in a `modifier`, in the `functions` of a
 *   `sequence` and in the `on_pass` and `on_fail` of a `filtered`, and the loot tables of the `value` of a `loot_table` entry.
 *
 * Tags, user data (`components`, `custom_data`, `tag`) and the load conditions of mod loaders aren't read.
 */
internal object ResourceScanner {
	private val itemModifierHolders = setOf(ResourceKinds.ITEM_MODIFIER, ResourceKinds.LOOT_TABLE)

	/** Their `condition` names a condition type of the mod loader, not a predicate. */
	private val loaderConditionKeys = setOf("fabric:load_conditions", "neoforge:conditions")
	private val predicateHolders = itemModifierHolders + ResourceKinds.PREDICATE

	/** The commands of the `run_command` click events and dialog actions of [resource], without their leading `/`. */
	fun commands(resource: ValidatedResource): List<String> {
		val found = mutableListOf<String>()
		walk(resource.json) { json -> runCommand(json)?.let { found += it } }
		return found
	}

	/** The references of [resource], each id once. */
	fun references(resource: ValidatedResource): Set<ResourceReference> {
		val location = DiagnosticLocation(resource.id, resource.kind)
		val found = linkedSetOf<ResourceReference>()
		walk(resource.json) { json -> read(resource.kind, json) { kind, id -> found += ResourceReference(id, kind, location) } }
		return found
	}

	/** Visits every object of [element] outside user data. */
	private fun walk(element: JsonElement, visit: (JsonObject) -> Unit) {
		when (element) {
			is JsonArray -> element.forEach { walk(it, visit) }
			is JsonObject -> {
				visit(element)
				element.forEach { (key, value) -> if (key !in loaderConditionKeys && !CommandScanner.isUserData(key)) walk(value, visit) }
			}

			is JsonPrimitive -> {}
		}
	}

	private fun runCommand(json: JsonObject) = json["command"].string()
		?.takeIf { CommandScanner.isRunCommand(json["action"].string(), json["type"].string()) }
		?.removePrefix("/")

	private fun read(resourceKind: String, json: JsonObject, report: (kind: String, id: String) -> Unit) {
		/** Reports [element] when it is an ID, or each of its elements that is one when it is a list. */
		fun ids(kind: String, element: JsonElement?) {
			val values = if (element is JsonArray) element else listOfNotNull(element)
			values.mapNotNull { it.string() }.filter(CommandScanner.idPattern::matches).forEach { report(kind, it) }
		}

		val type = json["type"].string()?.removePrefix("minecraft:")

		runCommand(json)?.let { command -> CommandScanner.references(command).forEach { report(it.kind, it.id) } }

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
