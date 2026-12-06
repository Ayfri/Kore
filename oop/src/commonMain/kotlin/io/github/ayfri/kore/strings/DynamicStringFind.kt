package io.github.ayfri.kore.strings

import io.github.ayfri.kore.OopConstants
import io.github.ayfri.kore.arguments.enums.Relation
import io.github.ayfri.kore.arguments.numbers.ranges.rangeOrInt
import io.github.ayfri.kore.arguments.numbers.ranges.rangeOrIntStart
import io.github.ayfri.kore.commands.data
import io.github.ayfri.kore.commands.execute.execute
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.functions.FunctionWithMacros
import io.github.ayfri.kore.functions.Macros
import io.github.ayfri.kore.functions.getValue
import io.github.ayfri.kore.scoreboard.add
import io.github.ayfri.kore.scoreboard.copyFrom
import io.github.ayfri.kore.scoreboard.copyTo
import io.github.ayfri.kore.scoreboard.minusAssign
import io.github.ayfri.kore.scoreboard.plusAssign
import io.github.ayfri.kore.scoreboard.score
import io.github.ayfri.kore.scoreboard.set

/** Macro identifiers for the `kore_string_find_step` helper. */
class FindStepMacros internal constructor() : Macros() {
	val end by "end"
	val needlePath by "needlePath"
	val src by "src"
	val start by "start"
}

/** Empty macros holder for the find controller (loop uses score state). */
class FindMacros internal constructor() : Macros()

/** Slot holding the extracted candidate substring during a find iteration. */
internal const val FIND_CANDIDATE_SLOT = "${INTERNAL_NAME_PREFIX}find_candidate"
internal const val FIND_EQ_KEY = "${INTERNAL_NAME_PREFIX}find_eq"

/** Default score holder storing the result of a find (-1 when absent). */
const val FIND_RESULT_HOLDER = "#${INTERNAL_NAME_PREFIX}find"

/** Default score holder storing the result of a contains check (0 / 1). */
const val CONTAINS_RESULT_HOLDER = "#${INTERNAL_NAME_PREFIX}contains"

/**
 * Registers the atomic find-step macro that extracts a candidate substring and compares it with
 * the needle, storing a 0/1 score into `#kore_string_diff` on `kore_string_len`.
 */
internal fun DynamicStringRuntime.findStepHelper(): FunctionWithMacros<FindStepMacros> =
	ensure(OopConstants.stringFindStepMacroName, ::FindStepMacros) {
		setSubstringMacro(
			storage = libStorageArg,
			path = heapPath(FIND_CANDIDATE_SLOT),
			srcStorage = libStorageArg,
			srcPath = heapPath(macros.src),
			startExpr = macros.start,
			endExpr = macros.end,
		)
		val eqPath = tmpPath(FIND_EQ_KEY)
		copyNbt(libStorageArg, eqPath, libStorageArg, macros.needlePath)
		val diff = scratchScore("#${INTERNAL_NAME_PREFIX}diff")
		execute {
			storeSuccess { score(diff.entity.asScoreHolder(), diff.name) }
			run { copyNbt(libStorageArg, eqPath, libStorageArg, heapPath(FIND_CANDIDATE_SLOT)) }
		}
	}

/** Registers the recursive find controller that loops from `#i = 0` up to `#bound` inclusive. */
internal fun DynamicStringRuntime.findControllerHelper(): FunctionWithMacros<FindMacros> =
	ensure(OopConstants.stringFindMacroName, ::FindMacros) {
		findStepHelper()
		val findArgs = argsPath(OopConstants.stringFindStepMacroName)
		val iCursor = scratchScore("#${INTERNAL_NAME_PREFIX}find_i")
		val ipSub = scratchScore("#${INTERNAL_NAME_PREFIX}find_ipsub")
		val subLen = scratchScore("#${INTERNAL_NAME_PREFIX}find_sublen")
		val diff = scratchScore("#${INTERNAL_NAME_PREFIX}diff")
		val result = scratchScore(FIND_RESULT_HOLDER)
		val bound = scratchScore("#${INTERNAL_NAME_PREFIX}find_bound")

		iCursor.copyTo(libStorageArg, "$findArgs.start")
		ipSub.copyFrom(iCursor)
		ipSub += subLen
		ipSub.copyTo(libStorageArg, "$findArgs.end")
		callMacro(OopConstants.stringFindStepMacroName, libStorageArg, findArgs)
		execute {
			ifCondition { score(diff, rangeOrInt(0)) }
			run { result.copyFrom(iCursor) }
		}
		iCursor.add(1)
		callIf(OopConstants.stringFindMacroName) {
			score(result, rangeOrInt(-1))
			score(iCursor, Relation.LESS_THAN_OR_EQUAL_TO, bound)
		}
	}

