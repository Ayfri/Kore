---
root: .components.layouts.MarkdownLayout
title: Datapack Validation for Missing Functions and Tags
nav-title: Validation
description: Kore checks your datapack before writing it and fails the build on a mistyped command, a missing function or a broken tag, instead of letting the game skip it.
keywords: kore validation, datapack validation, minecraft datapack errors, mcfunction syntax check, undefined function, broken function tag, mcfunction macro, datapack linter, validate datapack
date-created: 2026-12-02
date-modified: 2026-12-03
routeOverride: /docs/guides/validation
---

# Pack validation

A typo in a function id doesn't stop a datapack from loading: the game skips the command and the feature silently does
nothing. Kore catches it when the pack is written:

```kotlin
dataPack("my_pack") {
	function("main") {
		function("mian") // typo
	}
}.generate()
```

```
Datapack 'my_pack' failed validation with 1 problem(s):
[undefined-reference] function my_pack:main, line 1: calls `my_pack:mian`, which the pack never defines, did you mean `my_pack:main`?
Put `# kore:ignore <check>` above a line, add the namespaces of other packs to `externalNamespaces` or their folders to `knownPacks`, or change the check in `configuration { validation { } }`.
```

Validation is on by default and runs after the [optimization passes](/docs/guides/optimization), in every output path. An
error throws a `PackValidationException` listing every problem, the rest is logged. `pack.validate()` returns the
`Diagnostic` list instead, without logging or throwing.

## Check someone else's pack

The same rules run on a pack that wasn't built with Kore, a folder or a `.zip`:

```kotlin
val diagnostics = Validation.validatePack("my_pack.zip")
```

It also takes a `Path`, or a `Map<String, String>` of file path to content for the browser, and a last lambda for the
[settings](#settings).

## The rules

Seven run by default, `unknown-vanilla-id` is [opt-in](#opt-in-a-typo-in-a-game-id).

| Id                    | Default | Catches                                                                                              |
|-----------------------|---------|------------------------------------------------------------------------------------------------------|
| `command-syntax`      | error   | A command the game can't parse, or a last line ending with `\`                                       |
| `invalid-json`        | error   | A JSON file the game skips, trailing comma included (external packs only)                            |
| `invalid-path`        | error   | A namespace or path with a character outside `a-z 0-9 _ . -` (and `/` in a path)                     |
| `macro`               | error   | A `$` line without `$(variable)`, or a macro function called without one of its variables            |
| `pack-mcmeta`         | error   | A `pack.mcmeta` the game can't read                                                                  |
| `undeclared-symbol`   | warning | A scoreboard objective, team or bossbar that is used and never created                               |
| `undefined-reference` | error   | A function, tag, advancement, predicate, loot table, item modifier or recipe the pack never defines  |
| `unknown-vanilla-id`  | off     | A `minecraft:` block, item, entity type, mob effect or tag of them the game doesn't have             |

`undefined-reference` only checks the namespaces the pack **owns** (it defines a function or a non-tag resource there), so
another pack, a library tag or `minecraft` is never reported.

### Macro line without a variable

```kotlin
function("greet") { addLine("\$say hi") }
```

```
[macro] function my_pack:greet, line 1: starts with `$` but uses no `$(variable)`, the game drops the whole function
```

Add the variable (`"\$say hi \$(name)"`) or drop the `$`. The opposite mistake, `say $(name)`, is a warning.

### Bad command syntax

```kotlin
function("main") { addLine("scoreboard player add @s kills 1") }
```

```
[command-syntax] function my_pack:main, line 1: column 12: expected `objectives` or `players`, found `player`, did you mean `players`?
```

The command is read against the command tree of Minecraft {{mc.version}}. A mod command is an error too, see
[silencing](#silencing-a-problem).

### Objective never created

```kotlin
load { scoreboard.objectives.add("kills") }
function("main") { scoreboard.players.add(allPlayers(), "kils", 1) }
```

```
[undeclared-symbol] function my_pack:main, line 1: uses the objective `kils`, which the pack never creates, did you mean `kills`?
```

It stays silent for a kind the pack never creates at all, and for macro names.

### pack.mcmeta

```json
{"pack": {"description": "My pack", "pack_format": {{mc.packFormatMajor}}}}
```

```
[pack-mcmeta] file pack.mcmeta: has no `min_format`, the game can't read the format of the pack and treats it as incompatible
[pack-mcmeta] file pack.mcmeta: has no `max_format`, the game can't read the format of the pack and treats it as incompatible
```

Declare `"min_format": {{mc.packFormatMajor}}, "max_format": {{mc.packFormatMajor}}`. A Kore pack writes this file for you.

### Opt-in: a typo in a game id

```kotlin
validation { this += UnknownVanillaIdCheck }
function("main") { addLine("give @s minecraft:diamnd_sword") }
```

```
[unknown-vanilla-id] function my_pack:main, line 1: uses the item `minecraft:diamnd_sword`, which doesn't exist in Minecraft {{mc.version}}, did you mean `minecraft:diamond_sword`?
```

It is a warning, and reads a `minecraft:` id only where the registry is certain, such as `setblock`, `give`, `clear`,
`summon`, `effect`, the `type=` of selectors, tags, loot tables and recipes. A pack imported with [bindings](/docs/advanced/bindings) is a `knownPacks` entry.

## Settings

```kotlin
dataPack("my_pack") {
	configuration {
		validation {
			this -= InvalidPathCheck                          // drop a rule
			this[UndefinedReferenceCheck] = Severity.WARNING  // change its severity
			this += NoTodoLines                               // add your own
			externalNamespaces += "bs"                        // never report a missing id of it
			knownPacks += Path("libs/bookshelf.zip")          // its ids count as defined
			enabled = false                                   // off
		}
	}
}
```

- Only an `ERROR` fails the build.
- A severity replaces only the diagnostics at the default severity of their check: `this[CommandSyntaxCheck] = Severity.ERROR`
  keeps its `INFO` about a pack of another version an `INFO`.
- `externalNamespaces` is for a library you override, else its namespace looks owned.
- `knownPacks` counts their ids as defined and their created objectives, teams and bossbars as declared, like the packs of
  `mergeWithPacks`, whose own files aren't checked.
- A check that throws becomes one warning (`check crashed: ...`) and the build goes on.

## Silencing a problem

```kotlin
function("main") {
	comment("kore:ignore undefined-reference")  // the line below, several ids allowed
	function("generated_later")
}

