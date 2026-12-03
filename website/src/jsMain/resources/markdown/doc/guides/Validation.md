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

A typo in a function id doesn't stop a datapack from loading. The game skips the command, logs a line you won't read, and
the feature silently does nothing. Kore catches it when the pack is written:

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

Validation is on by default and runs after the [optimization passes](/docs/guides/optimization), before anything is
written, in every output path (`generate()`, `generateZip()`, `generateJar()`, `generateZipBytes()`, `exportAsStrings()`).
An error throws a `PackValidationException` listing every problem, warnings and infos are logged. `pack.validate()`
returns the `Diagnostic` list instead, without logging or throwing.

## Check someone else's pack

The same rules run on a pack that wasn't built with Kore, a folder or a `.zip`:

```kotlin
val diagnostics = Validation.validatePack("my_pack.zip")
```

It also takes a `Path`, and a `Map<String, String>` of file path to content for the browser, where there is no filesystem.
The optional last argument tunes the rules like the [settings](#settings). A pack nested in a folder (`repo-main/data/...`)
is found.

## The rules

Seven run by default, `unknown-vanilla-id` is [opt-in](#opt-in-a-typo-in-a-game-id).

| Id                    | Default | Catches                                                                                                   |
|-----------------------|---------|-----------------------------------------------------------------------------------------------------------|
| `command-syntax`      | error   | A command the game can't parse, or a last line ending with `\`: the game drops the whole function          |
| `invalid-json`        | error   | A JSON file the game skips, trailing comma or comment included (external packs only)                      |
| `invalid-path`        | error   | A namespace or path with a character outside `a-z 0-9 _ . -` (and `/` in a path)                          |
| `macro`               | error   | A `$` line without `$(variable)`, or a macro function called without one of its variables                 |
| `pack-mcmeta`         | error   | A `pack.mcmeta` the game can't read                                                                       |
| `undeclared-symbol`   | warning | A scoreboard objective, team or bossbar that is used and never created                                    |
| `undefined-reference` | error   | A function, tag, advancement, predicate, loot table, item modifier or recipe the pack never defines       |
| `unknown-vanilla-id`  | off     | A `minecraft:` block, item, entity type, mob effect or tag of them the game doesn't have                  |

`undefined-reference` reads function calls, `run_command` click events and dialog actions, function tags, advancements,
enchantments and the predicate and modifier fields of loot tables. Only the namespaces the pack **owns** are checked (it
defines a function or a non-tag resource in it), so another pack, a library tag or `minecraft` is never reported.

### Macro line without a variable

```kotlin
function("greet") { addLine("\$say hi") }
```

```
[macro] function my_pack:greet, line 1: starts with `$` but uses no `$(variable)`, the game drops the whole function
```

Add the variable (`"\$say hi \$(name)"`) or drop the `$`. The opposite mistake, `say $(name)`, is a warning: the variable
stays plain text.

### Bad command syntax

```kotlin
function("main") { addLine("scoreboard player add @s kills 1") }
```

```
[command-syntax] function my_pack:main, line 1: column 12: expected `objectives` or `players`, found `player`, did you mean `players`?
```

The command is read against the command tree of Minecraft {{mc.version}}. A command added by a mod is an error too, see
[silencing](#silencing-a-problem).

### Objective never created

```kotlin
load { scoreboard.objectives.add("kills") }
function("main") { scoreboard.players.add(allPlayers(), "kils", 1) }
```

```
[undeclared-symbol] function my_pack:main, line 1: uses the objective `kils`, which the pack never creates, did you mean `kills`?
```

It stays silent for a kind the pack never creates at all (it comes from another pack), and for macro names.

### pack.mcmeta

```json
{"pack": {"description": "My pack", "pack_format": {{mc.packFormatMajor}}}}
```

```
[pack-mcmeta] file pack.mcmeta: has no `min_format`, the game can't read the format of the pack and treats it as incompatible
[pack-mcmeta] file pack.mcmeta: has no `max_format`, the game can't read the format of the pack and treats it as incompatible
```

Declare `"min_format": {{mc.packFormatMajor}}, "max_format": {{mc.packFormatMajor}}`. Packs made for 1.21.8 and older
only declare `pack_format` and are valid for those versions. A Kore pack writes this file for you.

### Opt-in: a typo in a game id

```kotlin
validation { this += UnknownVanillaIdCheck }
function("main") { addLine("give @s minecraft:diamnd_sword") }
```

```
[unknown-vanilla-id] function my_pack:main, line 1: uses the item `minecraft:diamnd_sword`, which doesn't exist in Minecraft {{mc.version}}, did you mean `minecraft:diamond_sword`?
```

It is a warning, off by default. It reads a `minecraft:` id (or one without namespace) only where the registry is certain:
`setblock`, `give`, `clear`, `summon`, `effect`, the `type=` of selectors, block, item and entity type tags, the items of loot
tables and recipes. Components and NBT after an id, other namespaces, `#tags` defined by the pack or a `knownPacks` entry and
packs for other versions are never reported. A pack imported with [bindings](/docs/advanced/bindings) is a `knownPacks` entry
too: give it the same folder or `.zip`.

## Settings

```kotlin
dataPack("my_pack") {
	configuration {
		validation {
			this -= InvalidPathCheck                          // drop a rule
			this[UndefinedReferenceCheck] = Severity.WARNING  // change its severity
			this += NoTodoLines                               // add your own, see below
			externalNamespaces += "bs"                        // never report a missing id of this namespace
			knownPacks += Path("libs/bookshelf.zip")          // the ids of this pack count as defined
			enabled = false                                   // turn everything off
		}
	}
}
```

- Only an `ERROR` fails the build.
- Use `externalNamespaces` for a library you override, else its namespace looks owned and its missing ids are reported.
- `knownPacks` counts their ids as defined and the objectives, teams and bossbars their functions create as declared, like
  the packs given to `mergeWithPacks`.

## Silencing a problem

```kotlin
function("main") {
	comment("kore:ignore undefined-reference")  // the line below only, several ids: space or comma
	function("generated_later")
}

function("legacy") {
	comment("kore:ignore-file macro")           // the whole function, among its leading comment lines
	addLine("\$say hi")
}

function("old") { suppress(MacroCheck) }        // the whole function, writes nothing in the pack
predicate("is_night") { suppress(UndefinedReferenceCheck) } // any resource
```

`suppress(...)` works whatever the file starts with, a `# Called by` header included. A JSON file takes `suppress(...)`
only, since it can't hold a comment. On an external pack, `# kore:ignore` and `# kore:ignore-file` work in `.mcfunction`
files the same way.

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

A `PackIndex` holds the `functions`, the JSON `resources` and the defined ids. For a reference check, call
`index.isMissing(ResourceKinds.PREDICATE, "my_pack:is_night")`: it is `true` only for an id of an owned namespace that the
pack never defines. `# kore:ignore no-todo-lines` works on it too.

## Limits

- **Registries** are read only by `unknown-vanilla-id`. Selector option names (`@e[typ=pig]`) aren't.
- **Permission levels aren't read.** `op Steve` passes, whatever the `function-permission-level` of the server.
- **Text components** are read only for the `run_command` of click events and dialog actions.
- **Merged packs** count as known packs, and their own files aren't checked.
- **Overlays** of an external pack are checked only when they apply to Minecraft {{mc.version}}. The others count as
  defined, but their files are never reported.
- **A pack for other versions.** When its `pack.mcmeta` declares data formats without {{mc.packFormatMajor}}, the command
  syntax isn't checked and a single `INFO` says so.

## What to read next

- [Configuration](/docs/guides/configuration) - every option of the `configuration { }` block
- [Optimization](/docs/guides/optimization) - the passes that run just before validation
- [Macros](/docs/commands/macros) - what `$(variable)` lines are and how to call them
