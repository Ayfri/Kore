package io.github.ayfri.kore.strings

import io.github.ayfri.kore.OopConstants
import io.github.ayfri.kore.commands.data
import io.github.ayfri.kore.commands.execute.execute
import io.github.ayfri.kore.commands.scoreboard.scoreboard
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.functions.FunctionWithMacros
import io.github.ayfri.kore.functions.Macros
import io.github.ayfri.kore.functions.getValue
import io.github.ayfri.kore.scoreboard.ScoreboardEntity
import io.github.ayfri.kore.scoreboard.add
import io.github.ayfri.kore.scoreboard.copyFrom
import io.github.ayfri.kore.scoreboard.copyTo
import io.github.ayfri.kore.scoreboard.remove
import io.github.ayfri.kore.scoreboard.set

/** Macro identifiers for the shared `kore_string_substring` helper. */
class SubstringMacros internal constructor() : Macros() {
	val dst by "dst"
	val end by "end"
	val src by "src"
	val start by "start"
}

internal fun DynamicStringRuntime.substringHelper(): FunctionWithMacros<SubstringMacros> =
	ensure(OopConstants.stringSubstringMacroName, ::SubstringMacros) {
		setSubstringMacro(
			storage = libStorageArg,
			path = heapPath(macros.dst),
			srcStorage = libStorageArg,
			srcPath = heapPath(macros.src),
			startExpr = macros.start,
			endExpr = macros.end,
		)
	}

/** Handle to the substring helper function, materialising its generation the first time it is read. */
val DynamicStringRuntime.substring: FunctionWithMacros<SubstringMacros> get() = substringHelper()

/**
 * Returns the character located at [index] into [target] using a static index.
 *
 * ```
 * "kore".charAt(1)  // "o"
 * ```
 */
context(fn: Function)
fun DynamicString.charAt(index: Int, target: DynamicString = this) = substringTo(target, index, index + 1)

/**
 * Copies the character located at the runtime [index] into [target].
 *
 * ```
 * // index holds 1 at runtime
 * "kore".charAt(index)  // "o"
 * ```
 */
context(fn: Function)
fun DynamicString.charAt(index: ScoreboardEntity, target: DynamicString = this) {
	val endCursor = runtime.scratchScore("#${INTERNAL_NAME_PREFIX}char_end")
	val indexCursor = runtime.scratchScore("#${INTERNAL_NAME_PREFIX}char_start")
	fn.execute {
		storeResult { score(indexCursor.entity.asScoreHolder(), indexCursor.name) }
		run {
			scoreboard {
				players {
					get(index.entity.asScoreHolder(), index.name)
				}
			}
		}
	}
	endCursor.copyFrom(indexCursor)
	endCursor.add(1)
	substringDynamic(indexCursor, endCursor, target)
}

/**
 * Static `drop(n)` alias: writes everything from index [n] onward into [target].
 *
 * ```
 * "minecraft".drop(4)  // "craft"
 * ```
 */
context(fn: Function)
fun DynamicString.drop(n: Int, target: DynamicString = this) = substringTo(target, n)

/**
 * Static `dropLast(n)`: writes everything but the last [n] characters into [target].
 *
 * ```
 * "minecraft".dropLast(5)  // "mine"
 * ```
 */
context(fn: Function)
fun DynamicString.dropLast(n: Int, target: DynamicString = this) {
	require(n >= 0) { "dropLast n must be non negative, got $n" }
	val endCursor = runtime.scratchScore("#${INTERNAL_NAME_PREFIX}droplast_end")
	val lenCursor = length("#${INTERNAL_NAME_PREFIX}droplast_len")
	val zeroCursor = runtime.scratchScore("#${INTERNAL_NAME_PREFIX}zero")
	endCursor.copyFrom(lenCursor)
	endCursor.remove(n)
	zeroCursor.set(0)
	substringDynamic(zeroCursor, endCursor, target)
}

/**
 * In-place substring based on statically known indices.
 *
 * Mirrors the [kotlin.String.substring] semantics: [start] is inclusive, [end] is exclusive. When
 * [end] is `null`, the slice extends to the end of the underlying string.
 *
 * ```
 * "minecraft".substring(0, 4)  // "mine"
 * "minecraft".substring(4)     // "craft"
 * ```
 */
