---
root: .components.layouts.MarkdownLayout
title: "Minecraft Function Macros: Dynamic Commands in Kotlin"
nav-title: Macros
description: Write Minecraft function macros in Kotlin to pass dynamic arguments at runtime, call functions with parameters and define reusable macro classes.
keywords: minecraft, datapack, kore, guide, macros, functions
date-created: 2024-04-06
date-modified: 2026-11-11
routeOverride: /docs/commands/macros
---

# Macros

Macros allow dynamic command arguments that are substituted at runtime. They enable creating
reusable functions with parameters. They are one of the runtime tools covered
in [Runtime Logic](/docs/concepts/runtime-logic),
and their values typically come from [data storage](/docs/concepts/data-storage). For basic command usage, see
[Commands](/docs/commands/commands).

Here is a complete pack, the [macros example](/playground#example=macros) of the playground, with the functions Kore generates for it:

{{{ .components.doc.MacrosExample }}}

## Using Macros

To define a macro, use the `macro()` function:

```kotlin
say("I'm gonna use the macro ${macro("foo")}")
```

Inside a Minecraft function:

```kotlin
function("my_function") {
	say("This is my macro: ${macro("bar")}")
}
```

When called, this will substitute the actual text of the macro.

You can also evaluate a list of macros and have fully dynamic commands:

```kotlin 
eval("command", "arg1", "arg2")
// equals to minecraft code:
// $$(command) $(arg1) $(arg2)
```

## Calling functions with macros

You can call a function with macros by using the `arguments` argument.

```kotlin
function("my_function", arguments = nbt { this["bar"] = "baz" })
```

That can also be a DataArgument (block position/entity selector/storage).

```kotlin
function(
	"my_function",
	arguments = allEntities {
		type = EntityTypes.MARKER
		name = "test"
	},
	path = "data.test" // optional path is available
)
```

## Defining Macro Classes

For more complex macro usage, you can create a `Macros` subclass to define your macros:

```kotlin
class MyMacros : Macros() {
	val myMacro by "my_macro"
}
```

Then pass an instance to your function:

```kotlin
function("my_function", ::MyMacros) {
	say(macros.myMacro)
} 
```

Now you can access the macros on the `macros` property.

This also allows validating macros that are required when calling the function with an NBT Compound.

Example:

```kotlin
class TeleportMacros : Macros() {
	val player by "player"
}

dataPack("my_datapack") {
	val teleportToSpawn = function("teleport_to_spawn", ::TeleportMacros) {
		teleport(player(macros.player), vec3())
	}

	load {
		function(teleportToSpawn, arguments = nbt { this["name"] = "jeb_" }) // Will throw an error because function expects "player" macro

		function(teleportToSpawn, arguments = nbt { this["player"] = "jeb_" }) // Works fine
	}
}
```

## Best Practice

When using macros, you can create a function with arguments that calls the function with the macros:

```kotlin
fun main() {
	dataPack("my_datapack") {
		function("teleport_to_spawn") {
			teleport(player(macro("player")), vec3())
		}
	}
}

fun Function.teleportToSpawn(player: String) {
	function("teleport_to_spawn", arguments = nbt { this["player"] = player })
}
```

Then you can call this function with your argument as a macro:

```kotlin
teleportToSpawn("jeb_")
```

## Limitations

- Macros can only be used in functions.
- Macros aren't variables, they are just text substitutions, you can't do operations on them.
- Macros are not type-checked.
- A macro works in a one-command `run { }` of `execute` or `returnRun`, the `$` going at the start of the whole line
  (`$execute as @a run say $(name)`). A `run { }` of several commands isn't possible with macros because it becomes a
  generated function called without the macro arguments: call your own function with `function(name, arguments)` instead.
- It would be very difficult and long for Kore to allow macros as any argument of commands because of the wide variety of argument types and contexts in Minecraft commands.
