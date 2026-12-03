package io.github.ayfri.kore.validation.checks

import io.github.ayfri.kore.validation.Diagnostic
import io.github.ayfri.kore.validation.DiagnosticLocation
import io.github.ayfri.kore.validation.PackCheck
import io.github.ayfri.kore.validation.PackIndex
import io.github.ayfri.kore.validation.ResourceKinds
import io.github.ayfri.kore.validation.Severity
import io.github.ayfri.kore.validation.ValidatedFunctionTag
import io.github.ayfri.kore.validation.ValidatedTagEntry
import io.github.ayfri.kore.validation.utils.ResourceReference
import io.github.ayfri.kore.validation.utils.undefinedHint

private const val NEVER_DEFINED = "which the pack never defines"

/** The end of a message about the missing [id] of the data folder [kind]: that it is undefined, and the id that may be meant. */
private fun PackIndex.neverDefined(kind: String, id: String) = "$NEVER_DEFINED${undefinedHint(kind, id)}"

/** A diagnostic for each id of one of the [kinds] that the commands or the resources of the pack call or use and never define. */
private fun PackCheck.reportUndefined(index: PackIndex, kinds: Set<String>, describe: (ResourceReference) -> String) =
	index.references
		.filter { it.kind in kinds && index.isMissing(it.kind, it.id) }
		.map { Diagnostic(this, it.location, "${describe(it)}, ${index.neverDefined(it.kind, it.id)}") }
		.distinct()