function("legacy") {
	comment("kore:ignore-file macro")           // the whole function, among its leading comments
	addLine("\$say hi")
}

function("old") { suppress(MacroCheck) }        // the whole function
predicate("is_night") { suppress(UndefinedReferenceCheck) } // any resource
```

`suppress(...)` works whatever the file starts with. A JSON file takes `suppress(...)` only, since it can't hold a comment.
On an external pack, `# kore:ignore` and `# kore:ignore-file` work in `.mcfunction` files the same way.

## Write your own check

```kotlin
object NoTodoLines : PackCheck {
	override val defaultSeverity = Severity.WARNING
	override val id = "no-todo-lines"

	override fun check(index: PackIndex) = index.functions.flatMap { function ->
		function.lines.withIndex().filter { "TODO" in it.value }.map {
			Diagnostic(this, DiagnosticLocation(function.id, ResourceKinds.FUNCTION, it.index + 1), "still has a TODO")
		}
	}
}
```

The `PackIndex` gives the `functions` (their `lines` are those of the written file), the JSON `resources`, `isDefined(kind, id)`
and `isMissing(ResourceKinds.PREDICATE, "my_pack:is_night")`, `true` only for an id of an owned namespace that the pack never
defines. `# kore:ignore no-todo-lines` works on it too.

## Limits

- **Registries** are read only by `unknown-vanilla-id`, so `@e[typ=pig]` passes.
- **Permission levels aren't read.** `op Steve` passes.
- **Text components** are read only for the `run_command` of click events and dialog actions.
- **Overlays** of an external pack are checked only when they apply to Minecraft {{mc.version}}.
- **A pack for other versions** (no {{mc.packFormatMajor}} in its `pack.mcmeta` formats) gets no command syntax check, only an `INFO`.

## What to read next

- [Configuration](/docs/guides/configuration) - every option of the `configuration { }` block
- [Optimization](/docs/guides/optimization) - the passes that run just before validation
- [Macros](/docs/commands/macros) - `$(variable)` lines
