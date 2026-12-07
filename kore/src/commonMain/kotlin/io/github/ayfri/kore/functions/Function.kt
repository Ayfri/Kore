package io.github.ayfri.kore.functions

import io.github.ayfri.kore.Configuration
import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.arguments.actions.runCommand
import io.github.ayfri.kore.arguments.actions.suggestCommand
import io.github.ayfri.kore.arguments.chatcomponents.*
import io.github.ayfri.kore.arguments.chatcomponents.hover.showText
import io.github.ayfri.kore.arguments.colors.Color
import io.github.ayfri.kore.arguments.types.literals.allPlayers
import io.github.ayfri.kore.arguments.types.resources.FunctionArgument
import io.github.ayfri.kore.arguments.types.resources.tagged.FunctionTagArgument
import io.github.ayfri.kore.commands.Command
import io.github.ayfri.kore.commands.command
import io.github.ayfri.kore.commands.function
import io.github.ayfri.kore.commands.tellraw
import io.github.ayfri.kore.features.tags.functionTag
import io.github.ayfri.kore.optimization.utils.InlineArgument
import io.github.ayfri.kore.utils.ifNotEmpty

/**
 * Represents a Minecraft function (.mcfunction) being built in memory.
 *
 * This class collects lines (commands and comments) and is able to write
 * the final `.mcfunction` file when requested. It also supports a debug
 * mode that injects `tellraw` commands showing the executed commands.
 *
 * Docs: https://kore.ayfri.com/docs/commands/functions
 * Macro reference: https://kore.ayfri.com/docs/commands/macros
 *
 * @param name the function name (without extension)
 * @param namespace the function namespace, defaults to `minecraft`
 * @param directory optional directory within `data/<namespace>/functions/`
 * @param datapack the owning [DataPack] instance
 */
open class Function(
	override val name: String,
	override val namespace: String = "minecraft",
	override var directory: String = "",
 	val datapack: DataPack,
) : FunctionArgument {
	private var debug = false
	internal var nextLineHasMacro = false
	internal val suppressedChecks = mutableSetOf<String>()
	val lines = mutableListOf<String>()
	val commands = mutableListOf<Command>()
	/** A fresh filtered copy of [lines] on each access, read it once into a local when using it several times. */
	val commandLines get() = lines.filter(::isCommandLine)
	val isInlinable get() = lines.count(::isCommandLine) == 1

	private fun isCommandLine(line: String) = line.isNotBlank() && !line.startsWith('#')

	/** Adds an empty blank line to the function. */
	fun addBlankLine() = lines.add("")

	private fun handleMacro(line: String): String {
		if (nextLineHasMacro) {
			if (Macros.macroPattern in line && !line.startsWith('$')) return "$$line"
			nextLineHasMacro = false
		}

		return line
	}

	/**
	 * Adds a raw line (usually a command or a comment) to the function.
	 * The line will be processed to handle macros before being stored.
	 */
	open fun addLine(line: String) = handleMacro(line).also { lines += it.split("\n") }

	/**
	 * Adds a [Command] to the function and stores its string form.
	 * Line breaks inside it (e.g. from a text component) are escaped as `\n`/`\r`, as a raw one would split the command in two.
	 * When debug mode is enabled, a `tellraw` entry showing the command
	 * will also be appended.
	 * Returns the given [Command] for fluent usage.
	 */
	open fun addLine(command: Command): Command {
		commands += command
		command.arguments.forEach { if (it is InlineArgument<*>) it.record(datapack) }
		lines += handleMacro(command.toString().replace("\r", "\\r").replace("\n", "\\n"))

		if (nextLineHasMacro) command.hasMacro = true

		if (debug) lines += "tellraw @a ${
			textComponent("/$command") {
				clickEvent {
					suggestCommand { 
						command
					}
				}

				hoverEvent {
					showText("Click to copy command") {
						italic = true
						color = Color.GRAY
					}
				}
			}.toJsonString()
		}"

		return command
	}

	/** Adds a comment line (starts with '#'). */
	open fun comment(comment: String) {
		lines.add("# $comment")
	}

	/**
	 * Returns the output path of this function inside the datapack (relative).
	 * Example: `data/<namespace>/function/<directory>/<name>.mcfunction`.
	 */
	fun getFinalPath() = "data/$namespace/function/${directory.ifNotEmpty { "$it/" }}$name.mcfunction"

	/** The `.mcfunction` file content, wrapped in the start/finish `tellraw` markers of [startDebug] while debug mode is on. */
	internal fun fileContent(): String {
		if (!debug) return toString()

		fun marker(prefix: String) = command("tellraw", allPlayers(), (textComponent(prefix, Color.GRAY) {
			italic = true
		} + textComponent(asId(), Color.WHITE) {
			bold = true
			italic = true

			clickEvent {
				runCommand {
					function(this@Function)
				}
			}

			hoverEvent {
				showText("Click to execute function") {
					italic = true
					color = Color.GRAY
				}
			}
		}).asJsonArg()).toString()

		return (listOf(marker("Running function ")) + lines + marker("Finished running function ")).joinToString("\n")
	}

	/** Clears all lines from the function. Useful for reusing the instance. */
	open fun clearLines() = lines.clear()

	/** Enable debug mode which augments the function with tellraw messages. */
	open fun startDebug() {
		debug = true
	}

	/** Disable debug mode. */
	open fun endDebug() {
		debug = false
	}

	/**
	 * Runs the provided [block] with debug mode enabled for the duration
	 * of the block, then disables debug mode.
	 */
	open fun debug(block: Function.() -> Unit) {
		startDebug()
		apply(block)
		endDebug()
	}

	/** Convenience helper to send a debug chat message with optional color. */
	open fun debug(text: String, color: Color? = null, options: ChatComponent.() -> Unit = {}) = debug(textComponent(text) {
		color?.let { this.color = it }
		options()
	})

	/** Sends a `tellraw` debug message to all players. */
	open fun debug(textComponent: ChatComponents) = tellraw(allPlayers(), textComponent)

	override fun toString() = lines.joinToString("\n")
}

