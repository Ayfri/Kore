---
root: .components.layouts.MarkdownLayout
title: "Minecraft World Clocks: Custom Time Counters"
nav-title: World Clocks
description: Create custom world clocks in Kore datapacks. Define named time counters, time markers and timeCheck predicates, and control the /time command.
keywords: minecraft world_clock, timeCheck predicate, custom time system datapack, datapack timeline, time marker minecraft, kore world clock, dimension_type clock, datapack time command, minecraft time counter
date-created: 2026-06-16
date-modified: 2026-12-03
routeOverride: /docs/data-driven/world-clocks
---

# World Clocks

Minecraft's time system is built around **world clocks** - named counters that advance every tick.
Timelines animate environment attributes by reading from a clock. The `/time` command lets you
read and manipulate clocks at runtime. Time markers are named tick positions inside a timeline
that commands and predicates can reference.

All of these features are fully supported in Kore's type-safe Kotlin DSL.

---

## World Clock

A world clock is a data-driven resource with no properties. Its mere existence registers a named
ticker under `data/<namespace>/world_clock/<id>.json`.

```kotlin
val dayClock = dataPack.worldClock("day")
val seasonClock = dataPack.worldClock("season")
```

Each call registers the clock and returns a `WorldClockArgument` that you can pass to timelines,
dimension types, and `/time of` commands.

### File Structure

```
data/<namespace>/world_clock/<id>.json
```

The generated JSON is an empty object:

```json
{}
```

---

## Timelines

A timeline reads from a `WorldClockArgument`: the clock ticks, and the timeline drives environment attributes
forward from it. It is a separate resource that takes the clock as its required `clock` argument, and `timeline()` returns a
`TimelineArgument`.

```kotlin
val dayFog = dataPack.timeline("day_fog", clock = dayClock) {
	periodTicks = 24000

	track(EnvironmentAttributes.Visual.FOG_START_DISTANCE) {
		ease = Linear

		keyframe(0) { value(0.0f) }
		keyframe(12000) { value(100.0f) }
	}
}
```

See [Timelines](/docs/data-driven/timelines) for the tracks, keyframes and easing types.

---

## Time Markers

