package io.github.ayfri.kore.strings

import io.github.ayfri.kore.OopConstants
import io.github.ayfri.kore.arguments.enums.Relation
import io.github.ayfri.kore.commands.data
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.functions.FunctionWithMacros
import io.github.ayfri.kore.functions.Macros
import io.github.ayfri.kore.functions.getValue
import io.github.ayfri.kore.scoreboard.add
import io.github.ayfri.kore.scoreboard.copyTo
import io.github.ayfri.kore.scoreboard.score
import io.github.ayfri.kore.scoreboard.set

private const val JOIN_SEPARATOR_KEY = "${INTERNAL_NAME_PREFIX}join_sep"

/** Macros for the `kore_string_join_step` helper. */
class JoinStepMacros internal constructor() : Macros() {
	val dst by "dst"
	val index by "index"
	val listPath by "listPath"
}

/**
 * Step helper appending `list[index]` to the destination string, prefixed by the staged separator
 * for every element but the first, then recursing while elements remain.
 */
internal fun DynamicStringRuntime.joinStepHelper(): FunctionWithMacros<JoinStepMacros> =
	ensure(OopConstants.stringJoinStepMacroName, ::JoinStepMacros) {
		val args = argsPath(OopConstants.stringJoinStepMacroName)
		val dst = heapPath(macros.dst)
		val index = scratchScore("#${INTERNAL_NAME_PREFIX}join_i")
		val size = scratchScore("#${INTERNAL_NAME_PREFIX}join_size")

		addLine(
			"execute if score ${index.holder} ${index.objective} matches 1.. run data modify storage $libStorage $dst " +
				"append string storage $libStorage ${tmpPath(JOIN_SEPARATOR_KEY)}"
		)
		addLine(
			"data modify storage $libStorage $dst append string storage $libStorage ${macros.listPath}[${macros.index}]"
		)
		index.add(1)
		index.copyTo(libStorageArg, "$args.index")
		callIf(OopConstants.stringJoinStepMacroName, args) { score(index, Relation.LESS_THAN, size) }
	}

/**
 * Concatenates every element of this list into [target], inserting [separator] between them and
 * wrapping the result with [prefix] and [postfix], mirroring [kotlin.collections.joinToString].
 *
 * [target] is overwritten, and an empty list leaves it as `prefix + postfix`.
 *
 * ```
 * ["a", "b"].join(", ", out)                               // out = "a, b"
 * ["a", "b"].join(", ", out, prefix = "[", postfix = "]")  // out = "[a, b]"
 * ```
 */
context(fn: Function)
fun KoreStringList.join(
	separator: String,
	target: DynamicString,
	prefix: String = "",
	postfix: String = "",
) {
	val step = runtime.joinStepHelper()
	val args = runtime.argsPath(OopConstants.stringJoinStepMacroName)

	target.set(prefix)
	fn.data(runtime.libStorageArg) {
		modify(runtime.tmpPath(JOIN_SEPARATOR_KEY), separator)
		modify("$args.dst", target.name)
		modify("$args.listPath", nbtPath)
	}

	val index = runtime.scratchScore("#${INTERNAL_NAME_PREFIX}join_i")
	val sizeCursor = size("#${INTERNAL_NAME_PREFIX}join_size")
	index.set(0)
	index.copyTo(runtime.libStorageArg, "$args.index")
	fn.callIf(step.name, args) { score(index, Relation.LESS_THAN, sizeCursor) }

	if (postfix.isNotEmpty()) target.append(postfix)
}