/** Measures the source and needle lengths and resets the loop scores, returning the last index a match can start at. */
context(fn: Function)
private fun DynamicString.preparePrelude(needlePath: String, needleLength: Int?): DynamicStringResult {
	val subLen = runtime.scratchScore("#${INTERNAL_NAME_PREFIX}find_sublen")
	val bound = runtime.scratchScore("#${INTERNAL_NAME_PREFIX}find_bound")

	val srcLen = length("#${INTERNAL_NAME_PREFIX}find_srclen")

	if (needleLength != null) subLen.set(needleLength)
	else subLen.copyLengthFrom(runtime.libStorageArg, needlePath)

	bound.copyFrom(srcLen)
	bound -= subLen
	runtime.scratchScore("#${INTERNAL_NAME_PREFIX}find_i").set(0)
	runtime.scratchScore(FIND_RESULT_HOLDER).set(-1)

	val findArgs = runtime.argsPath(OopConstants.stringFindStepMacroName)
	fn.data(runtime.libStorageArg) {
		modify("$findArgs.src", name)
		modify("$findArgs.needlePath", needlePath)
	}

	return bound
}

/**
 * Looks for the first occurrence of the literal [needle] inside this string. Stores the result
 * index (or `-1`) into [resultHolder] on the `kore_string_len` objective and returns it.
 *
 * ```
 * "minecraft".indexOf("craft")  // 4
 * "minecraft".indexOf("kore")   // -1
 * ```
 */
context(fn: Function)
fun DynamicString.indexOf(needle: String, resultHolder: String = FIND_RESULT_HOLDER): DynamicStringResult {
	require(needle.isNotEmpty()) { "indexOf needle must not be empty." }
	val rt = fn.datapack.requireDynamicStringRuntime()
	val controller = rt.findControllerHelper()
	val needleScratch = rt.tmpPath("${INTERNAL_NAME_PREFIX}find_needle")
	fn.data(rt.libStorageArg) { modify(needleScratch, needle) }
	val bound = preparePrelude(needleScratch, needle.length)
	fn.callIf(controller.name) { score(bound, rangeOrIntStart(0)) }
	return rt.scratchScore(FIND_RESULT_HOLDER).movedTo(resultHolder)
}

/**
 * Dynamic variant looking for the content of another [DynamicString] as the needle.
 *
 * ```
 * // needle holds "craft" at runtime
 * "minecraft".indexOf(needle)  // 4
 * ```
 */
context(fn: Function)
fun DynamicString.indexOf(needle: DynamicString, resultHolder: String = FIND_RESULT_HOLDER): DynamicStringResult {
	val rt = fn.datapack.requireDynamicStringRuntime()
	val controller = rt.findControllerHelper()
	val bound = preparePrelude(needle.nbtPath, null)
	fn.callIf(controller.name) { score(bound, rangeOrIntStart(0)) }
	return rt.scratchScore(FIND_RESULT_HOLDER).movedTo(resultHolder)
}

/** Turns the find result into a 0 / 1 flag. */
context(fn: Function)
private fun DynamicString.containsFlag(): DynamicStringResult {
	val flag = runtime.scratchScore(CONTAINS_RESULT_HOLDER)
	flag.set(0)
	fn.execute {
		ifCondition { score(runtime.scratchScore(FIND_RESULT_HOLDER), rangeOrIntStart(0)) }
		run { flag.set(1) }
	}
	return flag
}

/**
 * `true` (score 1) when [needle] exists in this string, `false` (score 0) otherwise.
 *
 * ```
 * "minecraft".contains("craft")  // 1
 * "minecraft".contains("kore")   // 0
 * ```
 */
context(fn: Function)
infix fun DynamicString.contains(needle: String): DynamicStringResult {
	indexOf(needle)
	return containsFlag()
}

/**
 * Dynamic variant of [contains] where [needle] is another [DynamicString].
 *
 * ```
 * // needle holds "craft" at runtime
 * "minecraft".contains(needle)  // 1
 * ```
 */
context(fn: Function)
infix fun DynamicString.contains(needle: DynamicString): DynamicStringResult {
	indexOf(needle)
	return containsFlag()
}
