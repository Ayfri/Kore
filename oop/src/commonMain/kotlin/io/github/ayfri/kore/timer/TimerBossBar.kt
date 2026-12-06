package io.github.ayfri.kore.timer

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.OopConstants
import io.github.ayfri.kore.arguments.numbers.TimeNumber
import io.github.ayfri.kore.arguments.numbers.ranges.rangeOrIntStart
import io.github.ayfri.kore.arguments.scores.score
import io.github.ayfri.kore.arguments.selector.scores
import io.github.ayfri.kore.arguments.types.literals.allEntities
import io.github.ayfri.kore.arguments.types.literals.self
import io.github.ayfri.kore.bossbar.BossBarConfig
import io.github.ayfri.kore.bossbar.BossBarHandle
import io.github.ayfri.kore.bossbar.registerBossBar
import io.github.ayfri.kore.commands.execute.execute
import io.github.ayfri.kore.commands.scoreboard.scoreboard
import io.github.ayfri.kore.entities.Entity
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.functions.tick

/** Couples a [TimerHandle] with a matching [BossBarHandle] for UI feedback. */
data class TimerWithBossBar(
	/** The timer driving the progression. */
	val timer: TimerHandle,
	/** The boss bar mirroring the timer state to players. */
	val bossBar: BossBarHandle,
)

/** Starts the timer and shows its boss bar to the provided entity. */
context(fn: Function)
fun TimerWithBossBar.start(entity: Entity) {
	timer.start(entity)
	bossBar.show()
	bossBar.setPlayers(entity)
}

/** Stops the timer and hides its boss bar. */
context(fn: Function)
fun TimerWithBossBar.stop(entity: Entity) {
	timer.stop(entity)
	bossBar.hide()
}

/** Runs [block] as and at each entity whose timer reaches 0, see [TimerHandle.onComplete]. The boss bar hides by itself. */
fun TimerWithBossBar.onComplete(block: Function.() -> Unit) = timer.onComplete(block)

/** Registers a timer and a boss bar emptying as it counts down, hidden when it completes. */
fun DataPack.registerTimerWithBossBar(
	name: String,
	duration: TimeNumber,
	bossBarConfig: BossBarConfig.() -> Unit = {},
): TimerWithBossBar {
	val timer = registerTimer(name, duration)
	val bar = registerBossBar("${name}_bar", this.name) {
		max = duration.wholeTicks()
		value = duration.wholeTicks()
		bossBarConfig()
	}
	timer.onComplete { bar.hide() }
	tick(OopConstants.timerBarTickFunctionName(name)) {
		execute {
			asTarget(allEntities(true) { scores { score(name, rangeOrIntStart(0)) } })
			storeResult { bossBarValue(bar.argument.asId()) }
			run { scoreboard.players.get(self(), name) }
		}
	}
	return TimerWithBossBar(timer, bar)
}
