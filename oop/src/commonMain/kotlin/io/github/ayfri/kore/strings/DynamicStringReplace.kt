package io.github.ayfri.kore.strings

import io.github.ayfri.kore.OopConstants
import io.github.ayfri.kore.arguments.enums.Relation
import io.github.ayfri.kore.arguments.numbers.ranges.rangeOrInt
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
import io.github.ayfri.kore.scoreboard.minusAssign
import io.github.ayfri.kore.scoreboard.plusAssign
import io.github.ayfri.kore.scoreboard.remove
import io.github.ayfri.kore.scoreboard.score
import io.github.ayfri.kore.scoreboard.set

/** Macros for the replace step: takes the source name so sub-macros can build proper paths. */
class ReplaceStepMacros internal constructor() : Macros() {
	val srcName by "srcName"
}

/** Macros holder used by the replace controller function. */
class ReplaceMacros internal constructor() : Macros() {
	val srcName by "srcName"
}

private const val REPLACE_AFTER = "${INTERNAL_NAME_PREFIX}replace_after"
private const val REPLACE_BEFORE = "${INTERNAL_NAME_PREFIX}replace_before"
private const val REPLACE_NEEDLE_KEY = "${INTERNAL_NAME_PREFIX}replace_needle"
private const val REPLACE_NEW_KEY = "${INTERNAL_NAME_PREFIX}replace_new"

/**
 * Macro step performing a single in-place replacement at the already-resolved position
 * `#kore_string_find`:
 *   1. `before = src[0 .. #find)`
 *   2. `after  = src[#find + oldLen .. srcLen)`
 *   3. `src    = before`, then append the replacement, then append `after`.
 */
internal fun DynamicStringRuntime.replaceStepHelper(): FunctionWithMacros<ReplaceStepMacros> =
	ensure(OopConstants.stringReplaceStepMacroName, ::ReplaceStepMacros) {
		substringHelper()
		val subArgs = argsPath(OopConstants.stringSubstringMacroName)
		val newPath = tmpPath(REPLACE_NEW_KEY)
		val zero = scratchScore("#${INTERNAL_NAME_PREFIX}zero")
		val findResult = scratchScore(FIND_RESULT_HOLDER)
		val findSubLen = scratchScore("#${INTERNAL_NAME_PREFIX}find_sublen")
		val srcLen = scratchScore("#${INTERNAL_NAME_PREFIX}replace_srclen")
		val afterStart = scratchScore("#${INTERNAL_NAME_PREFIX}replace_after_start")

		zero.set(0)
		zero.copyTo(libStorageArg, "$subArgs.start")
		findResult.copyTo(libStorageArg, "$subArgs.end")
		setNbtString(libStorageArg, "$subArgs.src", macros.srcName)
		setNbtString(libStorageArg, "$subArgs.dst", REPLACE_BEFORE)
		callMacro(OopConstants.stringSubstringMacroName, libStorageArg, subArgs)

		afterStart.copyFrom(findResult)
		afterStart += findSubLen
		afterStart.copyTo(libStorageArg, "$subArgs.start")
		srcLen.copyTo(libStorageArg, "$subArgs.end")
		setNbtString(libStorageArg, "$subArgs.src", macros.srcName)
		setNbtString(libStorageArg, "$subArgs.dst", REPLACE_AFTER)
		callMacro(OopConstants.stringSubstringMacroName, libStorageArg, subArgs)

		copyNbt(libStorageArg, heapPath(macros.srcName), libStorageArg, heapPath(REPLACE_BEFORE))
		data(libStorageArg) {
			modify(heapPath(macros.srcName)) {
				append(libStorageArg, newPath, null, null)
			}
			modify(heapPath(macros.srcName)) {
				append(libStorageArg, heapPath(REPLACE_AFTER), null, null)
			}
		}
	}

/**
 * Replace controller loop: searches from `#kore_string_replace_start` onwards, mutates the source
 * with the replace-step macro, then moves the cursor past the inserted replacement before
 * re-entering the loop.
 *
 * Restarting the search past the replacement is what keeps `replace("a", "aa")` finite: a naive
 * loop searching from index `0` would keep matching the text it just wrote.
 */