/**
 * Creates a new function with a name and a lambda block.
 * You can also specify the namespace and the directory of the function.
 */
fun DataPack.function(name: String, namespace: String = this.name, directory: String = "", block: Function.() -> Unit) =
	addFunction(Function(name, namespace, directory, this).apply(block))

/**
 * Generates a function with a name and a lambda block.
 * The directory of the generated function is [Configuration.generatedFunctionsFolder] which by default is equal to [DataPack.DEFAULT_GENERATED_FUNCTIONS_FOLDER].
 *
 * **Note:** Generated functions with same content will be merged into one function, the first one will be used and the others will be ignored.
 */
fun DataPack.generatedFunction(name: String, namespace: String = this.name, directory: String = "", block: Function.() -> Unit) =
	addGeneratedFunction(
		Function(name, namespace, "${configuration.generatedFunctionsFolder}${directory.ifNotEmpty { "/$it" }}", this).apply(block)
	)

/**
 * Names a function after [prefix] and a hash of its [lines], so the name is stable across runs and platforms, unlike an
 * identity `hashCode()` of the lambda building it.
 * ```
 * generatedFunctionName("tick", listOf("say hi")) // "tick_<hex hash>", the same on every run, JVM or JS
 * ```
 */
fun generatedFunctionName(prefix: String, lines: List<String>) = "${prefix}_${lines.hashCode().toUInt().toString(16)}"

/**
 * Generates a function named with [generatedFunctionName], from [prefix] and the lines [block] produces. Two calls
 * building the same body share one function.
 * ```
 * hashedGeneratedFunction("on_click") { say("hi") } // generated_scopes/on_click_<hex hash>
 * ```
 */
fun DataPack.hashedGeneratedFunction(prefix: String, namespace: String = this.name, directory: String = "", block: Function.() -> Unit) =
	Function(prefix, namespace, directory, this).apply(block).lines.let { body ->
		generatedFunction(generatedFunctionName(prefix, body), namespace, directory) { lines += body }
	}

/**
 * The scratch function collecting the commands of a `run { }` block of [caller]. Its name holds its position in the caller
 * (`foo_3`), so the names helpers derive from `name` and `lines.size` stay unique, while the function it generates is named
 * after [root].
 */