Time markers are named tick positions inside a timeline. Commands can target them with
`/time set <timeMarker>` to jump the clock to that exact position. They also serve as
human-readable labels for `/time query`. A timeline defines them with `timeMarker()`, see
[Timelines - Time Markers](/docs/data-driven/timelines#time-markers).

### Referencing a Time Marker in Commands

Use `TimeMarkerArgument` (or the `timeMarker()` factory) to pass a marker to `/time set`:

```kotlin
function("skip_to_summer") {
	time.set(timeMarker("summer", "mymod"))
}
```

```kotlin
function("skip_to_summer_on_clock") {
	time.of(seasonClock).set(timeMarker("summer", "mymod"))
}
```

---

## The `/time` Command

Kore's `time` DSL mirrors the full Minecraft `/time` command tree. Access it via the `time`
property on any `Function`:

```kotlin
function("my_func") {
	time.add(1000)
	time.set(TimePeriod.NOON)
	time.queryRepetitions(Timelines.DAY)
}
```

### Subcommands

| DSL call                       | Emitted command                    | Effect                                        |
|--------------------------------|------------------------------------|-----------------------------------------------|
| `time.add(1000)`               | `time add 1000`                    | Advance the default clock by 1000 ticks       |
| `time.add(1.days)`             | `time add 1d`                      | Advance by one full day                       |
| `time.pause()`                 | `time pause`                       | Freeze the default clock                      |
| `time.resume()`                | `time resume`                      | Unfreeze the default clock                    |
| `time.set(6000)`               | `time set 6000`                    | Jump to tick 6000                             |
| `time.set(TimePeriod.NOON)`    | `time set noon`                    | Jump to noon                                  |
| `time.set(marker)`             | `time set <ns>:<name>`             | Jump to a named time marker                   |
| `time.query(timeline)`         | `time query <ns>:<timeline>`       | Output progress through a timeline            |
| `time.queryRepetitions(tl)`    | `time query <ns>:<tl> repetition`  | Output how many times the timeline has looped |
| `time.queryTime()`             | `time query time`                  | Output the total ticks of the clock           |
| `time.queryGameTime()`         | `time query gametime`              | Output the ticks the world has run for        |
| `time.rate(2.0f)`              | `time rate 2`                      | Run the day-night cycle twice as fast         |

### Targeting a Specific Clock with `time.of(clock)`

When your datapack defines multiple world clocks, use `time.of(clock)` to scope every
subcommand to that specific clock:

```kotlin
function("advance_season") {
	time.of(seasonClock).add(6000)
	time.of(seasonClock).set(timeMarker("summer", "mymod"))
	time.of(seasonClock).queryRepetitions(Timelines.DAY)
}
```

Or use the builder form to avoid repeating `of(seasonClock)`:

```kotlin
function("advance_season") {
	val seasonTime = time.of(seasonClock)
	seasonTime.add(6000)
	seasonTime.queryRepetitions(Timelines.DAY)
}
```

`time.of(clock)` returns a `TimeWithClock` instance. It supports the same `add`, `pause`,
`resume`, `set`, `query`, `queryRepetitions`, `queryTime` and `rate` methods as the default `Time` DSL. `queryGameTime` isn't
possible on a clock because the game time belongs to the world, not to a clock.

---

## `timeCheck` Predicate Condition

The `timeCheck` condition passes when the time of a world clock falls within a specified range of ticks.
The `clock` parameter is mandatory and selects which clock is queried. The range is an `IntRange`, a single tick value, or
an `intRange(...)` whose bounds are [int providers](/docs/data-driven/loot-tables#context-providers).

```kotlin
predicate("is_daytime") {
	timeCheck(WorldClocks.OVERWORLD, 0..12000)
}
```

Pass a `period` to apply a modulo first - useful for checking time within a repeating sub-cycle:

```kotlin
predicate("is_second_quarter") {
	timeCheck(WorldClocks.OVERWORLD, 6000..12000, period = 24000)
}
```

Custom clocks work the same way:

```kotlin
predicate("is_summer") {
	timeCheck(seasonClock, 24000..48000)
}
```

See [Predicates](/docs/data-driven/predicates) for the full condition reference.

---

## `defaultClock` in Dimension Type

`DimensionType` has an optional `defaultClock` field that selects which world clock drives the
dimension's default time-dependent behaviour (sunrise/sunset, mob spawning light threshold, etc.).
When omitted, the standard overworld day clock is used.

```kotlin
dataPack.dimensionType("twilight_dimension") {
	defaultClock = dayClock
	hasSkylight = true
	logicalHeight = 256
	infiniburn = listOf(Tags.Block.INFINIBURN_OVERWORLD)
	minY = -64
	height = 384
	monsterSpawnBlockLightLimit = 0
	monsterSpawnLightLevel(0)
}
```

See [Dimensions](/docs/data-driven/worldgen/dimensions) for the full `DimensionType` reference.

---

## Complete Example

The following snippet wires together all the concepts in this guide:

```kotlin
dataPack("my_mod") {
	// 1. Register a custom clock
	val season = worldClock("season")

	// 2. Build a timeline driven by that clock
	timeline("seasons", clock = season) {
		periodTicks = 96000

		timeMarker("spring", ticks = 0, showInCommands = true)
		timeMarker("summer", ticks = 24000, showInCommands = true)
		timeMarker("autumn", ticks = 48000, showInCommands = true)
		timeMarker("winter", ticks = 72000, showInCommands = true)

		track(EnvironmentAttributes.Visual.FOG_END_DISTANCE) {
			ease = InOutSine
			keyframe(0) { value(200.0f) }
			keyframe(24000) { value(300.0f) }
			keyframe(48000) { value(200.0f) }
			keyframe(72000) { value(80.0f) }
		}
	}

	// 3. Wire the clock to a custom dimension
	val dimType = dimensionType("my_dimension_type") {
		defaultClock = season
		hasSkylight = true
		logicalHeight = 256
		infiniburn = listOf(Tags.Block.INFINIBURN_OVERWORLD)
		minY = -64
		height = 384
		monsterSpawnBlockLightLimit = 0
		monsterSpawnLightLevel(0)
	}

	// 4. Predicate: is it currently summer?
	predicate("is_summer") {
		timeCheck(season, 24000..48000)
	}

	// 5. Command: skip to winter
	function("skip_to_winter") {
		time.of(season).set(timeMarker("winter", "my_mod"))
	}

	// 6. Command: advance the season clock
	function("tick_season") {
		time.of(season).add(1)
		time.of(season).queryRepetitions(Timelines.DAY)
	}
}
```

---

## See Also

- [Timelines](/docs/data-driven/timelines) - detailed track, keyframe, and easing reference
- [Predicates](/docs/data-driven/predicates) - all available predicate conditions including `timeCheck`
- [Dimensions](/docs/data-driven/worldgen/dimensions) - `DimensionType` and the dimensions using a clock
- [Environment Attributes](/docs/data-driven/worldgen/environment-attributes) - attributes available in timeline tracks

### External Resources

- [Minecraft Wiki: World clock](https://minecraft.wiki/w/World_clock)
- [Minecraft Wiki: Timeline](https://minecraft.wiki/w/Timeline)
- [Minecraft Wiki: Commands/time](https://minecraft.wiki/w/Commands/time)
- [Minecraft Wiki: Predicate - time_check](https://minecraft.wiki/w/Predicate#time_check)
