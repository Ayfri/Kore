package io.github.ayfri.kore.gamestate

import io.github.ayfri.kore.cooldown.CooldownHandle
import io.github.ayfri.kore.entities.Entity
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.spawner.SpawnerHandle
import io.github.ayfri.kore.timer.Timer
import io.github.ayfri.kore.timer.TimerHandle

/** Switches to [stateName] only when [cooldown] is ready for [entity], then restarts it, so the transition can't be spammed. */
context(fn: Function)
fun GameStateManager.transitionWithCooldown(stateName: String, cooldown: TimerHandle, entity: Entity) =
	cooldown.ifReady(entity) { transitionTo(stateName) }

@Suppress("DEPRECATION")
@Deprecated(
	"Register the cooldown with `registerTimer`, this call stays the same on the timer handle. Removed in the Kore releases for Minecraft 26.4 and later, 2.29 is the last version with it.",
)
context(fn: Function)
fun GameStateManager.transitionWithCooldown(stateName: String, cooldown: CooldownHandle, entity: Entity) =
	transitionWithCooldown(stateName, TimerHandle(Timer(cooldown.cooldown.duration, cooldown.cooldown.name), fn.datapack), entity)

context(fn: Function)
fun GameStateManager.whenStateSpawn(stateName: String, spawner: SpawnerHandle, count: Int = 1) {
	whenState(stateName) {
		spawner.spawnMultiple(count)
	}
}

context(fn: Function)
fun GameStateManager.whenStateStartTimer(stateName: String, timer: TimerHandle, entity: Entity) {
	whenState(stateName) {
		timer.start(entity)
	}
}