/**
 * A call, in a namespace of the pack, of a function or a function tag the pack never defines. The game skips such a command at
 * runtime without a word, which is how a typo goes unnoticed. Other namespaces and `minecraft` are never reported.
 *
 * The calls are read from the functions, from `run_command` click events and dialog actions, in commands and in resources, and
 * from the `run_function` effects of enchantments.
 *
 * ```
 * function("main") { function("mian") } // reported, `my_pack:mian` doesn't exist
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
data object UndefinedFunctionCheck : PackCheck {
	private val kinds = setOf(ResourceKinds.FUNCTION, ResourceKinds.FUNCTION_TAG)

	override val defaultSeverity = Severity.ERROR
	override val id = "undefined-function"

	override fun check(index: PackIndex) = reportUndefined(index, kinds) {
		if (it.kind == ResourceKinds.FUNCTION_TAG) "calls the function tag `#${it.id}`" else "calls `${it.id}`"
	}
}

/**
 * A use, in a namespace of the pack, of an advancement, a predicate, a loot table, an item modifier or a recipe the pack never defines.
 *
 * The uses are read from the commands of the functions and of `run_command` click events and dialog actions (the `predicate` and
 * `advancements` options of selectors and the advancement and recipe commands included), and from the places of predicates, loot
 * tables and item modifiers that can only hold an ID, e.g. the `condition` of a loot pool.
 *
 * ```
 * execute { ifCondition(predicate("my_pack:is_night")) } // reported when no predicate "is_night" exists in my_pack
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
data object UndefinedResourceCheck : PackCheck {
	private val labels = mapOf(
		ResourceKinds.ADVANCEMENT to "advancement",
		ResourceKinds.ITEM_MODIFIER to "item modifier",
		ResourceKinds.LOOT_TABLE to "loot table",
		ResourceKinds.PREDICATE to "predicate",
		ResourceKinds.RECIPE to "recipe",
	)

	override val defaultSeverity = Severity.ERROR
	override val id = "undefined-resource"

	override fun check(index: PackIndex) = reportUndefined(index, labels.keys) { "uses the ${labels.getValue(it.kind)} `${it.id}`" }
}

/**
 * A function tag that fails to load, so none of its functions run: a required entry the pack never defines, a required tag
 * that fails to load itself, or a cycle of tags. An entry with `required = false` is skipped by the game when it is missing.
 *
 * ```
 * functionTag("hooks") { add("missing", "my_pack") } // reported, `my_pack:missing` doesn't exist
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
data object BrokenFunctionTagCheck : PackCheck {
	override val defaultSeverity = Severity.ERROR
	override val id = "broken-function-tag"

	override fun check(index: PackIndex): List<Diagnostic> {
		val tagsById = index.functionTags.associateBy { it.id }
		val cycles = findCycles(index.functionTags, tagsById)
		val causes = mutableMapOf<String, String?>()
		val inProgress = mutableSetOf<String>()

		/** Why a tag fails on its [entry] when nothing defines it, `null` when it may exist. */
		fun undefined(kind: String, entry: ValidatedTagEntry): String? {
			val id = entry.id.removePrefix("#")
			return if (index.isMissing(kind, id)) "entry `${entry.id}` is not defined${index.undefinedHint(kind, id)}" else null
		}

		fun failsToLoad(tag: ValidatedFunctionTag): Boolean {
			if (tag.id in cycles) return true
			if (tag.id in causes) return causes.getValue(tag.id) != null
			if (!inProgress.add(tag.id)) return true

			val cause = tag.entries.filter { it.isRequired }.firstNotNullOfOrNull { entry ->
				if (!entry.id.startsWith('#')) return@firstNotNullOfOrNull undefined(ResourceKinds.FUNCTION, entry)

				val child = tagsById[entry.id.removePrefix("#")] ?: return@firstNotNullOfOrNull undefined(ResourceKinds.FUNCTION_TAG, entry)
				"includes `${entry.id}`, which fails to load".takeIf { failsToLoad(child) }
			}

			inProgress -= tag.id
			causes[tag.id] = cause
			return cause != null
		}

		return index.functionTags.mapNotNull { tag ->
			val cycle = cycles[tag.id]
			val message = when {
				cycle != null -> "is part of the cycle $cycle".takeIf { cycle.startsWith("`#${tag.id}`") }
				failsToLoad(tag) -> causes.getValue(tag.id)
				else -> null
			}

			message?.let { Diagnostic(this, DiagnosticLocation(tag.id, ResourceKinds.FUNCTION_TAG), it) }
		}
	}

	/**
	 * The tags that are part of a cycle of required tags, with the cycle written from its first tag in pack order
	 * (`#a` -> `#b` -> `#a`), shared by every tag of it.
	 */
	private fun findCycles(tags: List<ValidatedFunctionTag>, tagsById: Map<String, ValidatedFunctionTag>): Map<String, String> {
		val position = tags.withIndex().associate { (index, tag) -> tag.id to index }
		val cycles = mutableMapOf<String, String>()
		val visited = mutableSetOf<String>()
		val path = mutableListOf<String>()

		fun walk(tag: ValidatedFunctionTag) {
			visited += tag.id
			path += tag.id

			tag.entries.filter { it.isRequired && it.id.startsWith('#') }.mapNotNull { tagsById[it.id.removePrefix("#")] }.forEach { next ->
				val start = path.indexOf(next.id)
				when {
					start >= 0 -> {
						val members = path.subList(start, path.size).toList()
						val first = members.indexOf(members.minBy { position.getValue(it) })
						val ordered = members.drop(first) + members.take(first)
						val description = (ordered + ordered.first()).joinToString(" -> ") { "`#$it`" }
						members.forEach { cycles.getOrPut(it) { description } }
					}

					next.id !in visited -> walk(next)
				}
			}

			path.removeAt(path.lastIndex)
		}

		tags.forEach { if (it.id !in visited) walk(it) }
		return cycles
	}
}

/**
 * An advancement that points, through its parent or its rewards, to an advancement, a function, a loot table or a recipe in a
 * namespace of the pack that the pack never defines.
 *
 * ```
 * advancement("child") { parent = AdvancementArgument("typo", "my_pack") } // reported
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
data object AdvancementReferenceCheck : PackCheck {
	override val defaultSeverity = Severity.ERROR
	override val id = "undefined-advancement-reference"

	override fun check(index: PackIndex) = index.advancements.flatMap { advancement ->
		val references = listOfNotNull(
			advancement.parent?.let { Triple(ResourceKinds.ADVANCEMENT, it, "has the parent") },
			advancement.rewardFunction?.let { Triple(ResourceKinds.FUNCTION, it, "rewards the function") },
		) + advancement.rewardLoot.map {
			Triple(if (it.startsWith('#')) ResourceKinds.LOOT_TABLE_TAG else ResourceKinds.LOOT_TABLE, it, "rewards the loot table")
		} + advancement.rewardRecipes.map { Triple(ResourceKinds.RECIPE, it, "rewards the recipe") }

		references.filter { (kind, target) -> index.isMissing(kind, target.removePrefix("#")) }.map { (kind, target, what) ->
			val message = "$what `$target`, ${index.neverDefined(kind, target.removePrefix("#"))}"
			Diagnostic(this, DiagnosticLocation(advancement.id, ResourceKinds.ADVANCEMENT), message)
		}
	}
}
