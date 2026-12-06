---
root: .components.layouts.MarkdownLayout
title: "OOP Module: Gameplay Utilities for Datapacks"
nav-title: OOP Module
description: Overview of object-oriented gameplay utilities in the Kore OOP module - entities, teams, scoreboards, items, events, timers, spawners, and state machines.
keywords: minecraft, datapack, kore, oop, entity, player, commands, teams, scoreboard, items, events, cooldown, bossbar, effects, timer, spawner, gamestate
date-created: 2026-02-21
date-modified: 2026-12-06
routeOverride: /docs/oop/oop-utilities
---

# OOP Module

The OOP module provides high-level, object-oriented wrappers around Minecraft systems such as entities, teams,
scoreboards, timers, and gameplay state.
Each feature is documented on its own page - see the links below.

## Install this module

Add the `oop` artifact when you want object-oriented gameplay abstractions on top of the core Kore DSL.

```kotlin
dependencies {
  implementation("io.github.ayfri.kore:oop:{{kore.release}}")
}
```

Generated resource names for OOP-specific features are centralized in `OopConstants` so they're easy to find and
override.
Helper-specific generated names live in `HelpersConstants` inside the `helpers` module.

Utility-style features such as renderers, math helpers, raycasts, areas, state delegates, and VFX live in the
[`helpers` module](/docs/helpers/utilities).

## All Features

