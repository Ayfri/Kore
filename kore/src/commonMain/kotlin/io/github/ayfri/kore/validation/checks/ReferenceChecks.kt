package io.github.ayfri.kore.validation.checks

import io.github.ayfri.kore.validation.Diagnostic
import io.github.ayfri.kore.validation.PackCheck
import io.github.ayfri.kore.validation.PackIndex
import io.github.ayfri.kore.validation.ResourceKinds
import io.github.ayfri.kore.validation.Severity
import io.github.ayfri.kore.validation.utils.undefinedHint

/**
 * A call or a use, in a namespace of the pack, of a function, a function tag, an advancement, a predicate, a loot table, a loot
 * table tag, an item modifier or a recipe the pack never defines. The game skips such a command at runtime without a word, and a
 * function tag with a required entry that doesn't exist fails to load, so none of its functions run. Other namespaces and
 * `minecraft` are never reported.
 *
 * The ids are read from the commands of the functions and of `run_command` click events and dialog actions (the `predicate` and
 * `advancements` options of selectors included), from the required entries of function tags, from the parent and the rewards of
 * advancements, from the `run_function` effects of enchantments and from the places of predicates, loot tables and item modifiers
 * that can only hold an ID, e.g. the `condition` of a loot pool.
 *
 * ```
 * function("main") { function("mian") } // reported, `my_pack:mian` doesn't exist
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
data object UndefinedReferenceCheck : PackCheck {
	override val defaultSeverity = Severity.ERROR
	override val id = "undefined-reference"

	override fun check(index: PackIndex) = index.references.filter { it.isRequired && index.isMissing(it.kind, it.id) }.map {
		val isTag = it.kind.startsWith("tags/")
		val label = it.kind.removePrefix("tags/").replace('_', ' ') + if (isTag) " tag" else ""
		val id = if (isTag) "#${it.id}" else it.id
		val use = if (it.kind == ResourceKinds.FUNCTION) "calls `$id`" else "uses the $label `$id`"
		Diagnostic(this, it.location, "$use, which the pack never defines${index.undefinedHint(it.kind, it.id)}")
	}.distinct()
}