internal fun DynamicStringRuntime.replaceControllerHelper(): FunctionWithMacros<ReplaceMacros> =
	ensure(OopConstants.stringReplaceMacroName, ::ReplaceMacros) {
		findControllerHelper()
		replaceStepHelper()
		val stepArgs = argsPath(OopConstants.stringReplaceStepMacroName)
		val controllerArgs = argsPath(OopConstants.stringReplaceMacroName)
		val cap = scratchScore("#${INTERNAL_NAME_PREFIX}replace_cap")
		val findBound = scratchScore("#${INTERNAL_NAME_PREFIX}find_bound")
		val findI = scratchScore("#${INTERNAL_NAME_PREFIX}find_i")
		val findResult = scratchScore(FIND_RESULT_HOLDER)
		val findSubLen = scratchScore("#${INTERNAL_NAME_PREFIX}find_sublen")
		val newLen = scratchScore("#${INTERNAL_NAME_PREFIX}replace_newlen")
		val srcLen = scratchScore("#${INTERNAL_NAME_PREFIX}replace_srclen")
		val start = scratchScore("#${INTERNAL_NAME_PREFIX}replace_start")
		val found: ExecuteCondition.() -> Unit = { inverted { score(findResult, rangeOrInt(-1)) } }
		val withinCap: ExecuteCondition.() -> Unit = {
			found()
			score(cap, rangeOrIntStart(0))
		}

		srcLen.copyLengthFrom(libStorageArg, heapPath(macros.srcName))
		findBound.copyFrom(srcLen)
		findBound -= findSubLen
		findI.copyFrom(start)
		findResult.set(-1)
		callIf(OopConstants.stringFindMacroName) { score(findI, Relation.LESS_THAN_OR_EQUAL_TO, findBound) }

		execute {
			ifCondition(found)
			run { cap.remove(1) }
		}
		callIf(OopConstants.stringReplaceStepMacroName, stepArgs, withinCap)
		execute {
			ifCondition(withinCap)
			run { start.copyFrom(findResult) }
		}
		execute {
			ifCondition(withinCap)
			run { start += newLen }
		}
		callIf(OopConstants.stringReplaceMacroName, controllerArgs) {
			found()
			score(cap, rangeOrIntStart(1))
		}
	}

context(fn: Function)
private fun DynamicString.beginReplace(oldValue: StringPart, newValue: StringPart, cap: Int) {
	if (oldValue is StringPart.Literal) require(oldValue.value.isNotEmpty()) { "replace oldValue must not be empty." }
	val controller = runtime.replaceControllerHelper()
	val controllerArgs = runtime.argsPath(OopConstants.stringReplaceMacroName)
	val findArgs = runtime.argsPath(OopConstants.stringFindStepMacroName)
	val needlePath = runtime.tmpPath(REPLACE_NEEDLE_KEY)
	val newPath = runtime.tmpPath(REPLACE_NEW_KEY)
	val stepArgs = runtime.argsPath(OopConstants.stringReplaceStepMacroName)
	val needleLen = runtime.scratchScore("#${INTERNAL_NAME_PREFIX}find_sublen")

	runtime.writePart(fn, newValue, newPath)
	runtime.writePart(fn, oldValue, needlePath)
	fn.data(runtime.libStorageArg) {
		modify("$findArgs.src", name)
		modify("$findArgs.needlePath", needlePath)
		modify("$controllerArgs.srcName", name)
		modify("$stepArgs.srcName", name)
	}
	runtime.writePartLength(oldValue, needlePath, needleLen)
	runtime.scratchScore("#${INTERNAL_NAME_PREFIX}replace_cap").set(cap)
	runtime.writePartLength(newValue, newPath, runtime.scratchScore("#${INTERNAL_NAME_PREFIX}replace_newlen"))
	runtime.scratchScore("#${INTERNAL_NAME_PREFIX}replace_start").set(0)

	// A runtime needle can be empty, and an empty needle matches at the cursor forever, so the loop is guarded.
	if (oldValue is StringPart.Literal) fn.callMacro(controller.name, runtime.libStorageArg, controllerArgs)
	else fn.callIf(controller.name, controllerArgs) { score(needleLen, rangeOrIntStart(1)) }
}

/**
 * Replaces every occurrence of [oldValue] with [newValue] inside this string (in place).
 *
 * ```
 * "a-b-c".replace("-", "+")  // "a+b+c"
 * "aa".replace("a", "aa")    // "aaaa", the search resumes past what it just wrote
 * ```
 */
context(fn: Function)
fun DynamicString.replace(oldValue: String, newValue: String) =
	beginReplace(oldValue.asStringPart, newValue.asStringPart, Int.MAX_VALUE)

/**
 * Replaces every occurrence of the runtime content of [oldValue]. An empty needle replaces nothing.
 *
 * ```
 * // needle holds "-" at runtime
 * "a-b".replace(needle, "+")  // "a+b"
 * ```
 */
