package io.github.ayfri.kore.features.predicates.conditions

import io.github.ayfri.kore.features.predicates.Predicate
import kotlinx.serialization.Serializable

/**
 * Passes when the loot context has a killer player. Wrap it in `inverted { }` to pass when it has none.
 *
 * Docs: https://kore.ayfri.com/docs/data-driven/predicates
 * Minecraft Wiki: [Predicate - killed_by_player](https://minecraft.wiki/w/Predicate#killed_by_player)
 */
@Serializable
data object KilledByPlayer : PredicateCondition()

/** Adds a [KilledByPlayer] condition. */
fun Predicate.killedByPlayer() {
	predicateConditions += KilledByPlayer
}
