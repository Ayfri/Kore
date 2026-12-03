package io.github.ayfri.kore.arguments.actions

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.commands.Command
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.functions.Macros
import io.github.ayfri.kore.functions.emptyFunction
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Runs a command built from [template] by substituting macro placeholders with matching dialog input values.
 * Undefined macros are replaced with an empty string.
 *
 * The game refuses a template without any `$(variable)`, so [template] must hold at least one.
 */
@Serializable
@SerialName("dynamic/run_command")
data class DynamicRunCommand(
	/** Command template string. Macro names matching dialog input IDs are substituted at runtime. */
	var template: String,
) : Action(), DialogAction {
	init {
		require(Macros.macroPattern.containsMatchIn(template)) {
			"A dynamic/run_command template needs at least one \$(variable), the game refuses it otherwise, got '$template'."
		}
	}
}

/**
 * Dynamically build a command to run, you can use macros with the same names as the inputs, undefined macros will just be replaced with an empty string.
 *
 * ```
 * dynamicRunCommand($$"say Hello $(username)")
 * ```
 */
fun DialogActionContainer.dynamicRunCommand(template: String) = apply { action = DynamicRunCommand(template) }

/** Dynamically build a command to run, you can use macros with the same names as the inputs, undefined macros will just be replaced with an empty string. */
fun DialogActionContainer.dynamicRunCommand(block: Function.() -> Command) = apply {
	val commandLines = emptyFunction { block() }.commandLines
	require(commandLines.size == 1) { "DynamicRunCommand without any Function or Datapack context accepts exactly one command, got ${commandLines.size}." }
	action = DynamicRunCommand(commandLines.single().removePrefix("$"))
}

/** Same as [dynamicRunCommand] with a block run in the context of [dp]. The block must hold exactly one command, using a macro. */
fun DialogActionContainer.dynamicRunCommand(dp: DataPack, block: Function.() -> Command) = apply {
	val commandLines = Function("", "", datapack = dp).apply { block() }.commandLines
	require(commandLines.size == 1) { "A dynamic/run_command action holds exactly one command, got ${commandLines.size}." }
	action = DynamicRunCommand(commandLines.single().removePrefix("$"))
}