context(fn: Function)
fun DynamicString.replace(oldValue: DynamicString, newValue: String) =
	beginReplace(oldValue.asStringPart, newValue.asStringPart, Int.MAX_VALUE)

/**
 * Replaces every occurrence of [oldValue] with the runtime content of [newValue].
 *
 * ```
 * // value holds "+" at runtime
 * "a-b".replace("-", value)  // "a+b"
 * ```
 */
context(fn: Function)
fun DynamicString.replace(oldValue: String, newValue: DynamicString) =
	beginReplace(oldValue.asStringPart, newValue.asStringPart, Int.MAX_VALUE)

/**
 * Fully dynamic replace: both the needle and the replacement are read at runtime.
 *
 * ```
 * // needle holds "-" and value holds "+" at runtime
 * "a-b".replace(needle, value)  // "a+b"
 * ```
 */
context(fn: Function)
fun DynamicString.replace(oldValue: DynamicString, newValue: DynamicString) =
	beginReplace(oldValue.asStringPart, newValue.asStringPart, Int.MAX_VALUE)

/**
 * Replaces only the first occurrence of [oldValue] with [newValue] inside this string.
 *
 * ```
 * "a-b-c".replaceFirst("-", "+")  // "a+b-c"
 * ```
 */
context(fn: Function)
fun DynamicString.replaceFirst(oldValue: String, newValue: String) =
	beginReplace(oldValue.asStringPart, newValue.asStringPart, 1)

/**
 * Replaces only the first occurrence of the runtime content of [oldValue].
 *
 * ```
 * // needle holds "-" at runtime
 * "a-b-c".replaceFirst(needle, "+")  // "a+b-c"
 * ```
 */
context(fn: Function)
fun DynamicString.replaceFirst(oldValue: DynamicString, newValue: String) =
	beginReplace(oldValue.asStringPart, newValue.asStringPart, 1)

/**
 * Replaces only the first occurrence of [oldValue] with the runtime content of [newValue].
 *
 * ```
 * // value holds "+" at runtime
 * "a-b-c".replaceFirst("-", value)  // "a+b-c"
 * ```
 */
context(fn: Function)
fun DynamicString.replaceFirst(oldValue: String, newValue: DynamicString) =
	beginReplace(oldValue.asStringPart, newValue.asStringPart, 1)

/**
 * Fully dynamic [replaceFirst]: both the needle and the replacement are read at runtime.
 *
 * ```
 * // needle holds "-" and value holds "+" at runtime
 * "a-b-c".replaceFirst(needle, value)  // "a+b-c"
 * ```
 */
context(fn: Function)
fun DynamicString.replaceFirst(oldValue: DynamicString, newValue: DynamicString) =
	beginReplace(oldValue.asStringPart, newValue.asStringPart, 1)

/**
 * Replaces the content of `this[start, end)` with [replacement] in place.
 *
 * ```
 * "minecraft".replaceRange(0, 4, "war")  // "warcraft"
 * ```
 */
context(fn: Function)
fun DynamicString.replaceRange(start: Int, end: Int, replacement: String) {
	require(start in 0..end) { "replaceRange: invalid range [$start, $end)" }
	val after = runtime.scratchString(REPLACE_AFTER)
	val before = runtime.scratchString(REPLACE_BEFORE)
	substringTo(before, 0, start)
	substringTo(after, end)
	setFrom(before)
	append(replacement)
	appendFrom(after)
}

/**
 * Dynamic variant accepting a [DynamicString] as replacement.
 *
 * ```
 * // value holds "war" at runtime
 * "minecraft".replaceRange(0, 4, value)  // "warcraft"
 * ```
 */
context(fn: Function)
fun DynamicString.replaceRange(start: Int, end: Int, replacement: DynamicString) {
	require(start in 0..end) { "replaceRange: invalid range [$start, $end)" }
	val after = runtime.scratchString(REPLACE_AFTER)
	val before = runtime.scratchString(REPLACE_BEFORE)
	substringTo(before, 0, start)
	substringTo(after, end)
	setFrom(before)
	appendFrom(replacement)
	appendFrom(after)
}

/**
 * Operator alias of `replace(value, "")`: strips every occurrence of the literal [value].
 *
 * ```
 * path -= ".json"  // "world.json" becomes "world"
 * ```
 */
context(fn: Function)
operator fun DynamicString.minusAssign(value: String) = replace(value, "")

/** Operator alias of `replace(value, "")` with a runtime needle. See [minusAssign]. */
context(fn: Function)
operator fun DynamicString.minusAssign(value: DynamicString) = replace(value, "")
