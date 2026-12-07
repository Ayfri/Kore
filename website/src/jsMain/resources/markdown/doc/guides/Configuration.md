---
root: .components.layouts.MarkdownLayout
title: "Datapack Configuration: Pretty JSON, Function Folder"
nav-title: Configuration
description: Tune how Kore serializes your datapack - pretty-printed JSON, indentation, the generated functions folder, and debug comments on generated function calls.
keywords: kore configuration, datapack pretty print, datapack json formatting, generated functions folder, kore settings, minecraft datapack debug, generated_scopes, mcfunction output
date-created: 2024-04-06
date-modified: 2026-12-02
routeOverride: /docs/guides/configuration
---

# DataPack configuration

The `configuration { }` block controls **how Kore writes** your pack: JSON formatting, the naming of the functions
Kore generates on your behalf, the [optimization passes](/docs/guides/optimization) and the
[validation](/docs/guides/validation) of the finished pack, both run before writing. All options are listed at the bottom
of this page.

It does **not** control *where* output goes or *what shape* it takes - that is `path` plus your choice of `generate()`,
`generateZip()` or `generateJar()`, covered in [Pack Setup & Output](/docs/guides/creating-a-datapack).

None of these settings change in-game behavior. They exist to make development and debugging easier, and releases
leaner.

## Example

```kotlin
dataPack("mypack") {
	configuration {
		prettyPrint = true
		prettyPrintIndent = "  "
	}

	// ... rest of datapack code
}
```

## `prettyPrint`

When `prettyPrint` is `true`, Kore's shared `Json` encoder formats JSON resources (advancements, tags, recipes, worldgen
JSON, `pack.mcmeta`, etc.) with line breaks and indentation. When `false`, output is compact (smaller files, slightly
faster I/O).

- Default: `false` (release-friendly; smaller packs).
- Set `true` when you want readable diffs in version control or easier manual inspection while developing.

`prettyPrint` does not change game behavior; it only affects on-disk JSON layout.

## Indentation (`prettyPrintIndent`)

`prettyPrintIndent` is the indent string passed to Kotlin serialization when `prettyPrint` is enabled. The default is a
single tab (`"\t"`). Common choices are `"\t"`, `"  "`, or `"    "`.

For **TOML** serialization (used for some generated files), Kore maps the indent string
to [ktoml](https://github.com/akuleshov7/ktoml) styles: tab, two spaces, and four spaces get proper TOML indentation;
other values fall back to no extra indentation for TOML output. Matching your JSON indent to one of those three keeps
JSON and TOML visually consistent.

## Generated function folder (`generatedFunctionsFolder`)

Kore may emit **generated** `.mcfunction` files (for example when `execute` chains are lowered into separate functions).
Those files are placed under:

`data/<namespace>/function/<generatedFunctionsFolder>/...`

The default folder name is `generated_scopes` (see `DataPack.DEFAULT_GENERATED_FUNCTIONS_FOLDER` in the Kore source).
Change `generatedFunctionsFolder` if you want a different directory name (shorter paths, naming that matches your
project, or avoiding clashes with hand-written `function/` trees).

## Callers of generated functions (`generateCommentOfGeneratedFunctionCall`)

When `generateCommentOfGeneratedFunctionCall` is `true`, every generated function starts with one comment per function
calling it, so you can trace a `generated_scopes/` file back to the code that produced it:

```mcfunction
# Called by my_pack:shop/buy
# Called by my_pack:shop/sell
give @s minecraft:diamond
tellraw @s "Done!"
```

A function calling it through a function tag (`#minecraft:tick`) isn't listed. The comments are added when the pack is
written, so they never change the hash in a generated function's name. Default: `false`. Turn it on while debugging or
learning generated control flow; turn it off for minimal `.mcfunction` output in releases.

## Logging

Kore and its modules print their progress, warnings and errors (validation diagnostics, merged packs, optimization
summaries, bindings downloads) through `KoreLogger`, a global object shared by every pack in the process. Raise its `level`
to hide them, or replace its `handler` to send them to your own logger:

```kotlin
KoreLogger.level = KoreLogger.Level.WARN // keeps warnings and errors, hides progress lines
KoreLogger.level = KoreLogger.Level.OFF // silent

KoreLogger.handler = { level, message ->
	when (level) {
		KoreLogger.Level.ERROR -> logger.error(message)
		KoreLogger.Level.WARN -> logger.warn(message)
		else -> logger.info(message)
	}
}
```

The default handler prints to the standard output with a yellow `Warning` or red `Error` label, the `[rule]` or
`[kore:pass]` tag in bold and the code in cyan. A handler of your own gets the plain message, code between backticks.

## Development vs release setups

The defaults are release-oriented (compact JSON, no comments). While developing, flipping both booleans makes the output
far easier to read:

| Concern | Development | Release |
|---------|-------------|---------|
| `prettyPrint` | `true` for readable JSON and clean git diffs | `false` for smaller files |
| `generateCommentOfGeneratedFunctionCall` | `true` to trace where a generated function came from | `false` for lean `.mcfunction` output |
| Output mode | `generate()` into a world's `datapacks` folder | `generateZip()`, or `generateJar()` when shipping as a mod |

Keep one `dataPack { }` definition and branch on a build constant, or use separate `main`/`debug` entry points,
depending on your Gradle setup:

```kotlin
val debug = System.getenv("KORE_DEBUG") != null

dataPack("mypack") {
	configuration {
		prettyPrint = debug
		generateCommentOfGeneratedFunctionCall = debug
	}
}
```

## Reference

| Option                                   | Description                                                                          | Default              |
|------------------------------------------|--------------------------------------------------------------------------------------|----------------------|
| `generateCommentOfGeneratedFunctionCall` | List the callers of each generated function in comments atop it.                     | `false`              |
| `generatedFunctionsFolder`               | Subfolder under `function/` for generated `.mcfunction` files.                       | `"generated_scopes"` |
| `optimization`                           | Whole-pack passes run before writing, see [Optimization](/docs/guides/optimization). | disabled             |
| `prettyPrint`                            | Pretty-print JSON resources.                                                         | `false`              |
| `prettyPrintIndent`                      | Indent string when pretty-printing JSON.                                             | `"\t"`               |
| `validation`                             | Checks run on the finished pack, see [Validation](/docs/guides/validation).          | enabled              |

## What to read next

- [Pack Setup & Output](/docs/guides/creating-a-datapack) - metadata, output location, and packaging
- [Functions](/docs/commands/functions) - what produces the generated functions this page names
- [Execute](/docs/commands/execute) - the main source of generated scope functions
- [Optimization](/docs/guides/optimization) - the passes cleaning up the finished pack
- [Validation](/docs/guides/validation) - the rules reporting a mistyped command or a missing function
