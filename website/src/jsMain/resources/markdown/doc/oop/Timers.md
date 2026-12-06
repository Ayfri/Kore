---
root: .components.layouts.MarkdownLayout
title: Minecraft Timers and Cooldowns on Scoreboards
nav-title: Timers & Cooldowns
description: Scoreboard-based timers and cooldowns with Kore's OOP module. Countdown and boss bar timers, tick schedules and per-entity cooldowns.
keywords: timer datapack, minecraft timer, datapack timer, scoreboard timer, countdown timer, minecraft cooldown, cooldown datapack, ability cooldown, boss bar timer, tick timer, kore timer, kore cooldown, datapack schedule
date-created: 2026-03-03
date-modified: 2026-12-06
routeOverride: /docs/oop/timers
---

# Timers and Cooldowns

Timers and cooldowns are both built on a [scoreboard objective](https://minecraft.wiki/w/Scoreboard) that changes by one
every [tick](/docs/concepts/time), and both are reusable for several entities without hand-writing the tick logic.

- A **timer** counts down from its duration for each entity it is started on, and runs its `onComplete` handlers as that
  entity when it reaches 0. Pick it for round timers, capture phases, delayed rewards, warmups, or any mechanic that
  should complete after a predictable amount of ticks.
- A **cooldown** counts down from its duration to 0 and answers "ready or not" for each entity. Pick it for abilities,
  interactions, item usage limits, or any mechanic that should be reusable once the delay has passed.

Durations are expressed as [`TimeNumber`](/docs/concepts/time) values - `5.seconds`, `200.ticks`, `2.seconds`, `40.ticks`, etc.

## Timers

> [!FOOTPRINT]
> - **Objectives:** one per timer, named after it, holding the ticks left.
> - **Storage:** none.
> - **Entities:** none.
> - **Forceloaded chunks:** none.
> - **Every tick:** `timer_<name>_tick` removes 1 from every running timer and calls `timer_<name>_complete` as and at each entity reaching 0, and `registerTimerWithBossBar` adds `timer_<name>_bar_tick`, which copies the timer into the boss bar.
> - **Load and files:** `timer_<name>_init` creates the objective, `onComplete` blocks become functions listed in `#<pack>:timer_<name>_on_complete`, and `registerTimerWithBossBar` adds the boss bar `<pack>:<name>_bar`.

Register the timer and its handlers once, then start and stop it from your functions:

```kotlin
val round = registerTimer("round", 5.seconds) {
	onComplete { say("Time's up!") }  // runs as and at the player whose timer ended
}

function("round_start") { round.start(player) }
function("round_cancel") { round.stop(player) }
```

Every tick, the timer counts down and calls the handlers of the entities reaching 0, after clearing their score:

```mcfunction
# timer_round_tick
scoreboard players remove @e[scores={round=1..}] round 1
execute as @e[scores={round=0}] at @s run function my_pack:generated_scopes/timer_round_complete

# generated_scopes/timer_round_complete
scoreboard players reset @s round
function #my_pack:timer_round_on_complete
```

| Function                    | Description                                                                         |
|-----------------------------|-------------------------------------------------------------------------------------|
| `start(entity, duration?)`  | Sets the ticks left to the timer's duration, or to `duration`, restarting it        |
| `stop(entity)`              | Clears the score, the handlers don't run                                            |
| `onComplete { }`            | Adds a handler, also callable later on the handle; it can `start` the timer again   |

An offline player leaves `@e`, so their timer pauses until they come back.

### Timer with Boss Bar

Combines a timer with an auto-managed boss bar:

```kotlin
val timedBar = registerTimerWithBossBar("boss_timer", 10.seconds) {
	color = BossBarColor.GREEN
	style = BossBarStyle.NOTCHED_20
}

timedBar.onComplete { say("Boss round over!") }

function("boss_round") {
	timedBar.start(player)  // starts the timer and shows the bar to the player
}
```

The bar starts full and empties as the timer counts down, then hides itself when the timer completes. Its max is the
duration in ticks, and every tick copies the timer score into the bar:

```mcfunction
execute as @e[limit=1,scores={boss_timer=0..}] store result bossbar my_pack:boss_timer_bar value run scoreboard players get @s boss_timer
```

One bar shows one timer: when several entities run the same timer at once, the bar follows one of them. Register a
timer per entity, or per team, to show each its own bar.

Here is a complete pack, the [timer boss bar example](/playground#example=timer-boss-bar) of the playground, with a round timer shown on a boss bar, and the files Kore generates for it:

{{{ .components.doc.TimerBossBarExample }}}

## Cooldowns

Cooldowns use a scoreboard objective that decrements every tick.
When the score reaches 0 the cooldown is ready.

> [!FOOTPRINT]
> - **Objectives:** one per cooldown, named after it.
> - **Storage:** none.
> - **Entities:** none.
> - **Forceloaded chunks:** none.
> - **Every tick:** `cooldown_<name>_tick` removes 1 from every entity above 0.
> - **Load and files:** `cooldown_<name>_init` creates the objective. Each `ifReady` block becomes a `cooldown_<name>_ready_<hash>` function.

### Registering a cooldown

```kotlin
val cd = registerCooldown("attack_cd", 2.seconds)
```

This generates:

- A **load function** that creates the scoreboard objective.
- A **tick function** that decrements the score of every entity with a score ≥ 1, players or not.

### Typical usage pattern

```kotlin
function("dash_skill") {
	with(cd) {
		ifReady(player) {
			say("Dash!")
		}
	}
}

function("dash_hit") {
	cd.start(player)
}
```

This split keeps the "can I use it?" check separate from the event or action that actually starts the cooldown.

Here is a complete pack, the [cooldowns example](/playground#example=cooldowns) of the playground, with a dash ability on a cooldown, and the files Kore generates for it:

{{{ .components.doc.CooldownsExample }}}

### Function reference

| Function  | Description                                                                                       |
|-----------|---------------------------------------------------------------------------------------------------|
| `start`   | Set the entity score to the configured duration                                                   |
| `ifReady` | Run a block when the cooldown isn't counting down, a never started one included, then restart it |
| `reset`   | Force the cooldown back to `0`                                                                    |
| tick hook | Auto-generated function that decrements active cooldown scores                                    |

## See also

- [Time Units](/docs/concepts/time) - The `TimeNumber` values used for durations.
- [Events](/docs/oop/events) - Start or reset cooldowns and timers from gameplay triggers such as clicks, kills, or item use.
- [State Delegates](/docs/helpers/state-delegates) - Reduce scoreboard boilerplate in adjacent stateful systems.