- **[Boss Bars](/docs/oop/boss-bars)** - Register, configure, and manage boss bars.
- **[Dynamic Strings](/docs/oop/dynamic-strings)** - NBT-backed string handles with a Kotlin-like API (substring, split, replace, trim, pad).
- **[Entities & Players](/docs/oop/entities-and-players)** - Create entities and players, execute helpers, batch
  commands, entity commands, entity effects, and [reusable spawner handles](/docs/oop/entities-and-players#spawners)
  for summoning mobs.
- **[Events](/docs/oop/events)** - Advancement-based event system for player and entity actions, plus
  [world events](/docs/oop/events#world-events) for tick, weather, day/night, and interval triggers.
- **[Game State Machine](/docs/oop/game-state-machine)** - Scoreboard-based state machine with transition helpers.
- **[Items](/docs/oop/items)** - Object-oriented item creation and spawning.
- **[OOP Scoreboards](/docs/oop/scoreboards)** - Objective management and per-entity score operations.
- **[Teams](/docs/oop/teams)** - Object-oriented team management with colors, collision rules, and nametag visibility.
- **[Timers & Cooldowns](/docs/oop/timers)** - Scoreboard-based timers with optional boss bar integration, and
  [cooldowns](/docs/oop/timers#cooldowns) that decrement every [tick](/docs/concepts/time).

## Why use `oop`

Choose the `oop` module when your datapack starts to revolve around reusable gameplay concepts rather than isolated
commands.

- **Entities and players** become named handles instead of repeated selectors.
- **Systems such as timers, cooldowns, boss bars, and spawners** generate their own supporting commands and objectives.
- **Your Kotlin code reads closer to gameplay intent**, which makes larger datapacks easier to maintain.

You do not have to go "all in": the OOP layer is meant to sit on top of Kore, not replace it.

## Typical workflow

Most OOP utilities follow a common structure:

1. **Register or declare** the gameplay object once (`team(...)`, `registerTimer(...)`, `registerSpawner(...)`,
   etc.).
2. **Let Kore generate** the supporting commands, objectives, or load/tick handlers.
3. **Use the handle in functions** with concise methods such as `player.giveEffect(...)`, `timer.start(...)`, or
   `spawner.spawn()`.

That workflow keeps setup centralized while leaving your gameplay functions focused on intent.

## Vanilla Kore vs OOP Kore

The OOP module wraps the low-level command DSL into object-oriented abstractions.
Here's a complete side-by-side comparison showing how the same mini-game setup looks with each approach.

### Vanilla Kore

```kotlin
dataPack("arena") {
	// --- Scoreboard objectives and teams ---
	function("setup") {
		scoreboard.objectives.add("kills", ScoreboardCriteria.DUMMY, textComponent("Kills"))
		scoreboard.objectives.add("game_state", ScoreboardCriteria.DUMMY)
		scoreboard.objectives.add("cooldown_dash", ScoreboardCriteria.DUMMY)
		teams.add("red")
		teams.modify("red") { color(FormattingColor.RED) }
		teams.modify("red") { collisionRule(CollisionRule.PUSH_OTHER_TEAMS) }
		teams.add("blue")
		teams.modify("blue") { color(FormattingColor.BLUE) }
		teams.modify("blue") { collisionRule(CollisionRule.PUSH_OTHER_TEAMS) }
	}

	// --- Player setup, selector rebuilt in each function ---
	function("join_red") {
		val player = allPlayers {
			limit = 1
			sort = Sort.NEAREST
		}
		teams.join("red", player)
		gamemode(Gamemode.SURVIVAL, player)
		effect(player) { give(Effects.SPEED, duration = 999999, amplifier = 1) }
		scoreboard.players.set(player, "kills", 0)
		scoreboard.players.set(player, "cooldown_dash", 0)
	}

	function("join_blue") {
		val player = allPlayers {
			limit = 1
			sort = Sort.NEAREST
		}
		teams.join("blue", player)
		gamemode(Gamemode.SURVIVAL, player)
		effect(player) { give(Effects.SPEED, duration = 999999, amplifier = 1) }
		scoreboard.players.set(player, "kills", 0)
		scoreboard.players.set(player, "cooldown_dash", 0)
	}

	// --- State transitions, tracked by hand on a fake player ---
	function("start_game") {
		scoreboard.players.set(literal("#game_state"), "game_state", 1)
		execute {
			asTarget(allPlayers())
			run {
				title(self(), TitleLocation.TITLE, textComponent("Game Started!", Color.GREEN) { bold = true })
			}
		}
	}

	// --- Cooldown, decremented manually every tick ---
	function("tick_cooldowns") {
		execute {
			ifCondition {
				score(allPlayers(), "cooldown_dash", rangeOrIntStart(1))
			}
			run {
				scoreboard.players.remove(allPlayers(), "cooldown_dash", 1)
			}
		}
	}

	// --- Spawning ---
	function("spawn_guardian") {
		summon(EntityTypes.IRON_GOLEM, vec3(0, 64, 0))
	}
}
```

### OOP Kore

```kotlin
dataPack("arena") {
	// --- Players as reusable objects ---
	val redPlayer = player("RedPlayer")
	val bluePlayer = player("BluePlayer")

	// --- Teams ---
	val redTeam = team("red")
	val blueTeam = team("blue")
	function("setup_teams") {
		redTeam.ensureExists()
		redTeam.setColor(FormattingColor.RED)
		redTeam.setCollisionRule(CollisionRule.PUSH_OTHER_TEAMS)
		blueTeam.ensureExists()
		blueTeam.setColor(FormattingColor.BLUE)
		blueTeam.setCollisionRule(CollisionRule.PUSH_OTHER_TEAMS)
	}

	// --- Scoreboard ---
	val kills = scoreboard("kills")

	// --- Cooldown, a timer whose tick function is generated for you ---
	val dashCooldown = registerTimer("dash", 3.seconds)

	// --- Game states ---
	val states = registerGameStates {
		state("lobby")
		state("running")
		state("finished")
	}

	// --- Spawner ---
	val guardian = registerSpawner("guardian", EntityTypes.IRON_GOLEM) {
		position = vec3(0, 64, 0)
	}

	// --- Player setup ---
	function("join_red") {
		redPlayer.joinTeam(redTeam)
		redPlayer.setGamemode(Gamemode.SURVIVAL)
		redPlayer.giveEffect(Effects.SPEED, duration = 999999, amplifier = 1)
		kills.getScore(redPlayer).set(0)
	}

	function("join_blue") {
		bluePlayer.joinTeam(blueTeam)
		bluePlayer.setGamemode(Gamemode.SURVIVAL)
		bluePlayer.giveEffect(Effects.SPEED, duration = 999999, amplifier = 1)
		kills.getScore(bluePlayer).set(0)
	}

	// --- State transition ---
	function("start_game") {
		states.transitionTo("running")
		redPlayer.showTitle(textComponent("Game Started!", Color.GREEN) { bold = true })
		bluePlayer.showTitle(textComponent("Game Started!", Color.GREEN) { bold = true })
	}

	// --- Spawning ---
	function("spawn_guardian") {
		guardian.spawn()
	}
}
```

### Key Differences

| Aspect                | Vanilla Kore                                                                    | OOP Kore                                                                     |
|-----------------------|---------------------------------------------------------------------------------|------------------------------------------------------------------------------|
| **Entity references** | Manual selectors (`allPlayers { ... }`) repeated everywhere                     | Named objects (`player("RedPlayer")`) reused across functions                |
| **Commands**          | Low-level calls like `scoreboard.players.set(...)`, `effect(...) { give(...) }` | Method calls on entities: `player.giveEffect(...)`, `player.joinTeam(...)`   |
| **Game state**        | Manual scoreboard objectives and raw `set` calls                                | `registerGameStates { state("running") }` + `states.transitionTo("running")` |
| **Cooldowns**         | Manual scoreboard decrement loops                                               | `registerTimer("dash", 3.seconds)` + `ifReady` - tick function generated     |
| **Spawning**          | Raw `summon(EntityTypes.X, pos)`                                                | `registerSpawner(...)` + `spawner.spawn()`                                   |
| **Boilerplate**       | Selector construction, objective registration, execute blocks                   | Handled internally by the OOP abstractions                                   |

The OOP module doesn't replace vanilla Kore - it builds on top of it.
You can freely mix both styles, using OOP utilities where they simplify your code and dropping to vanilla commands when
you need fine-grained control.