context(fn: Function)
fun DynamicString.substring(start: Int, end: Int? = null) = fn.data(storage) {
	modify(nbtPath) {
		if (end == null) set(storage, nbtPath, start)
		else set(storage, nbtPath, start, end)
	}
}

/**
 * Dynamic substring variant accepting runtime indices backed by scoreboard scores.
 *
 * The indices are serialised into the substring helper's macro args then the hidden macro function
 * is invoked to perform the actual slicing on [target] (defaults to `this`).
 *
 * ```
 * // start holds 4 and end holds 9 at runtime
 * "minecraft".substringDynamic(start, end)  // "craft"
 * ```
 */
context(fn: Function)
fun DynamicString.substringDynamic(
	start: ScoreboardEntity,
	end: ScoreboardEntity,
	target: DynamicString = this,
) {
	runtime.substringHelper()
	val args = runtime.argsPath(OopConstants.stringSubstringMacroName)
	fn.data(runtime.libStorageArg) {
		modify("$args.src", name)
		modify("$args.dst", target.name)
	}
	start.copyTo(runtime.libStorageArg, "$args.start")
	end.copyTo(runtime.libStorageArg, "$args.end")
	fn.callMacro(OopConstants.stringSubstringMacroName, runtime.libStorageArg, args)
}

/**
 * Writes a static substring of this string into [target].
 *
 * ```
 * "minecraft".substringTo(out, 4, 9)  // out = "craft"
 * ```
 */
context(fn: Function)
fun DynamicString.substringTo(target: DynamicString, start: Int, end: Int? = null) = fn.data(target.storage) {
	modify(target.nbtPath) {
		if (end == null) set(storage, nbtPath, start)
		else set(storage, nbtPath, start, end)
	}
}

/**
 * Static `take(n)` alias: writes the first [n] characters into [target] (defaults to `this`).
 *
 * ```
 * "minecraft".take(4)  // "mine"
 * ```
 */
context(fn: Function)
fun DynamicString.take(n: Int, target: DynamicString = this) = substringTo(target, 0, n)

/**
 * Static `takeLast(n)`: writes the last [n] characters into [target]. Requires [n] to be non
 * negative.
 *
 * Implemented by first measuring the length at runtime then dispatching to the substring macro.
 *
 * ```
 * "minecraft".takeLast(5)  // "craft"
 * ```
 */
context(fn: Function)
fun DynamicString.takeLast(n: Int, target: DynamicString = this) {
	require(n >= 0) { "takeLast n must be non negative, got $n" }
	val lenCursor = length("#${INTERNAL_NAME_PREFIX}takelast_len")
	val startCursor = runtime.scratchScore("#${INTERNAL_NAME_PREFIX}takelast_start")
	startCursor.copyFrom(lenCursor)
	startCursor.remove(n)
	substringDynamic(startCursor, lenCursor, target)
}

/**
 * Extracts the character at [index] into a fresh anonymous slot, leaving this string untouched.
 *
 * ```
 * val initial = name[0]
 * ```
 */
context(fn: Function)
operator fun DynamicString.get(index: Int): DynamicString = runtime.tempString().also { charAt(index, it) }

/** Runtime-index variant of [get], reading the position from a score. */
context(fn: Function)
operator fun DynamicString.get(index: ScoreboardEntity): DynamicString = runtime.tempString().also { charAt(index, it) }

/**
 * Extracts an inclusive character range into a fresh anonymous slot, matching Kotlin's `..` and
 * `..<` semantics on indices.
 *
 * ```
 * val year = date[0..3]   // "2026" out of "2026-09-06"
 * val day = date[8..<10]  // "06"
 * ```
 */
context(fn: Function)
operator fun DynamicString.get(indices: IntRange): DynamicString =
	runtime.tempString().also { substringTo(it, indices.first, indices.last + 1) }

/** In-place substring over an inclusive index range. See [get]. */
context(fn: Function)
fun DynamicString.substring(indices: IntRange) = substring(indices.first, indices.last + 1)
