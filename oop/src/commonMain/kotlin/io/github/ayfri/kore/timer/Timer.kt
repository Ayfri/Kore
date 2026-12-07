package io.github.ayfri.kore.timer

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.DataPackStateKey
import io.github.ayfri.kore.OopConstants
import io.github.ayfri.kore.arguments.numbers.TimeNumber
import io.github.ayfri.kore.arguments.numbers.ranges.rangeOrInt
import io.github.ayfri.kore.arguments.numbers.ranges.rangeOrIntStart
import io.github.ayfri.kore.arguments.numbers.ticks
import io.github.ayfri.kore.arguments.scores.ScoreboardCriteria
import io.github.ayfri.kore.arguments.scores.score
import io.github.ayfri.kore.arguments.selector.scores
import io.github.ayfri.kore.arguments.types.literals.allEntities
import io.github.ayfri.kore.arguments.types.literals.self
import io.github.ayfri.kore.arguments.types.resources.tagged.FunctionTagArgument
import io.github.ayfri.kore.commands.execute.execute
import io.github.ayfri.kore.commands.scoreboard.scoreboard
import io.github.ayfri.kore.entities.Entity
import io.github.ayfri.kore.entities.hasScore
import io.github.ayfri.kore.events.addHandler
import io.github.ayfri.kore.features.tags.functionTag
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.functions.generatedFunction
import io.github.ayfri.kore.functions.hashedGeneratedFunction
import io.github.ayfri.kore.functions.load
import io.github.ayfri.kore.functions.tick
import io.github.ayfri.kore.commands.function as functionCommand

private val initializedTimers = DataPackStateKey<MutableSet<String>>("oop.timers")

/** Describes a timer counting down from [duration] for each entity it is started on. */
data class Timer(
	val duration: TimeNumber = 100.ticks,
	val name: String,
)

/** Exposes the operations of a registered [Timer]. */
class TimerHandle internal constructor(val timer: Timer, private val datapack: DataPack) {
	/**
	 * Runs [block] as and at each entity whose timer reaches 0. The timer is already cleared when [block] runs, so it can
	 * [start] it again.
	 */
	fun onComplete(block: Function.() -> Unit) {
		val tagName = OopConstants.timerCompleteTagName(timer.name)
		datapack.addHandler(tagName, datapack.name, tagName, block)
	}

	/**
	 * Runs [block] only when this timer isn't running for [entity], then starts it, which makes the timer a cooldown.
	 * An entity that never started it is ready too. For an [entity] matching several entities, the whole group has to be ready.
	 *
	 * ```kotlin
	 * dash.ifReady(player) { say("Dash!") }  // usable again once the timer completed or was stopped
	 * ```
	 */
	context(fn: Function)
	fun ifReady(entity: Entity, block: Function.() -> Unit) {
		val generated = fn.datapack.hashedGeneratedFunction(OopConstants.timerReadyHandlerPrefix(timer.name)) {
			block()
			start(entity)
		}

		fn.execute {
			if (!entity.limitToOne) ifCondition { entity(entity.asSelector()) }
			unlessCondition { hasScore(entity, timer.name, rangeOrIntStart(1)) }
			run { functionCommand(generated) }
		}
	}

	/** Starts counting down from [duration] for [entity], restarting it when it already runs. */
	context(fn: Function)
	fun start(entity: Entity, duration: TimeNumber = timer.duration) = fn.scoreboard {
		players {
			set(entity.asScoreHolder(), timer.name, duration.wholeTicks())
		}
	}

	/** Stops this timer for [entity] without running the [onComplete] handlers, so [ifReady] runs again right away. */
	context(fn: Function)
	fun stop(entity: Entity) = fn.scoreboard {
		players {
			reset(entity.asScoreHolder(), timer.name)
		}
	}
}

/**
 * Registers a timer: its objective, and a tick function counting each running timer down and calling the [onComplete][TimerHandle.onComplete]
 * handlers of the ones reaching 0. [block] registers handlers right away.
 */
fun DataPack.registerTimer(timer: Timer, block: TimerHandle.() -> Unit = {}): TimerHandle {
	if (state(initializedTimers) { mutableSetOf() }.add(timer.name)) {
		val completeTag = FunctionTagArgument(OopConstants.timerCompleteTagName(timer.name), name)
		functionTag(completeTag.name)

		load(OopConstants.timerInitFunctionName(timer.name)) {
			scoreboard {
				objectives {
					add(timer.name, ScoreboardCriteria.DUMMY)
				}
			}
		}

		val complete = generatedFunction(OopConstants.timerCompleteFunctionPrefix(timer.name)) {
			scoreboard.players.reset(self(), timer.name)
			functionCommand(completeTag)
		}

		tick(OopConstants.timerTickFunctionName(timer.name)) {
			scoreboard {
				players {
					remove(allEntities { scores { score(timer.name, rangeOrIntStart(1)) } }, timer.name, 1)
				}
			}
			execute {
				asTarget(allEntities { scores { score(timer.name, rangeOrInt(0)) } })
				at(self())
				run { functionCommand(complete) }
			}
		}
	}

	return TimerHandle(timer, this).apply(block)
}

/** Creates and registers a timer from a name and duration, see [registerTimer]. */
fun DataPack.registerTimer(name: String, duration: TimeNumber = 100.ticks, block: TimerHandle.() -> Unit = {}) =
	registerTimer(Timer(name = name, duration = duration), block)
