---
root: .components.layouts.MarkdownLayout
title: "Minecraft Datapack Raycasts: Steps and Hit Callbacks"
nav-title: Raycasts
description: Recursive raycast system with the Kore helpers module - step-based raycasting with block hit, max distance, and per-step callbacks.
keywords: minecraft, datapack, kore, helpers, raycast, ray, block, hit, step, recursive
date-created: 2026-03-03
date-modified: 2026-11-11
routeOverride: /docs/helpers/raycasts
---

# Raycasts

Raycasts generate a set of recursive functions that step forward from the entity's eyes until they hit a block (any
block outside `#minecraft:air`, so cave air doesn't stop them) or reach their maximum number of steps. Each step is a local-coordinate [`execute positioned`](https://minecraft.wiki/w/Commands/execute) call, so
precision scales with the step size.

They are ideal for "look at" interactions, custom tools, line-of-sight checks, or visual debugging because the helper
pre-builds the recursive command chain for you.

> [!FOOTPRINT]
> - **Objectives:** `kore_raycast`, shared by every ray.
> - **Storage:** none.
> - **Entities:** none. The caster carries the `kore_raycasting` tag while its ray runs, removed on hit or at max distance.
> - **Forceloaded chunks:** none.
> - **Every tick:** no, a cast runs within the tick it starts in.
> - **Load and files:** `kore_raycast_init` creates the objective, and each ray gets `raycast_<name>_start`, `_step` and `_hit`, plus `_max` with `onMaxDistance`.

## API overview

The helper is centered around two entry points:

- `raycast { ... }` - builds a fresh `RaycastConfig` inline.
- `raycast(config)` - reuses an already configured `RaycastConfig` instance.

The generated `RaycastHandle` exposes a single `cast()` method that launches the raycast from the current function
context.

`RaycastConfig` defaults:

- `name = "raycast"`: two rays need different names, a second ray with the same name and other callbacks throws
- `maxDistance = 100`: a number of steps, so 50 blocks at the default `step`
- `step = 0.5`
- `onHitBlock = {}`
- `onStep = null`
- `onMaxDistance = null`

## DSL builder

```kotlin
val ray = raycast {
	name = "my_ray"
	maxDistance = 50
	step = 0.5
	onHitBlock = { say("Hit!") }
	onMaxDistance = { say("Too far!") }
	onStep = { particle(Particles.FLAME, vec3()) }
}

function("use_ray") {
	with(ray) { cast() }
}
```

Here is a complete pack, the [raycast example](/playground#example=raycast) of the playground, with a raycast drawing particles, and the commands Kore generates for it:

{{{ .components.doc.RaycastExample }}}

## Callback lifecycle

- `onStep` runs for every successful step before the ray stops.
- `onHitBlock` runs when the next step collides with a block.
- `onMaxDistance` runs when the ray reaches the configured limit without hitting anything.

If `onMaxDistance` is omitted, the ray quietly removes its internal tag when it reaches the limit, so the generated
functions stop recursing without firing a fallback callback.

This makes it easy to keep gameplay logic explicit: particles can live in `onStep`, impact logic in `onHitBlock`, and
fallback behavior in `onMaxDistance`.

## Practical usage pattern

```kotlin
val scanner = raycast {
	name = "scanner"
	maxDistance = 24
	step = 0.25
	onStep = { particle(Particles.END_ROD, vec3()) }
	onHitBlock = { say("Target acquired") }
	onMaxDistance = { say("No target found") }
}

function("scan_once") {
	with(scanner) { cast() }
}
```

The callbacks are plain function bodies, so a step can draw any [particle option](/docs/commands/commands#particle-options), a colored
dust beam for instance:

```kotlin
onStep = { particle(dustParticle(rgb(0x55FFFF), 0.5f), vec3()) }
```

```mcfunction
particle minecraft:dust{color:5636095,scale:0.5f} ~ ~ ~
```

For precise interaction beams, prefer a smaller `step`; for cheaper "good enough" scans, use a larger one.

The step value is measured in blocks and is applied through a local-position offset, so smaller values increase
precision while also generating more recursive calls.

## See also

- [Areas](/docs/helpers/area) - Define spatial zones that complement what a ray can detect or trigger.
- [Particle Shapes](/docs/helpers/vfx-particles) - Use particles inside `onStep` for visual debugging or beam effects.
- [Entities & Players](/docs/oop/entities-and-players) - Execute raycasts from player or mob contexts with reusable
  selectors.
