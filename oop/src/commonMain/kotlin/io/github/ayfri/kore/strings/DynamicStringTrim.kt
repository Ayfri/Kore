package io.github.ayfri.kore.strings

import io.github.ayfri.kore.OopConstants
import io.github.ayfri.kore.arguments.enums.Relation
import io.github.ayfri.kore.arguments.numbers.ranges.rangeOrInt
import io.github.ayfri.kore.commands.data
import io.github.ayfri.kore.commands.execute.execute
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.functions.FunctionWithMacros
import io.github.ayfri.kore.functions.Macros
import io.github.ayfri.kore.functions.getValue
import io.github.ayfri.kore.scoreboard.add
import io.github.ayfri.kore.scoreboard.copyFrom
import io.github.ayfri.kore.scoreboard.copyTo
import io.github.ayfri.kore.scoreboard.remove
import io.github.ayfri.kore.scoreboard.score
import io.github.ayfri.kore.scoreboard.set

private const val TRIM_CHAR_KEY = "${INTERNAL_NAME_PREFIX}trim_c"
private const val TRIM_END_SCORE = "#${INTERNAL_NAME_PREFIX}trim_end"
private const val TRIM_I_SCORE = "#${INTERNAL_NAME_PREFIX}trim_i"
private const val TRIM_LEN_SCORE = "#${INTERNAL_NAME_PREFIX}trim_len"
private const val TRIM_WS_SCORE = "#${INTERNAL_NAME_PREFIX}trim_ws"

/** Macros for the character-extract step reused by trim-start / trim-end. */
class TrimStepMacros internal constructor() : Macros() {
	val i by "i"
	val iPlusOne by "iPlusOne"
	val src by "src"
}

/** Empty macros holder for trim controllers (loop state lives in scores). */
class TrimControllerMacros internal constructor() : Macros()

/**
 * Step macro extracting `src[i..i+1]` into the trim scratch slot and setting [TRIM_WS_SCORE] to `1`
 * when the character matches any of [DynamicStringConfig.trimWhitespace], `0` otherwise.
 */
private fun DynamicStringRuntime.registerTrimStep(name: String): FunctionWithMacros<TrimStepMacros> =
	ensure(name, ::TrimStepMacros) {
		val charPath = tmpPath(TRIM_CHAR_KEY)
		val wsScore = scratchScore(TRIM_WS_SCORE)

		setSubstringMacro(
			storage = libStorageArg,
			path = charPath,
			srcStorage = libStorageArg,
			srcPath = heapPath(macros.src),
			startExpr = macros.i,
			endExpr = macros.iPlusOne,
		)
		wsScore.set(0)
		for (ws in config.trimWhitespace) {
			execute {
				ifCondition { data(libStorageArg, "${config.tmpRoot}{$TRIM_CHAR_KEY:\"$ws\"}") }
				run { wsScore.set(1) }
			}
		}
	}

internal fun DynamicStringRuntime.trimEndStepHelper(): FunctionWithMacros<TrimStepMacros> =
	registerTrimStep(OopConstants.stringTrimEndStepMacroName)

internal fun DynamicStringRuntime.trimStartStepHelper(): FunctionWithMacros<TrimStepMacros> =
	registerTrimStep(OopConstants.stringTrimStartStepMacroName)

/** Recursive controller advancing `#trim_i` while leading characters are whitespace. */
internal fun DynamicStringRuntime.trimStartControllerHelper(): FunctionWithMacros<TrimControllerMacros> =
	ensure(OopConstants.stringTrimStartMacroName, ::TrimControllerMacros) {
		val step = trimStartStepHelper()
		val stepArgs = argsPath(step.name)
		val iCursor = scratchScore(TRIM_I_SCORE)
		val ip1 = scratchScore("#${INTERNAL_NAME_PREFIX}trim_ip1")
		val endCursor = scratchScore(TRIM_END_SCORE)
		val wsScore = scratchScore(TRIM_WS_SCORE)

		iCursor.copyTo(libStorageArg, "$stepArgs.i")
		ip1.copyFrom(iCursor)
		ip1.add(1)
		ip1.copyTo(libStorageArg, "$stepArgs.iPlusOne")
		callMacro(step.name, libStorageArg, stepArgs)
		execute {
			ifCondition { score(wsScore, rangeOrInt(1)) }
			run { iCursor.add(1) }
		}
		callIf(OopConstants.stringTrimStartMacroName) {
			score(wsScore, rangeOrInt(1))
			score(iCursor, Relation.LESS_THAN, endCursor)
		}
	}

