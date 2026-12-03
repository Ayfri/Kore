package io.github.ayfri.kore.optimization.passes

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.optimization.DataPackPass
import io.github.ayfri.kore.optimization.PassResult
import io.github.ayfri.kore.optimization.utils.idsReferencedByResources
import io.github.ayfri.kore.optimization.utils.mentionedIds
import io.github.ayfri.kore.utils.logicalLines
import io.github.ayfri.kore.validation.ignoreComment

/**
 * `store` writes a result even when the call does nothing, `summon`/`on` change the executor, `return` exits the caller,
 * `if function` runs another function.
 */
private val UNSAFE_CLAUSES = listOf("store ", "summon ", " on ", "return ", " if function ", " unless function ")
private val CALL_PATTERN = Regex("""^(?:execute\s+.*\brun\s+)?function\s+(\S+)(?:\s.*)?$""")

/**
 * Removes user functions containing no command, and the calls made to them, with the `# kore:ignore` comment right above a call.
 *
 * A function is kept when any resource still mentions its id (a function tag, an advancement reward, an item
 * modifier...), or when a line other than a removable call mentions it (`schedule function`, `return run function`,
 * a macro line...), since dropping it would break that reference. Pruning runs until nothing changes, so a function
 * left empty by the removal of its own calls is pruned in turn.
 *
 * Docs: https://kore.ayfri.com/docs/guides/optimization
 */
data object PruneEmptyFunctionsPass : DataPackPass {
	override val name = "prune-empty-functions"

	override fun run(dataPack: DataPack): PassResult {
		val fromResources = dataPack.idsReferencedByResources()
		var prunedFunctions = 0
		var removedCalls = 0

		while (true) {
			val prunedIds = dataPack.functions.filter { it.commandLines.isEmpty() && it.asId() !in fromResources }.mapTo(HashSet(), Function::asId)
			(dataPack.functions + dataPack.generatedFunctions).forEach { function ->
				logicalLines(function.lines).forEach { line ->
					if (!line.text.startsWith('#') && !isRemovableCall(line.text, prunedIds)) prunedIds -= mentionedIds(line.text).toSet()
				}
			}

			val pruned = dataPack.functions.filter { it.asId() in prunedIds }
			if (pruned.isEmpty()) break

			dataPack.functions -= pruned.toSet()
			prunedFunctions += pruned.size

			(dataPack.functions + dataPack.generatedFunctions).forEach { function ->
				val lines = logicalLines(function.lines)
				val calls = lines.indices.filterTo(HashSet()) { isRemovableCall(lines[it].text, prunedIds) }
				if (calls.isEmpty()) return@forEach

				/* A `# kore:ignore` goes with the call below it, else it would silence the line taking the place of that call. */
				val kept = lines.filterIndexed { index, line ->
					index !in calls && !(index + 1 in calls && line.size == 1 && ignoreComment.matches(line.text))
				}.flatMap { function.lines.subList(it.number - 1, it.number - 1 + it.size) }
				removedCalls += calls.size
				function.lines.clear()
				function.lines += kept
			}
		}

		if (prunedFunctions == 0) return PassResult.NONE
		return PassResult(prunedFunctions + removedCalls, "pruned $prunedFunctions empty functions and $removedCalls calls to them")
	}

	private fun isRemovableCall(command: String, prunedIds: Set<String>) =
		!(command.startsWith('$') || UNSAFE_CLAUSES.any { it in command }) && CALL_PATTERN.matchEntire(command)?.groupValues?.get(1) in prunedIds
}
