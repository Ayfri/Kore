package io.github.ayfri.kore.strings

import io.github.ayfri.kore.OopConstants
import io.github.ayfri.kore.arguments.numbers.ranges.rangeOrIntStart
import io.github.ayfri.kore.commands.data
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.functions.FunctionWithMacros
import io.github.ayfri.kore.functions.Macros
import io.github.ayfri.kore.scoreboard.add
import io.github.ayfri.kore.scoreboard.copyFrom
import io.github.ayfri.kore.scoreboard.copyTo
import io.github.ayfri.kore.scoreboard.remove
import io.github.ayfri.kore.scoreboard.score

/** Empty macros holder used by the reverse tail function (the loop uses score-based state). */
class ReverseMacros internal constructor() : Macros()

/** Scratch heap slot used to extract a single character each reverse iteration. */
private const val REVERSE_ACCUMULATOR = "${INTERNAL_NAME_PREFIX}rev_out"
private const val REVERSE_SCRATCH = "${INTERNAL_NAME_PREFIX}reverse_scratch"

/**
 * Emits the re-entrant tail function that consumes one character per iteration. Relies on the
 * substring and concat macro functions being registered.
 */
internal fun DynamicStringRuntime.reverseTailHelper(): FunctionWithMacros<ReverseMacros> =
	ensure(OopConstants.stringReverseMacroName, ::ReverseMacros) {
		substringHelper()

		val subArgs = argsPath(OopConstants.stringSubstringMacroName)
		val iCursor = scratchScore("#${INTERNAL_NAME_PREFIX}rev_i")
		val ip1 = scratchScore("#${INTERNAL_NAME_PREFIX}rev_ip1")

		iCursor.copyTo(libStorageArg, "$subArgs.start")
		ip1.copyFrom(iCursor)
		ip1.add(1)
		ip1.copyTo(libStorageArg, "$subArgs.end")

		callMacro(OopConstants.stringSubstringMacroName, libStorageArg, subArgs)

		data(libStorageArg) {
			modify(heapPath(REVERSE_ACCUMULATOR)) { append(libStorageArg, heapPath(REVERSE_SCRATCH), null, null) }
		}

		iCursor.remove(1)
		callIf(OopConstants.stringReverseMacroName) { score(iCursor, rangeOrIntStart(0)) }
	}

/**
 * Reverses the content of this string and writes the result into [target] (defaults to `this`).
 *
 * Implemented as a recursive tail function that walks the string from its last character down to
 * the first one, appending each character to an accumulator. The depth of the recursion matches
 * the length of the source string and is therefore bounded by Minecraft's
 * [Gamerules.MAX_COMMAND_SEQUENCE_LENGTH](https://minecraft.wiki/w/Game_rule#Miscellaneous) limit (65 536 by default).
 *
 * ```
 * "kore".reverse()  // "erok"
 * ```
 */
context(fn: Function)
fun DynamicString.reverse(target: DynamicString = this): DynamicString {
	val rt = fn.datapack.requireDynamicStringRuntime()
	val tail = rt.reverseTailHelper()

	val accumulator = rt.scratchString(REVERSE_ACCUMULATOR)
	accumulator.set("")

	val subArgs = rt.argsPath(OopConstants.stringSubstringMacroName)
	fn.data(rt.libStorageArg) {
		modify("$subArgs.src", name)
		modify("$subArgs.dst", REVERSE_SCRATCH)
	}

	val iCursor = rt.scratchScore("#${INTERNAL_NAME_PREFIX}rev_i")
	iCursor.copyFrom(length("#${INTERNAL_NAME_PREFIX}rev_len"))
	iCursor.remove(1)

	fn.callIf(tail.name) { score(iCursor, rangeOrIntStart(0)) }

	if (target != accumulator) target.setFrom(accumulator)
	return target
}

/** Expression form of [reverse]: writes the reversed value into a fresh anonymous slot. */
context(fn: Function)
fun DynamicString.reversed(): DynamicString = reverse(runtime.tempString())
