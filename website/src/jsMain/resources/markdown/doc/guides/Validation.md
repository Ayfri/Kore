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

A typo in a function id doesn't stop a datapack from loading. The game skips the broken command, logs a line you will
not read, and the feature silently does nothing. A [command it can't parse](#command-syntax) costs the whole function
holding it. Kore catches both when the pack is written:

```kotlin
dataPack("my_pack") {
	function("main") {
		function("mian") // typo, the function is `main`
	}
}.generate()
```

```
Datapack 'my_pack' failed validation with 1 problem(s):
[undefined-function] function my_pack:main, line 1: calls `my_pack:mian`, which the pack never defines, did you mean `my_pack:main`?
Put `# kore:ignore <check>` above a line, add the namespaces of other packs to `externalNamespaces` or their folders to `knownPacks`, or change the check in `configuration { validation { } }`.
```

Validation is on by default. It runs right after the [optimization passes](/docs/guides/optimization), on the files about to be
written and before anything is written, in every output path: `generate()`, `generateZip()`, `generateJar()`,
`generateZipBytes()` and `exportAsStrings()`. An error throws a `PackValidationException` listing all of them, so one run
shows every problem. Warnings and infos are logged through `KoreLogger`.

## The checks

Each check has a kebab-case id, used in the messages, in `# kore:ignore` and in the configuration.

| Id                                | Default | What it catches                                                                                                    |
|-----------------------------------|---------|--------------------------------------------------------------------------------------------------------------------|
| `broken-function-tag`             | error   | A function tag the game fails to load: a required entry that doesn't exist, a required tag that fails, or a cycle. |
| `command-syntax`                  | error   | A [command the game can't parse](#command-syntax), or a last line ending with `\`: the game drops the whole function. |
| `invalid-json`                    | error   | A malformed JSON file, trailing commas and comments included, or a function tag or advancement of the wrong shape, which the game skips. Only on [external packs](#external-packs). |
| `invalid-path`                    | error   | A namespace or a path with a character outside `a-z 0-9 _ . -` (and `/` in a path), which the game skips.          |
| `macro-line-without-variable`     | error   | A line starting with `$` that uses no `$(variable)`, which makes the game drop the whole function.                 |
| `missing-macro-argument`          | error   | A call of a macro function with a literal compound lacking one of its `$(variable)`s, which does nothing in game.  |
| `pack-mcmeta`                     | error   | A [`pack.mcmeta`](#pack-mcmeta) the game can't read.                                                               |
| `undeclared-symbol`               | warning | A scoreboard objective, a team or a bossbar that is [used but never created](#objectives-teams-and-bossbars).      |
| `undefined-advancement-reference` | error   | An advancement whose parent, reward function, reward loot tables or reward recipes the pack never defines.         |
| `undefined-function`              | error   | A call of a function or a function tag the pack never defines, in a [command or a resource](#where-references-are-read). |
| `undefined-resource`              | error   | An advancement, predicate, loot table, item modifier or recipe the pack never defines, used by a [command or a resource](#where-references-are-read). |
| `variable-outside-macro-line`     | warning | A `$(variable)` on a line that doesn't start with `$`, written as plain text instead of being replaced.            |

Like the game, the checks read a line ending with `\` together with the next one, so a
[command split over several lines](https://minecraft.wiki/w/Function_(Java_Edition)) is checked as one and reported on its
first line. A `$(variable)` kept as plain text on purpose, like a template stored in a storage, only needs a
[`# kore:ignore`](#silencing-a-problem) to stop the warning.

The reference checks only look at the namespaces the pack owns, so a missing id is never reported by mistake:

- A namespace is **owned** when the `data` folder of the pack defines at least one function or one resource other than a tag
  in it.
- `minecraft` is never owned, and neither is a namespace that only holds tags, since adding to the tag of a library
  (`#bs.load:...`) is the normal way to hook into it.
- Calls to a function of another pack or of the game are never reported, whatever their id.

## Command syntax

`command-syntax` parses each function line against the command tree of Minecraft {{mc.version}}, the commands and
arguments the game itself accepts:

```kotlin
dataPack("my_pack") {
	function("main") {
		addLine("scoreboard player add @s kills 1")
	}
}
// [command-syntax] function my_pack:main, line 1: column 12: expected `objectives` or `players`, found `player`, did you mean `players`?
```

The column counts in the line with its `\` continuations joined and its indent removed. A
[macro](/docs/commands/macros) line, starting with `$`, is never reported, a `$(variable)` standing for any argument. A last line ending with `\` is reported, a comment
included, since no line continues it.

These parts of a command are checked:

| Part                                                                | What is checked                                                                                              |
|---------------------------------------------------------------------|--------------------------------------------------------------------------------------------------------------|
| Command and subcommand words                                        | Their spelling and case, a command that is complete and has nothing after it                                 |
| Booleans and numbers                                                | Their form and bounds, as in `effect give @s speed 10 256`, above the maximum of 255                         |
| Coordinates and rotations                                           | Their count, `^` on all of a 3D position or none, integers for absolute block and column positions           |
| [Selectors](https://minecraft.wiki/w/Target_selectors)              | `@a`, `@e`, `@n`, `@p`, `@r` or `@s`, closed brackets, and one entity where only one fits (`@e` needs `limit=1`) |
| Ids, like those of a function, a dimension or the entity of `summon` | Their characters, and a `#` only where a tag fits                                                           |
| Ranges and times                                                    | `1..5` with its minimum first, a time in `d`, `s` or `t` and its minimum                                     |
| Objectives, teams and strings                                       | The characters of an unquoted word, a closed quoted string where quotes fit                                  |
| `eyes` or `feet`, scoreboard operations, axes like `xz`             | One of the accepted values                                                                                   |
| Compound tags, inline loot tables, predicates, modifiers and dialogs | Closed brackets and quotes                                                                                  |
| Blocks, items and their predicates, particles, text components, styles, NBT values and paths | Closed brackets and quotes, as in `tellraw @a {text:"a"` |

Other arguments are read as **any balanced token**, ending at the first space outside quotes and brackets: game modes,
item slots, colors, UUIDs and the like. `gamemode creativ` passes, extra spaces in front of a token pass, and a bracket
or a quote left open in one of these takes the rest of the line. A loot table, predicate, modifier or dialog written as
an id is read the same way. A lone parenthesis is part of an NBT path key. A player name or a score holder is anything
up to the next space, and the message of `say` or `msg` is the rest of the line.

### Unknown commands

A command the game doesn't have is an error, one added by a mod or a server plugin included. Silence it on its line:

```kotlin
function("main") {
	comment("kore:ignore command-syntax")
	addLine("mymod:reload")
}
```

For a pack full of such commands, remove the check:

```kotlin
dataPack("my_pack") {
	configuration {
		validation {
			this -= CommandSyntaxCheck
		}
	}
}
```

### Packs for other versions

Commands differ between versions. A pack whose [`pack.mcmeta`](#pack-mcmeta) declares data formats without
{{mc.packFormatMajor}} gets a single `INFO` diagnostic, and none of its lines are checked:

```kotlin
Validation.checkExternalPack(
	mapOf(
		"data/my_pack/function/main.mcfunction" to "kill @s extra",
		"pack.mcmeta" to """{"pack":{"description":"My pack","pack_format":48,"supported_formats":[41,48]}}""",
	)
)
// [command-syntax] file pack.mcmeta: declares data formats 41-48, which don't include {{mc.packFormatMajor}} (Minecraft {{mc.version}}), so the command syntax isn't checked
```

A pack without a `pack.mcmeta`, or with formats that can't be read, is checked.

## pack.mcmeta

`pack-mcmeta` reports what Java Edition certainly rejects in a [`pack.mcmeta`](https://minecraft.wiki/w/Pack.mcmeta):

```kotlin
Validation.checkExternalPack(mapOf("pack.mcmeta" to """{"pack":{"description":"My pack","pack_format":121}}"""))
// [pack-mcmeta] file pack.mcmeta: has the `pack_format` 121 without `min_format` and `max_format`, required above 81, the game can't read the format of the pack and treats it as incompatible
```

| Problem                                                                            | What the game does              |
|------------------------------------------------------------------------------------|---------------------------------|
| Invalid JSON, no `pack` object or no `pack.description`                            | Ignores the whole pack          |
| A trailing comma or a comment before the last closing brace                        | Ignores the whole pack          |
| A format above 81 without both `min_format` and `max_format`                       | Treats the pack as incompatible |
| A `min_format` or `max_format` that isn't a format                                 | Treats the pack as incompatible |
| A `min_format` greater than the `max_format`                                       | Treats the pack as incompatible |
| A range crossing 81 without both `supported_formats` and `pack_format`             | Treats the pack as incompatible |
| A `supported_formats` not matching such a range, or kept with `min_format` over 81 | Treats the pack as incompatible |
| A `pack_format` outside a range reaching above 81, or below 15                     | Treats the pack as incompatible |
| A broken [overlay entry](#overlay-entries)                                         | Ignores the whole pack          |

A format is an integer or a `[major, minor]` list, and a `max_format` without a minor covers every minor of its major. A
`supported_formats` starts at the major of `min_format` and ends at the major of `max_format` or at 81.

A pack declaring only formats up to 81 ([Java Edition 1.21.8](https://minecraft.wiki/w/Java_Edition_1.21.8) and older) is
valid for those versions and `pack-mcmeta` doesn't report it, nor a pack without a `pack.mcmeta`. The game never reads what
follows the object of the file, so neither does the check. A JSON file can't hold a comment ignoring the check, remove it
with `this -= PackMcMetaCheck`.

### Overlay entries

The `overlays` are checked when the `pack` section declares a format above 81. An entry of `overlays.entries` is broken when:

- it has no `directory`, or one with a character outside `a-z A-Z 0-9 _ - .`,
- it has only one of `min_format` and `max_format`, a value that isn't a format, or a minimum above the maximum,
- an entry starts at 81 or below and it has no `formats`, which every entry then needs,
- its `formats` doesn't start at the major of its `min_format` and end at the major of its `max_format` or at 81,
- it keeps `formats` while every entry starts above 81,
- its `formats` goes above 81 without `min_format` and `max_format`.

An entry with none of `min_format`, `max_format` and `formats` only gets skipped by the game, so it isn't reported.

## Objectives, teams and bossbars

A command using a [scoreboard](https://minecraft.wiki/w/Scoreboard) objective that doesn't exist fails without a word in a
function, `execute store result score` included. `undeclared-symbol` reports the first use of each objective, team or
[bossbar](https://minecraft.wiki/w/Commands/bossbar) that no command of the pack creates:

```kotlin
dataPack("my_pack") {
	load { scoreboard.objectives.add("kills") }
	function("main") { scoreboard.players.add(allPlayers(), "kils", 1) }
}
// [undeclared-symbol] function my_pack:main, line 1: uses the objective `kils`, which the pack never creates, did you mean `kills`?
```

| Symbol    | Created by                  | Used by                                                                                                                                          |
|-----------|-----------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------|
| Bossbar   | `bossbar add`               | `bossbar get` and `set`, `execute store ... bossbar`                                                                                             |
| Objective | `scoreboard objectives add` | `scoreboard players`, `scoreboard objectives modify` and `setdisplay`, `execute if score`, `unless score` and `store ... score`, `trigger`, `scores={}` |
| Team      | `team add`                  | `team empty`, `join`, `list` and `modify`, `team=`                                                                                                     |

Removing isn't a use: `bossbar remove`, `scoreboard objectives remove`, `scoreboard players reset` and `team remove` report
nothing, so a pack can clean up the symbols of its older versions.

The commands of the functions are read, after `execute ... run` and `return run` too, and those of the `run_command` click
events and dialog actions. It stays silent when:

- the pack creates **no** symbol of that kind, which then comes from another pack or from commands run by hand,
- the pack creates a symbol of that kind with a [macro](/docs/commands/macros) name, `scoreboard objectives add $(name) dummy`,
- the name holds a macro variable, a quote or `*`,
- the name starts with an external namespace followed by `.` or `_`, like `bs.id` with `externalNamespaces += "bs"`,
- the objective or team name starts with a namespace the pack references without owning it, followed by `.`, like `core.id`
  in a pack calling `function core:load`,
- the bossbar isn't in a namespace the pack owns,
- the pack is merged with other packs.

[Storages](https://minecraft.wiki/w/Command_storage_format) need no declaration and aren't checked.

## Where references are read

A function called from a button is as easy to misspell as one called from a function. `undefined-function` and
`undefined-resource` read the commands of the functions, the `run_command`
[click events](https://minecraft.wiki/w/Text_component_format#Click_event) and
[dialog actions](https://minecraft.wiki/w/Dialog) written in them or in a resource, and the places of a resource that can
only hold an id:

```kotlin
dataPack("my_pack") {
	function("main") {
		tellraw(allPlayers(), textComponent("Play") { clickEvent { runCommand("function my_pack:strat") } })
	}
	function("start") {}
}
// [undefined-function] function my_pack:main, line 1: calls `my_pack:strat`, which the pack never defines, did you mean `my_pack:start`?
```

| Resource                                   | Ids read                                                                                                         |
|--------------------------------------------|------------------------------------------------------------------------------------------------------------------|
| Any                                        | What the commands of its `run_command` actions call or use                                                       |
| `enchantment`                              | The `function` of a `run_function` effect                                                                        |
| `predicate`, `loot_table`, `item_modifier` | Predicates written as an id in a `condition`, in the `term` of `inverted` and in the `terms` of `all_of`/`any_of` |
| `loot_table`, `item_modifier`              | Item modifiers in a `modifier`, in the `functions` of `sequence` and in the `on_pass`/`on_fail` of `filtered`     |
| `loot_table`, `item_modifier`              | Loot tables in the `value` of a `loot_table` entry                                                               |

What sits under `components`, `custom_data` or `tag` is data of its own and is never read, and neither are the
`fabric:load_conditions` and `neoforge:conditions` of a resource. In a command, what looks like a click event isn't one in the
`data` of an entity, like a marker, or in what `data merge` and `data modify` write in a storage.

## Did you mean

A message about an undefined id names the one probably meant, when the pack defines an id of the same kind two edits away
or less, at the same path in another of its namespaces, or with the same file name in another folder. The closest one is
suggested. An undeclared objective, team or bossbar gets the closest created name, two edits away or less.

On an [external pack](#external-packs), the file of a missing id may sit in a folder that
[Java Edition 1.21](https://minecraft.wiki/w/Java_Edition_1.21) renamed and the game no longer reads: `functions`,
`tags/functions`, `predicates`, `loot_tables`, `advancements`, `item_modifiers` or `recipes`. The message then says so:

```
[undefined-function] function my_pack:main, line 1: calls `my_pack:old`, which the pack never defines, the file is in `data/my_pack/functions/`, a folder the game no longer reads, move it to `data/my_pack/function/`
```

## Configuring

The `validation { }` block of the [configuration](/docs/guides/configuration) tunes the checks. Operators come first:

```kotlin
dataPack("my_pack") {
	configuration {
		validation {
			this -= InvalidPathCheck // drop a check
			this[UndefinedResourceCheck] = Severity.WARNING // change its severity
			this += NoTodoLines // add your own, see below
			externalNamespaces += "bs" // never report a missing id of this namespace
			knownPacks += Path("libs/bookshelf.zip") // the ids of this pack count as defined
		}
	}
}
```

- `this -= Check` removes a built-in check, `this += check` appends one that runs after the others.
- `this[Check] = Severity.X` reports the diagnostics of a check with another severity. `Severity` is ordered
  `INFO`, `WARNING`, `ERROR`.
- Only an `ERROR` fails the build, the other severities are logged.
- `externalNamespaces` lists the namespaces of other packs you add files to. Overriding a function of a library in its own
  namespace would otherwise make that namespace look owned, and its missing ids be reported.
- `knownPacks` lists folders or `.zip` files of other packs, like a library installed next to the pack. Their ids count as
  defined, and the objectives, teams and bossbars their functions create as declared. The packs you give to `mergeWithPacks`
  are known packs too.
- `enabled = false` turns the whole validation off.

Each pack has its own configuration, so changing it on one pack never affects another.

## Silencing a problem

A comment right above a line silences the checks it names, for that line only. Several ids are separated by a space or a comma:

```kotlin
function("main") {
	comment("kore:ignore undefined-function")
	function("generated_later") // not reported, the function is added by another tool
	function("mian") // reported, the comment only covers the line right below it
}
```

`kore:ignore-file` as the first line of a function silences checks for the whole function:

```kotlin
function("legacy") {
	comment("kore:ignore-file macro-line-without-variable, variable-outside-macro-line")
	addLine("\$say hi")
}
```

## Validating without writing

`validate()` runs every check on the files the pack would write now and returns the diagnostics, in check order then location
order. It runs no optimization pass, logs nothing and throws no `PackValidationException`, and ignores `enabled`:

```kotlin
val pack = dataPack("my_pack") { function("main") { function("mian") } }

pack.validate().forEach { println(it) }
// [undefined-function] function my_pack:main, line 1: calls `my_pack:mian`, which the pack never defines, did you mean `my_pack:main`?
```

A `Diagnostic` holds its `check`, its `location` (the `id` of the resource, its `kind` and the 1-based `line` in a function),
its `message` and its `severity`. The checks read the files about to be written, so `line` is the line of the written file,
the `# Called by` header and the debug `tellraw` markers included.

## External packs

The same checks run on a pack that wasn't built with Kore, to check a download or a pack you maintain by hand.
`Validation.checkExternalPack` reads a folder or a `.zip`, given as a `Path` or a `String`, and returns the diagnostics:

```kotlin
val diagnostics = Validation.checkExternalPack(Path("downloads/some_pack.zip"))
```

The same configuration block is available as its last argument:

```kotlin
Validation.checkExternalPack(Path("downloads/some_pack.zip")) {
	externalNamespaces += "lib"
	this -= UndefinedResourceCheck
}
```

Reading a path is synchronous and needs a real filesystem, so it works on the JVM and Node.js. The overload taking the files
works everywhere, including the browser. It takes the path of each file from the root of the pack, mapped to its content:

```kotlin
Validation.checkExternalPack(mapOf("data/my_pack/function/main.mcfunction" to "function my_pack:missing"))
// [undefined-function] function my_pack:main, line 1: calls `my_pack:missing`, which the pack never defines
```

- A pack nested in a folder (`repo-main/data/...`, like a GitHub archive) is found.
- The `data` folder and the [`pack.mcmeta`](#pack-mcmeta) are checked, with the [overlays](#overlays-of-an-external-pack)
  Minecraft {{mc.version}} loads. Other files are ignored.
- Line numbers count from the first line of the file.
- A path where nothing exists throws a `FileNotFoundException`.
- `# kore:ignore <id>` above a line works like in Kore. `# kore:ignore-file <id>` as the first line of a `.mcfunction` silences
  the checks it names for the whole file.

### Overlays of an external pack

The files are checked as Minecraft {{mc.version}} loads them. An overlay listed in `pack.mcmeta` applies when its format
range includes [`[{{mc.packFormatMajor}}, {{mc.packFormatMinor}}]`](https://minecraft.wiki/w/Pack.mcmeta#Overlay): its
files are checked, and replace those at the same place in the pack, a later entry winning over an earlier one.

```kotlin
Validation.checkExternalPack(
	mapOf(
		"pack.mcmeta" to """{"pack":{"description":"My pack","min_format":48,"max_format":{{mc.packFormatMajor}},"pack_format":48,"supported_formats":[48,{{mc.packFormatMajor}}]},
			|"overlays":{"entries":[{"directory":"new","min_format":82,"max_format":{{mc.packFormatMajor}},"formats":[82,{{mc.packFormatMajor}}]}]}}""".trimMargin(),
		"data/my_pack/function/main.mcfunction" to "a command of an older version",
		"new/data/my_pack/function/main.mcfunction" to "say hi",
	)
) // no diagnostic, the game never loads the first `main`
```

The files that aren't loaded, replaced or of an overlay for other formats, aren't checked, since they may target another
version. They still count as defined, as do the objectives, teams and bossbars their functions create, and a namespace only
an overlay defines isn't owned. When an entry doesn't tell whether it applies, like one with only a `min_format`, neither its
files nor those they would replace are checked. Without a readable `pack.mcmeta`, no folder is treated as an overlay.

## Writing your own check

A check is an object implementing `PackCheck`. It reads a `PackIndex`, plain data about the functions, tags, advancements,
JSON `resources` and ids the pack defines, and returns diagnostics:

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

Add it with `this += NoTodoLines`. `# kore:ignore no-todo-lines` works on it like on a built-in check.
Use `index.isMissing(kind, id)` for a reference check, as in `index.isMissing(ResourceKinds.PREDICATE, "my_pack:is_night")`:
it is `true` only for an id of an owned namespace that the pack never defines, so it never reports another pack or the game.
`ResourceKinds` names the data folders the built-in checks look up, any other folder works as a string (`"worldgen/biome"`).
`function.lines` holds the lines as written, a command split with `\` staying on several of them.

## Limits

- **Merged packs.** The packs given to `mergeWithPacks` are read before the pack is written and count as [known packs](#configuring).
  Their own files aren't checked.
- **Command syntax.** Ids aren't looked up in the registries of the game, so `give @s minecraft:dimond` passes. Permission
  levels aren't read: `op Steve` passes, whatever the `function-permission-level` of the server. Neither are the names and
  values of selector options (`@e[typ=pig]`), nor whether a selector only matches players where the command wants them
  (`gamemode creative @e`). The commands of click events, dialog actions and unloaded overlays aren't parsed.
- **Which commands.** The calls found are the arguments of the game that name a function, a loot table, a predicate or an item
  modifier (`function`, `schedule function`, `execute if function`, `execute if predicate`, `loot ... loot|fish`, `item modify`), an
  advancement or a recipe (`advancement grant`, `recipe give`), and the `predicate=` and `advancements=` options of selectors,
  after `execute run` and `return run` too. A line the game can't read gives none. A function called with arguments from data
  (`function ns:f with storage ns:s`) or from a `run_command` action isn't checked for its macro variables.
- **Click events and dialog actions.** The `clickEvent` form of versions before 1.21.5, a text component written as a string,
  a `dynamic/run_command` template and a command with an escape such as `A` aren't read.
- **Resources.** Only the [places listed above](#where-references-are-read) are read. A predicate, loot table or item modifier
  tag isn't checked there, and neither is the predicate of an advancement, an enchantment or a villager trade, or the loot table
  of a function such as `set_loot_table`. Besides those places, the advancement parent and rewards and the function tag entries
  are checked.
- **Unwritable resources.** A resource of a Kore pack that can't be serialized, like an item modifier without any function,
  makes `validate()` throw its own error, as writing the pack does.
- **Symbols.** A creation the checks can't read, like a command stored in a command block or a structure, doesn't count.
  Declare nothing of that kind, or silence the use with `# kore:ignore undeclared-symbol`.
- **pack.mcmeta.** Only the [problems listed above](#pack-mcmeta) are reported. The other sections, `features` and `filter`
  included, aren't checked.
- **Overlays.** Only those of an [external pack](#overlays-of-an-external-pack) are read, since a Kore pack writes no file
  in an overlay folder itself.
- **External packs.** Beyond the JSON syntax of a file, only the shape of function tags and advancements is checked, so a
  recipe with a wrong field isn't reported. The `.json` files under `function` and `structure` aren't parsed, since the
  game doesn't read them, and the files of the folders renamed in 1.21 define nothing.
- **Invalid ids.** An id with a character outside `a-z 0-9 _ . -` is an error, since the game skips the file.
- **Overriding a library.** A function you override in the namespace of a library makes that namespace look owned, so its
  missing ids are reported. Declare the namespace in `externalNamespaces`.

## What to read next

- [Configuration](/docs/guides/configuration) - every option of the `configuration { }` block
- [Optimization](/docs/guides/optimization) - the passes that run just before validation
- [Macros](/docs/commands/macros) - what `$(variable)` lines are and how to call them
- [Tags](/docs/data-driven/tags) - the function tags the validation reads