/** Recursive controller decrementing `#trim_end` while trailing characters are whitespace. */
internal fun DynamicStringRuntime.trimEndControllerHelper(): FunctionWithMacros<TrimControllerMacros> =
	ensure(OopConstants.stringTrimEndMacroName, ::TrimControllerMacros) {
		val step = trimEndStepHelper()
		val stepArgs = argsPath(step.name)
		val iCursor = scratchScore(TRIM_I_SCORE)
		val last = scratchScore("#${INTERNAL_NAME_PREFIX}trim_last")
		val endCursor = scratchScore(TRIM_END_SCORE)
		val wsScore = scratchScore(TRIM_WS_SCORE)

		last.copyFrom(endCursor)
		last.remove(1)
		last.copyTo(libStorageArg, "$stepArgs.i")
		endCursor.copyTo(libStorageArg, "$stepArgs.iPlusOne")
		callMacro(step.name, libStorageArg, stepArgs)
		execute {
			ifCondition { score(wsScore, rangeOrInt(1)) }
			run { endCursor.remove(1) }
		}
		callIf(OopConstants.stringTrimEndMacroName) {
			score(wsScore, rangeOrInt(1))
			score(endCursor, Relation.GREATER_THAN, iCursor)
		}
	}

context(fn: Function)
private fun DynamicString.prepareTrim(stepName: String) = fn.data(runtime.libStorageArg) {
	modify("${runtime.argsPath(stepName)}.src", name)
}

private data class TrimCursors(val end: DynamicStringResult, val i: DynamicStringResult)

context(fn: Function)
private fun DynamicString.primeTrim(): TrimCursors {
	val len = length(TRIM_LEN_SCORE)
	val iCursor = runtime.scratchScore(TRIM_I_SCORE)
	val endCursor = runtime.scratchScore(TRIM_END_SCORE)
	iCursor.set(0)
	endCursor.copyFrom(len)
	return TrimCursors(end = endCursor, i = iCursor)
}

/**
 * Strips leading whitespace (configurable via [DynamicStringConfig.trimWhitespace]) into [target].
 *
 * ```
 * "  hi  ".trimStart()  // "hi  "
 * ```
 */
context(fn: Function)
fun DynamicString.trimStart(target: DynamicString = this): DynamicString {
	val rt = fn.datapack.requireDynamicStringRuntime()
	val controller = rt.trimStartControllerHelper()
	val c = primeTrim()
	prepareTrim(OopConstants.stringTrimStartStepMacroName)
	fn.callIf(controller.name) { score(c.i, Relation.LESS_THAN, c.end) }
	substringDynamic(c.i, c.end, target)
	return target
}

/**
 * Strips trailing whitespace (configurable via [DynamicStringConfig.trimWhitespace]) into [target].
 *
 * ```
 * "  hi  ".trimEnd()  // "  hi"
 * ```
 */
context(fn: Function)
fun DynamicString.trimEnd(target: DynamicString = this): DynamicString {
	val rt = fn.datapack.requireDynamicStringRuntime()
	val controller = rt.trimEndControllerHelper()
	val c = primeTrim()
	prepareTrim(OopConstants.stringTrimEndStepMacroName)
	fn.callIf(controller.name) { score(c.end, Relation.GREATER_THAN, c.i) }
	substringDynamic(c.i, c.end, target)
	return target
}

/**
 * Strips both leading and trailing whitespace.
 *
 * ```
 * "  hi  ".trim()  // "hi"
 * ```
 */
context(fn: Function)
fun DynamicString.trim(target: DynamicString = this): DynamicString {
	val rt = fn.datapack.requireDynamicStringRuntime()
	val startController = rt.trimStartControllerHelper()
	val endController = rt.trimEndControllerHelper()
	val c = primeTrim()
	prepareTrim(OopConstants.stringTrimStartStepMacroName)
	prepareTrim(OopConstants.stringTrimEndStepMacroName)
	fn.callIf(startController.name) { score(c.i, Relation.LESS_THAN, c.end) }
	fn.callIf(endController.name) { score(c.end, Relation.GREATER_THAN, c.i) }
	substringDynamic(c.i, c.end, target)
	return target
}

/** Expression form of [trim]: writes the trimmed value into a fresh anonymous slot. */
context(fn: Function)
fun DynamicString.trimmed(): DynamicString = trim(runtime.tempString())

/** Expression form of [trimStart]: writes the trimmed value into a fresh anonymous slot. */
context(fn: Function)
fun DynamicString.trimmedStart(): DynamicString = trimStart(runtime.tempString())

/** Expression form of [trimEnd]: writes the trimmed value into a fresh anonymous slot. */
context(fn: Function)
fun DynamicString.trimmedEnd(): DynamicString = trimEnd(runtime.tempString())
