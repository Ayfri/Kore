package io.github.ayfri.kore.strings

import io.github.ayfri.kore.arguments.types.resources.StorageArgument
import io.github.ayfri.kore.commands.data
import io.github.ayfri.kore.commands.execute.ExecuteCondition
import io.github.ayfri.kore.commands.execute.execute
import io.github.ayfri.kore.commands.function
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.scoreboard.ScoreboardEntity
import io.github.ayfri.kore.scoreboard.copyFrom
import io.github.ayfri.kore.scoreboard.minusAssign
import io.github.ayfri.kore.scoreboard.remove
import io.github.ayfri.kore.scoreboard.set

/**
 * Internal convenience layer on top of the Kore DSL.
 *
 * Every public helper of the dynamic string module routes its NBT, scoreboard and execute calls
 * through the functions defined here so they can be reviewed / ported in a single place. Only
 * macro bodies dealing with `$(var)` textual substitutions fall back to raw [Function.addLine].
 */

/** `function <ns>:<name> with storage <storage> <path>` using the Kore DSL. */
internal fun Function.callMacro(
	name: String,
	storage: StorageArgument,
	argsPath: String,
	namespace: String = datapack.name,
) = function(
	namespace = namespace,
	name = name,
	arguments = storage,
	path = argsPath,
)

/** Calls the module function [name] when [condition] holds, with the macro arguments at [argsPath] of the module storage when given. */
internal fun Function.callIf(name: String, argsPath: String? = null, condition: ExecuteCondition.() -> Unit) = execute {
	ifCondition(condition)
	run {
		if (argsPath == null) function(datapack.name, name)
		else callMacro(name, datapack.requireDynamicStringRuntime().libStorageArg, argsPath)
	}
}

/** Copies an NBT value from one path to another (set-from). */
internal fun Function.copyNbt(
	storage: StorageArgument,
	path: String,
	from: StorageArgument,
	fromPath: String,
) = data(storage) { modify(path) { set(from, fromPath) } }

/** Stores the length of the string at [path] into this score. `data get` takes no scale here, a scale only reads numbers. */
context(fn: Function)
internal fun ScoreboardEntity.copyLengthFrom(storage: StorageArgument, path: String) = fn.execute {
	storeResult { score(entity.asScoreHolder(), name) }
	run { data(storage) { get(path) } }
}

/** Copies this result into [resultHolder] when the caller asked for another holder than the one the helper writes. */
context(fn: Function)
internal fun DynamicStringResult.movedTo(resultHolder: String) =
	if (resultHolder == holder) this else DynamicStringResult(resultHolder, objective).also { it.copyFrom(this) }

/** A score of the module on its length objective, [holder] written as is. */
internal fun DynamicStringRuntime.scratchScore(holder: String) = DynamicStringResult(holder, config.lengthObjective)

/** Copies a literal into an NBT path. */
internal fun Function.setNbtString(storage: StorageArgument, path: String, value: String) =
	data(storage) { modify(path, value) }

/** Shortcut for `data modify <storage> <path> set string <storage> <srcPath> <start> <end>` with static bounds. */
internal fun Function.setSubstring(
	storage: StorageArgument,
	path: String,
	srcStorage: StorageArgument,
	srcPath: String,
	start: Int,
	end: Int? = null,
) = data(storage) { modify(path) { set(srcStorage, srcPath, start, end) } }

/**
 * Macro-aware substring: the DSL only accepts [Int] for start / end bounds, so we hand-craft this
 * single command with the shape expected by Minecraft when the bounds come from macros.
 */
internal fun Function.setSubstringMacro(
	storage: StorageArgument,
	path: String,
	srcStorage: StorageArgument,
	srcPath: String,
	startExpr: String,
	endExpr: String? = null,
) = addLine(buildString {
	append("data modify storage ${storage.asString()} $path set string ")
	append("storage ${srcStorage.asString()} $srcPath $startExpr")
	endExpr?.let { append(' ').append(it) }
})

/**
 * Stages [part] into [path] so a helper can read it as an NBT source. A [StringPart.Ref] is copied
 * rather than referenced, which is what makes `replace(needle, replacement)` safe when one of the
 * operands is the string being mutated.
 */
internal fun DynamicStringRuntime.writePart(fn: Function, part: StringPart, path: String) {
	when (part) {
		is StringPart.Literal -> fn.setNbtString(libStorageArg, path, part.value)
		is StringPart.Ref -> fn.copyNbt(libStorageArg, path, libStorageArg, part.string.nbtPath)
	}
}

/** Writes the length of [part] into [score], as a constant when it is known at generation time. */
context(fn: Function)
internal fun DynamicStringRuntime.writePartLength(part: StringPart, path: String, score: ScoreboardEntity) {
	when (part) {
		is StringPart.Literal -> score.set(part.value.length)
		is StringPart.Ref -> score.copyLengthFrom(libStorageArg, path)
	}
}

/** Subtracts the length of [part] from [score], reading [lengthScore] only when the length is dynamic. */
context(fn: Function)
internal fun subtractPartLength(part: StringPart, score: ScoreboardEntity, lengthScore: ScoreboardEntity) {
	when (part) {
		is StringPart.Literal -> score.remove(part.value.length)
		is StringPart.Ref -> score -= lengthScore
	}
}
