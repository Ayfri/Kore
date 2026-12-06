package io.github.ayfri.kore.strings

import io.github.ayfri.kore.OopConstants
import io.github.ayfri.kore.arguments.enums.Relation
import io.github.ayfri.kore.arguments.numbers.ranges.rangeOrIntStart
import io.github.ayfri.kore.commands.data
import io.github.ayfri.kore.commands.execute.ExecuteCondition
import io.github.ayfri.kore.commands.execute.execute
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.functions.FunctionWithMacros
import io.github.ayfri.kore.functions.Macros
import io.github.ayfri.kore.functions.getValue
import io.github.ayfri.kore.scoreboard.copyFrom
import io.github.ayfri.kore.scoreboard.copyTo
import io.github.ayfri.kore.scoreboard.plusAssign
import io.github.ayfri.kore.scoreboard.score
import io.github.ayfri.kore.scoreboard.set

/** Macros for the `kore_string_split_step` helper. */
class SplitStepMacros internal constructor() : Macros() {
	val listPath by "listPath"
}

/** Empty macros holder for the split controller. */
class SplitMacros internal constructor() : Macros()

private const val SPLIT_SCRATCH = "${INTERNAL_NAME_PREFIX}split_scratch"

/**
 * Step helper that:
 * 1. Calls the find controller to locate the next delimiter occurrence at or after `#split_start`.
 * 2. Extracts the substring `src[#split_start .. #find]` (or `src[#split_start .. #src_len]` if no match).
 * 3. Appends the extracted substring to the target list.
 * 4. Updates `#split_start` and recurses when a delimiter was found.
 */
internal fun DynamicStringRuntime.splitStepHelper(): FunctionWithMacros<SplitStepMacros> =
	ensure(OopConstants.stringSplitStepMacroName, ::SplitStepMacros) {
		findControllerHelper()
		substringHelper()
		val subArgs = argsPath(OopConstants.stringSubstringMacroName)

		val splitStart = scratchScore("#${INTERNAL_NAME_PREFIX}split_start")
		val splitEnd = scratchScore("#${INTERNAL_NAME_PREFIX}split_end")
		val splitSrcLen = scratchScore("#${INTERNAL_NAME_PREFIX}split_srclen")
		val findI = scratchScore("#${INTERNAL_NAME_PREFIX}find_i")
		val findBound = scratchScore("#${INTERNAL_NAME_PREFIX}find_bound")
		val findResult = scratchScore(FIND_RESULT_HOLDER)
		val findSubLen = scratchScore("#${INTERNAL_NAME_PREFIX}find_sublen")
		val found: ExecuteCondition.() -> Unit = { score(findResult, rangeOrIntStart(0)) }

		findI.copyFrom(splitStart)
		findResult.set(-1)
		callIf(OopConstants.stringFindMacroName) { score(findI, Relation.LESS_THAN_OR_EQUAL_TO, findBound) }

		splitEnd.copyFrom(splitSrcLen)
		execute {
			ifCondition(found)
			run { splitEnd.copyFrom(findResult) }
		}

		splitStart.copyTo(libStorageArg, "$subArgs.start")
		splitEnd.copyTo(libStorageArg, "$subArgs.end")
		callMacro(OopConstants.stringSubstringMacroName, libStorageArg, subArgs)

		addLine(
			"data modify storage $libStorage ${macros.listPath} append from " +
				"storage $libStorage ${heapPath(SPLIT_SCRATCH)}"
		)

		execute {
			ifCondition(found)
			run { splitStart.copyFrom(findResult) }
		}
		execute {
			ifCondition(found)
			run { splitStart += findSubLen }
		}
		callIf(OopConstants.stringSplitStepMacroName, argsPath(OopConstants.stringSplitStepMacroName)) {
			found()
			score(splitStart, Relation.LESS_THAN_OR_EQUAL_TO, splitSrcLen)
		}
	}

context(fn: Function)
private fun DynamicString.beginSplit(delimiter: StringPart, target: KoreStringList) {
	if (delimiter is StringPart.Literal) require(delimiter.value.isNotEmpty()) { "split delimiter must not be empty." }
	val step = runtime.splitStepHelper()
	target.clear()

	val delimPath = runtime.tmpPath("${INTERNAL_NAME_PREFIX}split_delim")
	val findArgs = runtime.argsPath(OopConstants.stringFindStepMacroName)
	val stepArgs = runtime.argsPath(OopConstants.stringSplitStepMacroName)
	val subArgs = runtime.argsPath(OopConstants.stringSubstringMacroName)

	runtime.writePart(fn, delimiter, delimPath)
	fn.data(runtime.libStorageArg) {
		modify("$findArgs.src", name)
		modify("$findArgs.needlePath", delimPath)
		modify("$stepArgs.listPath", target.nbtPath)
		modify("$subArgs.src", name)
		modify("$subArgs.dst", SPLIT_SCRATCH)
	}

	val findSubLen = runtime.scratchScore("#${INTERNAL_NAME_PREFIX}find_sublen")
	val findBound = runtime.scratchScore("#${INTERNAL_NAME_PREFIX}find_bound")
	val splitStart = runtime.scratchScore("#${INTERNAL_NAME_PREFIX}split_start")

	val srcLen = length("#${INTERNAL_NAME_PREFIX}split_srclen")
	runtime.writePartLength(delimiter, delimPath, findSubLen)
	findBound.copyFrom(srcLen)
	subtractPartLength(delimiter, findBound, findSubLen)
	splitStart.set(0)

	fn.callIf(step.name, stepArgs) {
		// An empty runtime delimiter matches at the cursor without ever advancing it, so the loop is guarded.
		if (delimiter is StringPart.Ref) score(findSubLen, rangeOrIntStart(1))
		score(splitStart, Relation.LESS_THAN_OR_EQUAL_TO, srcLen)
	}
}

/**
 * Splits this string on the given literal [delimiter] and writes the resulting tokens into [target].
 *
 * Clears [target] first. Empty tokens are preserved when two delimiters are adjacent or at the
 * string boundaries (Kotlin semantics).
 *
 * ```
 * "a,b,,c".split(",", out)  // out = ["a", "b", "", "c"]
 * ```
 */
context(fn: Function)
fun DynamicString.split(delimiter: String, target: KoreStringList) = beginSplit(delimiter.asStringPart, target)

/**
 * Splits this string on a delimiter only known at runtime, so the separator can itself come from a
 * sign, a config entry or another computed string. An empty delimiter leaves [target] empty.
 *
 * ```
 * // sep holds ";" at runtime
 * "a;b".split(sep, out)  // out = ["a", "b"]
 * ```
 */
context(fn: Function)
fun DynamicString.split(delimiter: DynamicString, target: KoreStringList) = beginSplit(delimiter.asStringPart, target)