internal class RunScope(caller: Function) : Function("${caller.name}_${caller.lines.size}", caller.namespace, caller.directory, caller.datapack) {
	val root: Function = (caller as? RunScope)?.root ?: caller
}

internal fun Function.runScope() = RunScope(this)

/** The `_<hash>` of [generatedFunctionName], with a digit so a name ending in a word of hex letters (`_add`, `_bed`) keeps it. */
private val trailingHash = Regex("_(?=[0-9a-f]*[0-9])[0-9a-f]{4,8}$")

/**
 * Generates the function holding the [body] of a multi-command `run { }` block of this function, in the namespace of the
 * function the block is written in and named after it, so it can be told apart in game: `my_ns:generated_scopes/tick_1a2b3c`
 * for a block of `my_ns:tick`. A caller that is itself generated gives its name without its hash, so nesting doesn't stack
 * hashes (`tick_1a2b3c_4d5e6f`). A body already generated elsewhere reuses that function, named after its first caller,
 * whatever its namespace.
 */
internal fun Function.generatedRunFunction(body: List<String>): FunctionArgument {
	require(body.none { it.trimStart().startsWith('$') }) {
		"A `run { }` or `returnRun { }` block of several commands can't hold a macro line, as the game calls its generated function " +
			"without arguments: call a macro function of your own with its arguments instead."
	}
	val caller = (this as? RunScope)?.root ?: this
	val generatedFolder = datapack.configuration.generatedFunctionsFolder
	val callerName = caller.name.substringAfterLast('/')
	val prefix = if (generatedFolder.isNotEmpty() && caller.directory.startsWith(generatedFolder)) callerName.replace(trailingHash, "") else callerName
	return datapack.generatedFunction(generatedFunctionName(prefix.ifEmpty { "generated" }, body), caller.namespace.ifEmpty { datapack.name }) {
		lines += body
	}
}

/** Generate a function and register it in the load tag, executed once on world load, or when a `/reload` is executed. */
fun DataPack.load(name: String? = null, namespace: String = this.name, directory: String = "", block: Function.() -> Unit) =
	addToMinecraftTag("load", name, block, namespace, directory)

/** Generate a function and register it in the tick tag, executed every tick, 20 times per second. */
fun DataPack.tick(name: String? = null, namespace: String = this.name, directory: String = "", block: Function.() -> Unit) =
	addToMinecraftTag("tick", name, block, namespace, directory)

/** Generate a function and register it in a tag. */
private fun DataPack.addToMinecraftTag(
	fileName: String,
	functionName: String?,
	block: Function.() -> Unit,
	namespace: String = this.name,
	directory: String,
): FunctionArgument {
	val generatedFunction = when (functionName) {
		null -> hashedGeneratedFunction(fileName, namespace, directory, block)
		else -> generatedFunction(functionName, namespace, directory, block)
	}
	functionTag(fileName, namespace = "minecraft") {
		val id = generatedFunction.asId()
		if (values.none { it.name == id }) this += id
	}

	return generatedFunction
}

/**
 * Registers the function in a tag.
 *
 * ```
 * function("tick", directory = "game") { setTag("tick", "minecraft") } // adds `my_pack:game/tick` to `#minecraft:tick`
 * ```
 */
fun Function.setTag(
	tagFile: String,
	tagNamespace: String = namespace,
	entryNamespace: String = namespace,
	entryIsTag: Boolean = false,
	entryIsRequired: Boolean? = null,
) = datapack.functionTag(tagFile, tagNamespace) {
	add(asId().substringAfter(':'), entryNamespace, entryIsTag, entryIsRequired)
}

/**
 * Registers the function in a tag.
 *
 * ```
 * function("setup", directory = "game") { setTag(FunctionTagArgument("hooks", "lib")) } // adds `my_pack:game/setup` to `#lib:hooks`
 * ```
 */
fun Function.setTag(
	tag: FunctionTagArgument,
	entryNamespace: String = namespace,
	entryIsTag: Boolean = false,
	entryIsRequired: Boolean? = null,
) = datapack.functionTag(tag.name, tag.namespace) {
	add(asId().substringAfter(':'), entryNamespace, entryIsTag, entryIsRequired)
}
