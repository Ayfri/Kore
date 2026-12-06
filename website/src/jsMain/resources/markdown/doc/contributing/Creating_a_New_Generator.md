---
root: .components.layouts.MarkdownLayout
title: Create a New Kore Generator, Step by Step
nav-title: "Creating a New Generator"
description: Step-by-step contributor guide for adding a new data-driven generator to Kore, from model and registration to tests and documentation.
keywords: contributing, datapack, generator, kore, patterns, tests
date-created: 2026-04-15
date-modified: 2026-11-11
routeOverride: /docs/contributing/creating-a-new-generator
---

# Contributing: Creating a New Generator

This page is the end-to-end recipe for adding a new data-driven generator in `kore`.

The examples below use a *fictional* `custom_reward` resource so the shape stays easy to transpose to real Minecraft
schemas.

## 1) Start from the closest existing feature

Before creating files, pick the nearest generator already in Kore and mirror its structure.

Good references, in alphabetical order:

- [`DamageType`](https://github.com/ayfri/kore/blob/master/kore/src/commonMain/kotlin/io/github/ayfri/kore/features/damagetypes/DamageType.kt)
- [`Instrument`](https://github.com/ayfri/kore/blob/master/kore/src/commonMain/kotlin/io/github/ayfri/kore/features/instruments/Instrument.kt)
- [`PaintingVariant`](https://github.com/ayfri/kore/blob/master/kore/src/commonMain/kotlin/io/github/ayfri/kore/features/paintingvariant/PaintingVariant.kt)

What you want to mirror:

- `DataPack` registration.
- `DataPack` extension function.
- `Generator` inheritance and path behavior.
- Package layout.
- Test shape.

If the feature needs a brand-new registry argument type, add it through the generation pipeline first - see
[Contributing: The Generation Pipeline](/docs/contributing/generation-pipeline). Do **not** hand-edit
`kore/src/commonMain/kotlin/io/github/ayfri/kore/generated` or `build/generated/...`.

## 2) Create the feature class

Place the feature in the matching package under `kore/src/commonMain/kotlin/io/github/ayfri/kore/features/...`.

```kotlin
package io.github.ayfri.kore.features.customrewards

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.Generator
import io.github.ayfri.kore.arguments.chatcomponents.ChatComponents
import io.github.ayfri.kore.arguments.chatcomponents.textComponent
import io.github.ayfri.kore.generated.arguments.types.LootTableArgument
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
data class CustomReward(
	@Transient
	override var fileName: String = "starter_kit",
	var displayName: ChatComponents = textComponent(),
	var lootTable: LootTableArgument,
	var cooldown: Int = 0,
) : Generator("custom_reward") {
	override fun generateJson(dataPack: DataPack) = dataPack.jsonEncoder.encodeToString(this)
}
```

Checklist for the class itself:

- Extend [`Generator`](https://github.com/ayfri/kore/blob/master/kore/src/commonMain/kotlin/io/github/ayfri/kore/Generator.kt) with the correct `resourceFolder`.
- Keep `generateJson(dataPack)` thin and delegate to the shared encoder when the structure is straightforward.
  `generateJsonElement(dataPack)` returns the same content as a `JsonElement`, parsed from `generateJson` by default:
  override it only when the generator builds a `JsonElement` anyway.
- Mark `fileName` as `@Transient`.
- Make the feature `@Serializable`.
- Only override `getPathFromDataDir(...)` when the resource path is genuinely special.

## 3) Register the generator in `DataPack`

Add the new list in [`DataPack.kt`](https://github.com/ayfri/kore/blob/master/kore/src/commonMain/kotlin/io/github/ayfri/kore/DataPack.kt), in alphabetical order with the other registered generators.

```kotlin
val customRewards = registerGenerator<CustomReward>()
```

This is what makes the feature participate in the normal datapack generation lifecycle.

## 4) Add the `DataPack` extension function

The extension function is the public builder entry point.

```kotlin
fun DataPack.customReward(
	fileName: String = "starter_kit",
	lootTable: LootTableArgument,
	displayName: ChatComponents = textComponent(),
	cooldown: Int = 0,
	init: CustomReward.() -> Unit = {},
): CustomRewardArgument {
	val customReward = CustomReward(fileName, displayName, lootTable, cooldown).apply(init)
	return register(customRewards, customReward, CustomRewardArgument.Companion::invoke)
}
```

Keep it consistent with the rest of Kore:

- Instantiate the feature once and apply `init` last.
- Pass it to `register`, which adds it to the registered list and returns the typed argument built from the final file name and namespace, so a block renaming the file still returns the right id.

If the resource can be referenced by tags, preserve the corresponding `*OrTagArgument` pattern as well.

## 5) Reuse serializers and argument types

Before adding custom serialization logic, check [Contributing: Architecture and Patterns](/docs/contributing/architecture-and-patterns).

In practice, the decision order is:

1. Reuse an existing serializer.
2. Reshape the model if that makes an existing serializer work.
3. Add a new serializer only when the first two options fail.

This keeps JSON output aligned with the rest of Kore instead of creating one-off conventions.

## 6) Add tests immediately

Generator changes in `kore` should ship with targeted tests under [
`kore/src/commonTest/kotlin/io/github/ayfri/kore`](https://github.com/ayfri/kore/tree/master/kore/src/commonTest/kotlin/io/github/ayfri/kore).

For a simple resource, the test usually follows this shape:

```kotlin
package io.github.ayfri.kore.features

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.assertions.assertsIs
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.features.customrewards.customReward
import io.github.ayfri.kore.generated.LootTables
import io.github.ayfri.kore.utils.pretty
import io.kotest.core.spec.style.FunSpec

fun DataPack.customRewardTests() {
	customReward("starter_kit", lootTable = LootTables.Chests.SPAWN_BONUS_CHEST) {
		cooldown = 200
	}

	customRewards.last() assertsIs """
		{
			"display_name": "",
			"loot_table": "minecraft:chests/spawn_bonus_chest",
			"cooldown": 200
		}
	""".trimIndent()
}

class CustomRewardTests : FunSpec({
	test("custom reward") {
		dataPack("custom_reward") {
			pretty()
			customRewardTests()
		}
	}
})
```

`assertsIs` checks right away, so this runs on the JVM and on JS. To also check the written files, the JVM-only
`testDataPack(...)` and `assertGeneratorsGenerated()` of `common-tests` go in a `jvmTest` spec, with `generate()` last.

At minimum, validate:

- Edge cases or regressions specific to the feature.
- The emitted JSON shape.
- The generated file path.

## 7) Update documentation in the same PR

Every user-visible feature needs docs under [`website/src/jsMain/resources/markdown/doc`](https://github.com/ayfri/kore/tree/master/website/src/jsMain/resources/markdown/doc).

Typical documentation work includes:

- A contributor note when the implementation pattern is non-obvious.
- A user-facing usage page when the feature becomes public API.
- Updated links from entry pages when navigation changes.

For page placement, routing, and required frontmatter keys, reuse the documentation contract described
in [Contributing: Architecture and Patterns](/docs/contributing/architecture-and-patterns).

## 8) Validate before opening the PR

For `kore` changes, the baseline check is the JVM test of the class you wrote (`kore` is a Kotlin Multiplatform module, so
there is no plain `test` task):

```bash
./gradlew :kore:jvmTest --tests io.github.ayfri.kore.features.CustomRewardTests
```

Run `./gradlew testAll` before opening the PR to cover every module on every target.

Before opening the PR, verify that:

- `DataPack` registration remains alphabetically ordered.
- Docs reflect the final API shape.
- No generated file was hand-edited.
- Tests cover the feature.

## 9) Done checklist

You are usually done when the feature includes all of the following:

- A `DataPack` extension function returning the typed argument.
- A `DataPack` registration entry.
- A `Generator` subclass with the correct path behavior.
- Documentation updates in `website/.../markdown/doc`.
- Tests in `kore/src/commonTest`.

## See also

- [Contributing: Architecture and Patterns](/docs/contributing/architecture-and-patterns)
- [Contributing: Contributing](/docs/contributing/contributing)
- [Contributing: The Generation Pipeline](/docs/contributing/generation-pipeline)
