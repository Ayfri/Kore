---
root: .components.layouts.MarkdownLayout
title: Datapack Validation for Missing Functions and Tags
nav-title: Validation
description: Kore checks your datapack before writing it and fails the build on a missing function, a broken tag or an invalid path, instead of letting the game skip it.
keywords: kore validation, datapack validation, minecraft datapack errors, undefined function, broken function tag, mcfunction macro, datapack linter, validate datapack
date-created: 2026-12-02
date-modified: 2026-12-03
routeOverride: /docs/guides/validation
---

# Pack validation

A typo in a function id doesn't stop a datapack from loading. The game skips the broken command, logs a line you will
not read, and the feature silently does nothing. Kore catches it when the pack is written:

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
Put `# kore:ignore <check>` above a line, or change the check in `configuration { validation { } }`.
```

Validation is on by default. It runs right after the [optimization passes](/docs/guides/optimization), on the finished pack and
before anything is written, in every output path: `generate()`, `generateZip()`, `generateJar()`, `generateZipBytes()` and
`exportAsStrings()`. A problem at or above `failOn` (an error by default) throws a `PackValidationException` listing all of
them, so one run shows every problem. Lesser ones are logged through `KoreLogger`.

## The checks

Each check has a kebab-case id, used in the messages, in `# kore:ignore` and in the configuration.

| Id                                | Default | What it catches                                                                                                    |
|-----------------------------------|---------|--------------------------------------------------------------------------------------------------------------------|
| `undefined-function`              | error   | A call of a function or a function tag the pack never defines, in a [command or a resource](#where-references-are-read). |
| `undefined-resource`              | error   | A predicate, loot table or item modifier the pack never defines, used by a [command or a resource](#where-references-are-read). |
| `broken-function-tag`             | error   | A function tag the game fails to load: a required entry that doesn't exist, a required tag that fails, or a cycle. |
| `undefined-advancement-reference` | error   | An advancement whose parent, reward function, reward loot tables or reward recipes the pack never defines.         |
| `missing-macro-argument`          | error   | A call of a macro function with a literal compound lacking one of its `$(variable)`s, which does nothing in game.  |
| `macro-line-without-variable`     | error   | A line starting with `$` that uses no `$(variable)`, which makes the game drop the whole function.                 |
| `variable-outside-macro-line`     | warning | A `$(variable)` on a line that doesn't start with `$`, written as plain text instead of being replaced.            |
| `invalid-path`                    | error   | A namespace or a path with a character outside `a-z 0-9 _ . -` (and `/` in a path), which the game skips.          |
| `invalid-json`                    | error   | A malformed JSON file, or a function tag or advancement of the wrong shape. Only on [external packs](#external-packs). A trailing comma or a comment is only a warning: the game may reject it, and the file is still read. |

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

What sits under `components`, `custom_data` or `tag` is data of its own and is never read.

## Did you mean

A message about an undefined id names the one probably meant, when the pack defines an id of the same kind two edits away
or less, at the same path in another of its namespaces, or with the same file name in another folder. The closest one is
suggested.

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
			failOn = Severity.WARNING // fail the build on warnings too
		}
	}
}
```

- `this -= Check` removes a built-in check, `this += check` appends one that runs after the others.
- `this[Check] = Severity.X` reports the diagnostics of a check with another severity. `Severity` is ordered
  `INFO`, `WARNING`, `ERROR`.
- `failOn` is the lowest severity that fails the build, `Severity.ERROR` by default. The diagnostics below it are logged.
- `externalNamespaces` lists the namespaces of other packs you add files to. Overriding a function of a library in its own
  namespace would otherwise make that namespace look owned, and its missing ids be reported.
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

`suppress()` silences checks for a whole function:

```kotlin
function("legacy") {
	suppress(MacroLineWithoutVariableCheck, VariableOutsideMacroLineCheck)
	addLine("\$say hi")
}
```

`suppress()` covers only the function it is called in, not the function generated from a multi-command `run { }` block of it.
There, put the `comment("kore:ignore <id>")` above the line instead.

## Validating without writing

`validate()` runs every check on the pack as it is and returns the diagnostics, in check order then location order. It runs no
optimization pass, logs nothing and throws nothing, and ignores `enabled`:

```kotlin
val pack = dataPack("my_pack") { function("main") { function("mian") } }

pack.validate().forEach { println(it) }
// [undefined-function] function my_pack:main, line 1: calls `my_pack:mian`, which the pack never defines, did you mean `my_pack:main`?
```

A `Diagnostic` holds its `check`, its `location` (the `id` of the resource, its `kind` and the 1-based `line` in a function),
its `message` and its `severity`. For a pack built with Kore, `line` counts in the lines of the `Function`, so without the
`# Called by` header or the debug `tellraw` markers the written file may start with.

