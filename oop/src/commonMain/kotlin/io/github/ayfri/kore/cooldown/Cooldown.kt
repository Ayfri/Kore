@file:Suppress("DEPRECATION")

package io.github.ayfri.kore.cooldown

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.arguments.numbers.TimeNumber
import io.github.ayfri.kore.arguments.numbers.ticks
import io.github.ayfri.kore.entities.Entity
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.timer.Timer
import io.github.ayfri.kore.timer.TimerHandle
import io.github.ayfri.kore.timer.registerTimer

/** Describes a scoreboard-backed cooldown identified by [name] and measured with [duration]. */
@Deprecated(
	"A cooldown is a timer. Removed in the Kore releases for Minecraft 26.4 and later, 2.29 is the last version with it.",
	ReplaceWith("Timer(duration, name)", "io.github.ayfri.kore.timer.Timer"),
)
data class Cooldown(
	val duration: TimeNumber = 20.ticks,
	val name: String,
)

/** Exposes helper operations for a registered [Cooldown], each one forwarding to its [TimerHandle]. */
@Deprecated(
	"A cooldown is a timer. Removed in the Kore releases for Minecraft 26.4 and later, 2.29 is the last version with it.",
	ReplaceWith("TimerHandle", "io.github.ayfri.kore.timer.TimerHandle"),
)
data class CooldownHandle(val cooldown: Cooldown) {
	context(fn: Function)
	private fun timer() = TimerHandle(Timer(cooldown.duration, cooldown.name), fn.datapack)

	@Deprecated(
		"Register the cooldown with `registerTimer`, this call stays the same on the timer handle. Removed in the Kore releases for Minecraft 26.4 and later, 2.29 is the last version with it.",
	)
	context(fn: Function)
	fun ifReady(entity: Entity, block: Function.() -> Unit) = timer().ifReady(entity, block)

	@Deprecated(
		"A cooldown is a timer, stopping it makes it ready. Removed in the Kore releases for Minecraft 26.4 and later, 2.29 is the last version with it.",
		ReplaceWith("stop(entity)"),
	)
	context(fn: Function)
	fun reset(entity: Entity) = timer().stop(entity)

	@Deprecated(
		"Register the cooldown with `registerTimer`, this call stays the same on the timer handle. Removed in the Kore releases for Minecraft 26.4 and later, 2.29 is the last version with it.",
	)
	context(fn: Function)
	fun start(entity: Entity) = timer().start(entity)
}

@Deprecated(
	"A cooldown is a timer. Removed in the Kore releases for Minecraft 26.4 and later, 2.29 is the last version with it.",
	ReplaceWith("registerTimer(Timer(cooldown.duration, cooldown.name))", "io.github.ayfri.kore.timer.Timer", "io.github.ayfri.kore.timer.registerTimer"),
)
fun DataPack.registerCooldown(cooldown: Cooldown): CooldownHandle {
	registerTimer(Timer(cooldown.duration, cooldown.name))
	return CooldownHandle(cooldown)
}

@Deprecated(
	"A cooldown is a timer. Removed in the Kore releases for Minecraft 26.4 and later, 2.29 is the last version with it.",
	ReplaceWith("registerTimer(name, duration)", "io.github.ayfri.kore.timer.registerTimer"),
)
fun DataPack.registerCooldown(name: String, duration: TimeNumber = 20.ticks) =
	registerCooldown(Cooldown(name = name, duration = duration))
