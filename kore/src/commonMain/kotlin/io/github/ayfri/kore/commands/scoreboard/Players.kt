package io.github.ayfri.kore.commands.scoreboard

import io.github.ayfri.kore.arguments.chatcomponents.ChatComponents
import io.github.ayfri.kore.arguments.chatcomponents.PlainTextComponent
import io.github.ayfri.kore.arguments.chatcomponents.textComponent
import io.github.ayfri.kore.arguments.colors.Color
import io.github.ayfri.kore.arguments.types.ScoreHolderArgument
import io.github.ayfri.kore.arguments.types.literals.int
import io.github.ayfri.kore.arguments.types.literals.literal
import io.github.ayfri.kore.commands.Command
import io.github.ayfri.kore.commands.command
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.utils.encodeToSnbt
import kotlin.math.abs

class Players(private val fn: Function) {
	/**
	 * Adds [score] to the score of [target], a negative [score] being written as a `remove`, the game only taking positive amounts:
	 * ```
	 * add(self(), "kills", -2) // scoreboard players remove @s kills 2
	 * ```
	 */
	fun add(target: ScoreHolderArgument, objective: String, score: Int) = change(target, objective, score, "add", "remove")

	/** Writes `scoreboard players <positive|negative> <target> <objective> <|amount|>`, the game only taking amounts from `0`. */
	private fun change(target: ScoreHolderArgument, objective: String, amount: Int, positive: String, negative: String): Command {
		require(amount != Int.MIN_VALUE) { "scoreboard players $positive can't take ${Int.MIN_VALUE}, its opposite doesn't fit in an int." }
		val subcommand = if (amount < 0) negative else positive
		return fn.addLine(command("scoreboard", literal("players"), literal(subcommand), target, literal(objective), int(abs(amount))))
	}

	fun clearDisplayName(target: ScoreHolderArgument, objective: String) = fn.addLine(
		command(
			"scoreboard",
			literal("players"),
			literal("display"),
			literal("name"),
			target,
			literal(objective),
		)
	)

	fun clearDisplayNumberFormat(target: ScoreHolderArgument, objective: String) = fn.addLine(
		command(
			"scoreboard",
			literal("players"),
			literal("display"),
			literal("numberformat"),
			target,
			literal(objective),
		)
	)

	fun displayName(target: ScoreHolderArgument, objective: String, displayName: ChatComponents) = fn.addLine(
		command(
			"scoreboard",
			literal("players"),
			literal("display"),
			literal("name"),
			target,
			literal(objective),
			displayName.asSnbtArg()
		)
	)

	fun displayName(
		target: ScoreHolderArgument,
		objective: String,
		displayName: String,
		color: Color? = null,
		block: PlainTextComponent.() -> Unit = {},
	) =
		displayName(target, objective, textComponent(displayName, color, block))

	fun displayNumberFormatBlank(target: ScoreHolderArgument, objective: String) = fn.addLine(
		command(
			"scoreboard",
			literal("players"),
			literal("display"),
			literal("numberformat"),
			target,
			literal(objective),
			literal("blank")
		)
	)

	fun displayNumberFormatFixed(target: ScoreHolderArgument, objective: String, fixed: ChatComponents) = fn.addLine(
		command(
			"scoreboard",
			literal("players"),
			literal("display"),
			literal("numberformat"),
			target,
			literal(objective),
			literal("fixed"),
			fixed.asSnbtArg()
		)
	)

	fun displayNumberFormatFixed(
		target: ScoreHolderArgument,
		objective: String,
		fixed: String,
		color: Color? = null,
		block: PlainTextComponent.() -> Unit = {},
	) = displayNumberFormatFixed(target, objective, textComponent(fixed, color, block))

	fun displayNumberFormatStyled(target: ScoreHolderArgument, objective: String, style: Style) = fn.addLine(
		command(
			"scoreboard",
			literal("players"),
			literal("display"),
			literal("numberformat"),
			target,
			literal(objective),
			literal("styled"),
			literal(encodeToSnbt(style))
		)
	)

	fun displayNumberFormatStyled(target: ScoreHolderArgument, objective: String, block: Style.() -> Unit) =
		displayNumberFormatStyled(target, objective, Style().apply(block))

	fun enable(target: ScoreHolderArgument, objective: String) =
		fn.addLine(command("scoreboard", literal("players"), literal("enable"), target, literal(objective)))

	fun get(target: ScoreHolderArgument, objective: String) =
		fn.addLine(command("scoreboard", literal("players"), literal("get"), target, literal(objective)))

	fun list(target: ScoreHolderArgument? = null) =
		fn.addLine(command("scoreboard", literal("players"), literal("list"), target))

	fun operation(
		target: ScoreHolderArgument,
		objective: String,
		operation: Operation,
		source: ScoreHolderArgument,
		sourceObjective: String,
	) = fn.addLine(
		command(
			"scoreboard",
			literal("players"),
			literal("operation"),
			target,
			literal(objective),
			operation,
			source,
			literal(sourceObjective)
		)
	)

	/** Removes [score] from the score of [target], a negative [score] being written as an `add`, see [add]. */
	fun remove(target: ScoreHolderArgument, objective: String, score: Int) = change(target, objective, score, "remove", "add")

	fun reset(target: ScoreHolderArgument, objective: String? = null) =
		fn.addLine(command("scoreboard", literal("players"), literal("reset"), target, literal(objective)))

	fun set(target: ScoreHolderArgument, objective: String, score: Int) =
		fn.addLine(command("scoreboard", literal("players"), literal("set"), target, literal(objective), int(score)))
}