## External packs

The same checks run on a pack that wasn't built with Kore, to check a download or a pack you maintain by hand.
`Validation.validateExternalPack` reads a folder or a `.zip` and returns the diagnostics:

```kotlin
val diagnostics = Validation.validateExternalPack(Path("downloads/some_pack.zip"))
```

The same configuration block is available as its last argument:

```kotlin
Validation.validateExternalPack(Path("downloads/some_pack.zip")) {
	externalNamespaces += "lib"
	this -= UndefinedResourceCheck
}
```

Reading a path is synchronous and needs a real filesystem, so it works on the JVM and Node.js. The overload taking the files
works everywhere, including the browser. It takes the path of each file from the root of the pack, mapped to its content:

```kotlin
Validation.validateExternalPack(mapOf("data/my_pack/function/main.mcfunction" to "function my_pack:missing"))
// [undefined-function] function my_pack:main, line 1: calls `my_pack:missing`, which the pack never defines
```

- A pack nested in a folder (`repo-main/data/...`, like a GitHub archive) is found.
- The `data` folder is checked, and the overlays listed in `pack.mcmeta` only add [definitions](#limits). Other files are
  ignored.
- Line numbers count from the first line of the file.
- A path where nothing exists throws a `FileNotFoundException`.
- `# kore:ignore <id>` above a line works like in Kore. `# kore:ignore-file <id>` as the first line of a `.mcfunction` silences
  the checks it names for the whole file.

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

Add it with `this += NoTodoLines`. `# kore:ignore no-todo-lines` and `suppress(NoTodoLines)` work on it like on a built-in check.
Use `index.isMissing(kind, id)` for a reference check, as in `index.isMissing(ResourceKinds.PREDICATE, "my_pack:is_night")`:
it is `true` only for an id of an owned namespace that the pack never defines, so it never reports another pack or the game.
`ResourceKinds` names the data folders the built-in checks look up, any other folder works as a string (`"worldgen/biome"`).
`function.lines` holds the lines as written, a command split with `\` staying on several of them.

## Limits

- **Merged packs.** With `mergeWithPacks`, the reference checks are skipped, because the files of the merged packs are only
  copied after the pack is checked. The path and macro checks still run.
- **Which commands.** The calls found are `function`, `schedule function`, `return run`, `execute if function`,
  `execute if predicate`, `execute run`, `loot ... loot|fish` and `item modify`. A function called with arguments from data
  (`function ns:f with storage ns:s`) or from a `run_command` action isn't checked for its macro variables.
- **Click events and dialog actions.** The `clickEvent` form of versions before 1.21.5, a text component written as a string,
  a `dynamic/run_command` template and a command with an escape such as `A` aren't read.
- **Resources.** Only the [places listed above](#where-references-are-read) are read. A predicate, loot table or item modifier
  tag isn't checked there, and neither is the predicate of an advancement, an enchantment or a villager trade, or the loot table
  of a function such as `set_loot_table`. Besides those places, the advancement parent and rewards and the function tag entries
  are checked.
- **Unwritable resources.** `validate()` leaves out a resource of a Kore pack that can't be serialized, like an item modifier
  without any function: writing the pack fails on it.
- **Overlays.** A function or a resource defined only in an overlay listed in `pack.mcmeta`
  (`overlays.entries[].directory`) counts as defined, whatever the format range of the overlay. The overlay files themselves
  aren't checked, function tags included, since they may target another game version, and a namespace only an overlay defines
  isn't owned. Without a readable `pack.mcmeta`, no folder is treated as an overlay.
- **External packs.** Beyond its syntax, only the shape of function tags and advancements is checked, so a recipe with a wrong
  field isn't reported. The `.json` files under `function` and `structure` aren't parsed, since the game doesn't read them, and
  the files of the folders renamed in 1.21 define nothing.
- **Invalid ids.** An id with a character outside `a-z 0-9 _ . -` is an error, since the game skips the file.
- **Overriding a library.** A function you override in the namespace of a library makes that namespace look owned, so its
  missing ids are reported. Declare the namespace in `externalNamespaces`.

## What to read next

- [Configuration](/docs/guides/configuration) - every option of the `configuration { }` block
- [Optimization](/docs/guides/optimization) - the passes that run just before validation
- [Macros](/docs/commands/macros) - what `$(variable)` lines are and how to call them
- [Tags](/docs/data-driven/tags) - the function tags the validation reads
