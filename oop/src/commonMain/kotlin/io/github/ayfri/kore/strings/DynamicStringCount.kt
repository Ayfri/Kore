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
import io.github.ayfri.kore.scoreboard.ScoreboardEntity
import io.github.ayfri.kore.scoreboard.add
import io.github.ayfri.kore.scoreboard.copyFrom
import io.github.ayfri.kore.scoreboard.minusAssign
import io.github.ayfri.kore.scoreboard.plusAssign
import io.github.ayfri.kore.scoreboard.score
import io.github.ayfri.kore.scoreboard.set

/** Default score holder storing the result of a count operation. */
const val COUNT_RESULT_HOLDER = "#${INTERNAL_NAME_PREFIX}count"

/** Empty holder for the count controller (state is driven by scores). */
class CountMacros internal constructor() : Macros()

/**
 * Recursive count controller. Runs [findControllerHelper] starting from `#kore_string_count_start`,
 * increments `#kore_string_count` on hits, advances past the match and recurses until no more
 * occurrences are found inside the current window.
 */
internal fun DynamicStringRuntime.countControllerHelper(): FunctionWithMacros<CountMacros> =
	ensure(OopConstants.stringCountMacroName, ::CountMacros) {
		findControllerHelper()
		val findI = scratchScore("#${INTERNAL_NAME_PREFIX}find_i")
		val findBound = scratchScore("#${INTERNAL_NAME_PREFIX}find_bound")
		val findResult = scratchScore(FIND_RESULT_HOLDER)
		val findSubLen = scratchScore("#${INTERNAL_NAME_PREFIX}find_sublen")
		val countStart = scratchScore("#${INTERNAL_NAME_PREFIX}count_start")
		val count = scratchScore(COUNT_RESULT_HOLDER)
		val found: ExecuteCondition.() -> Unit = { score(findResult, rangeOrIntStart(0)) }

		findI.copyFrom(countStart)
		findResult.set(-1)
		callIf(OopConstants.stringFindMacroName) { score(findI, Relation.LESS_THAN_OR_EQUAL_TO, findBound) }
		execute {
			ifCondition(found)
			run { count.add(1) }
		}
		execute {
			ifCondition(found)
			run { countStart.copyFrom(findResult) }
		}
		execute {
			ifCondition(found)
			run { countStart += findSubLen }
		}
		callIf(OopConstants.stringCountMacroName) {
			found()
			score(countStart, Relation.LESS_THAN_OR_EQUAL_TO, findBound)
		}
	}

context(fn: Function)
private fun primeCountLoop(source: DynamicString, needlePath: String, needleLength: (ScoreboardEntity) -> Unit): DynamicStringResult {
	val rt = source.runtime
	val controller = rt.countControllerHelper()

	val findSubLen = rt.scratchScore("#${INTERNAL_NAME_PREFIX}find_sublen")
	val findBound = rt.scratchScore("#${INTERNAL_NAME_PREFIX}find_bound")
	val countStart = rt.scratchScore("#${INTERNAL_NAME_PREFIX}count_start")
	val count = rt.scratchScore(COUNT_RESULT_HOLDER)

	val srcLen = source.length("#${INTERNAL_NAME_PREFIX}find_srclen")
	needleLength(findSubLen)

	val findArgs = rt.argsPath(OopConstants.stringFindStepMacroName)
	fn.data(rt.libStorageArg) {
		modify("$findArgs.src", source.name)
		modify("$findArgs.needlePath", needlePath)
	}
	findBound.copyFrom(srcLen)
	findBound -= findSubLen
	count.set(0)
	countStart.set(0)
	fn.callIf(controller.name) { score(findBound, rangeOrIntStart(0)) }
	return count
}

/**
 * Counts the number of occurrences of the literal [needle] in this string, into [resultHolder] on
 * the `kore_string_len` objective.
 *
 * ```
 * "a,b,,c".count(",")  // 3
 * ```
 */
context(fn: Function)
fun DynamicString.count(needle: String, resultHolder: String = COUNT_RESULT_HOLDER): DynamicStringResult {
	require(needle.isNotEmpty()) { "count needle must not be empty." }
	val rt = fn.datapack.requireDynamicStringRuntime()
	val needleScratch = rt.tmpPath("${INTERNAL_NAME_PREFIX}count_needle")
	fn.data(rt.libStorageArg) { modify(needleScratch, needle) }
	return primeCountLoop(this, needleScratch) { it.set(needle.length) }.movedTo(resultHolder)
}

/**
 * Dynamic variant of [count] where the needle itself is another [DynamicString].
 *
 * ```
 * // needle holds "," at runtime
 * "a,b,,c".count(needle)  // 3
 * ```
 */
context(fn: Function)
fun DynamicString.count(needle: DynamicString, resultHolder: String = COUNT_RESULT_HOLDER): DynamicStringResult =
	primeCountLoop(this, needle.nbtPath) { it.copyLengthFrom(needle.storage, needle.nbtPath) }.movedTo(resultHolder)
