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
- A **cooldown** is a timer used through `ifReady`, answering "ready or not" for each entity. Pick it for abilities,
  interactions, item usage limits, or any mechanic that should be reusable once the delay has passed.

Durations are expressed as [`TimeNumber`](/docs/concepts/time) values - `5.seconds`, `200.ticks`, `2.seconds`, `40.ticks`, etc.

## Timers

> [!FOOTPRINT]
> - **Objectives:** one per timer, named after it, holding the ticks left.
> - **Storage:** none.
> - **Entities:** none.
> - **Forceloaded chunks:** none.
> - **Every tick:** `timer_<name>_tick` removes 1 from every running timer and calls `timer_<name>_complete` as and at each entity reaching 0, and `registerTimerWithBossBar` adds `timer_<name>_bar_tick`, which copies the timer into the boss bar.
> - **Load and files:** `timer_<name>_init` creates the objective, `onComplete` blocks become functions listed in `#<pack>:timer_<name>_on_complete`, each `ifReady` block a `timer_<name>_ready_<hash>` function, and `registerTimerWithBossBar` adds the boss bar `<pack>:<name>_bar`.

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

| Function                   | Description                                                                              |
|----------------------------|------------------------------------------------------------------------------------------|
| `start(entity, duration?)` | Sets the ticks left to the timer's duration, or to `duration`, restarting it             |
| `stop(entity)`             | Clears the score, the handlers don't run                                                 |
| `ifReady(entity) { }`      | Runs the block when the timer isn't running, then starts it, see [Cooldowns](#cooldowns) |
| `onComplete { }`           | Adds a handler, also callable later on the handle; it can `start` the timer again        |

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

A cooldown is a timer used through `ifReady`: the block runs only when the timer isn't running for the entity, a never
started one included, then starts it. `stop` makes it ready again right away.

```kotlin
val dash = registerTimer("dash_cd", 2.seconds)

function("dash_skill") {
	dash.ifReady(player) { say("Dash!") }  // runs, then blocks the next 2 seconds
}

function("dash_refill") {
	dash.stop(player)  // ready again
}
```

```mcfunction
# dash_skill
execute unless score @e[limit=1,name=Steve,type=minecraft:player] dash_cd matches 1.. run function my_pack:generated_scopes/timer_dash_cd_ready_<hash>

# generated_scopes/timer_dash_cd_ready_<hash>
say Dash!
scoreboard players set @e[limit=1,name=Steve,type=minecraft:player] dash_cd 40
```

For an entity matching several entities, such as a team, the whole group has to be ready. Each `ifReady` block becomes
a `timer_<name>_ready_<hash>` function, and the timer keeps its tick function, so the completion check of the
[timer](#timers) also runs every tick: one more `execute as @e[scores=...]` per cooldown, and `onComplete` handlers
run when the cooldown ends.

Here is a complete pack, the [cooldowns example](/playground#example=cooldowns) of the playground, with a dash ability on a cooldown, and the files Kore generates for it:

{{{ .components.doc.CooldownsExample }}}

## See also

- [Time Units](/docs/concepts/time) - The `TimeNumber` values used for durations.
- [Events](/docs/oop/events) - Start or reset cooldowns and timers from gameplay triggers such as clicks, kills, or item use.
- [State Delegates](/docs/helpers/state-delegates) - Reduce scoreboard boilerplate in adjacent stateful systems.
