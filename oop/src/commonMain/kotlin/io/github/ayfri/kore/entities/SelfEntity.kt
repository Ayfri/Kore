package io.github.ayfri.kore.entities

import io.github.ayfri.kore.arguments.selector.SelectorArguments
import io.github.ayfri.kore.arguments.types.literals.self

/**
 * The entity running the current command, `@s`: the player an event handler, a timer completion or an `execute as` runs as.
 * Unlike the `@e` selector of the other handles, it also selects a dead player.
 *
 * ```kotlin
 * cooldown.ifReady(selfEntity()) { say("ready") }
 * ```
 */
class SelfEntity(selector: SelectorArguments = SelectorArguments()) : Entity(selector) {
	override fun asSelector(limitToOne: Boolean, modification: SelectorArguments.() -> Unit) = self {
		copyFrom(selector)
		modification()
	}
}

/** Creates a [SelfEntity] targeting `@s`, refined by [block], e.g. `selfEntity { type = EntityTypes.PLAYER }`. */
fun selfEntity(block: SelectorArguments.() -> Unit = {}) = SelfEntity(SelectorArguments().apply(block))
