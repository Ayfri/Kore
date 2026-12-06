package io.github.ayfri.kore.cooldown

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.DataPackStateKey
import io.github.ayfri.kore.OopConstants
import io.github.ayfri.kore.arguments.numbers.TimeNumber
import io.github.ayfri.kore.arguments.numbers.ranges.rangeOrIntStart
import io.github.ayfri.kore.arguments.numbers.ticks
import io.github.ayfri.kore.arguments.scores.ScoreboardCriteria
import io.github.ayfri.kore.arguments.scores.score
import io.github.ayfri.kore.arguments.selector.scores
import io.github.ayfri.kore.arguments.types.literals.allEntities
import io.github.ayfri.kore.commands.execute.execute
import io.github.ayfri.kore.commands.scoreboard.scoreboard
import io.github.ayfri.kore.entities.Entity
import io.github.ayfri.kore.entities.hasScore
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.functions.hashedGeneratedFunction
import io.github.ayfri.kore.functions.load
import io.github.ayfri.kore.functions.tick
import io.github.ayfri.kore.commands.function as functionCommand

private val initializedCooldowns = DataPackStateKey<MutableSet<String>>("oop.cooldowns")

/** Describes a scoreboard-backed cooldown identified by [name] and measured with [duration]. */
data class Cooldown(
	val duration: TimeNumber = 20.ticks,
	val name: String,
)

/** Exposes helper operations for a registered [Cooldown]. */
data class CooldownHandle(val cooldown: Cooldown) {
	/**
	 * Runs [block] only when the cooldown is ready, then restarts it automatically.
	 * Ready means not counting down, so an entity that never started the cooldown, with no score yet, is ready too.
	 * For an [entity] matching several entities, the whole group has to be ready.
	 */
	context(fn: Function)
	fun ifReady(entity: Entity, block: Function.() -> Unit) {
		val generated = fn.datapack.hashedGeneratedFunction(OopConstants.cooldownReadyHandlerPrefix(cooldown.name)) {
			block()
			scoreboard {
				players {
					set(entity.asSelector(), cooldown.name, cooldown.duration.wholeTicks())
				}
			}
		}

		fn.execute {
			if (!entity.limitToOne) ifCondition { entity(entity.asSelector()) }
			unlessCondition { hasScore(entity, cooldown.name, rangeOrIntStart(1)) }
			run { functionCommand(generated) }
		}
	}

	/** Forces the cooldown score back to `0` for [entity]. */
	context(fn: Function)
	fun reset(entity: Entity) = fn.scoreboard {
		players {
			set(entity.asSelector(), cooldown.name, 0)
		}
	}

	/** Starts the cooldown immediately for [entity]. */
	context(fn: Function)
	fun start(entity: Entity) = fn.scoreboard {
		players {
			set(entity.asSelector(), cooldown.name, cooldown.duration.wholeTicks())
		}
	}
}

/** Registers a cooldown and its init/tick plumbing once per datapack. */
fun DataPack.registerCooldown(cooldown: Cooldown): CooldownHandle {
	if (state(initializedCooldowns) { mutableSetOf() }.add(cooldown.name)) {

		load(OopConstants.cooldownInitFunctionName(cooldown.name)) {
			scoreboard {
				objectives {
					add(cooldown.name, ScoreboardCriteria.DUMMY)
				}
			}
		}

		tick(OopConstants.cooldownTickFunctionName(cooldown.name)) {
			scoreboard {
				players {
					remove(allEntities {
						scores {
							score(cooldown.name, rangeOrIntStart(1))
						}
					}, cooldown.name, 1)
				}
			}
		}
	}

	return CooldownHandle(cooldown)
}

/** Creates and registers a cooldown from a name and duration. */
fun DataPack.registerCooldown(name: String, duration: TimeNumber = 20.ticks) =
	registerCooldown(Cooldown(name = name, duration = duration))
