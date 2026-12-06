package io.github.ayfri.kore.scoreboard

import io.github.ayfri.kore.arguments.enums.DataType
import io.github.ayfri.kore.arguments.enums.Relation
import io.github.ayfri.kore.arguments.numbers.ranges.IntRangeOrInt
import io.github.ayfri.kore.arguments.types.ScoreHolderArgument
import io.github.ayfri.kore.arguments.types.resources.StorageArgument
import io.github.ayfri.kore.commands.Command
import io.github.ayfri.kore.commands.data
import io.github.ayfri.kore.commands.execute.ExecuteCondition
import io.github.ayfri.kore.commands.execute.execute
import io.github.ayfri.kore.commands.scoreboard.Operation
import io.github.ayfri.kore.commands.scoreboard.scoreboard
import io.github.ayfri.kore.entities.Entity
import io.github.ayfri.kore.entities.hasScore
import io.github.ayfri.kore.entities.requireSingle
import io.github.ayfri.kore.entities.storeCountIn
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.teams.Team
import io.github.ayfri.kore.teams.members

open class ScoreboardEntity(name: String, val entity: Entity) : Scoreboard(name)

fun scoreboard(name: String, entity: Entity, init: ScoreboardEntity.() -> Unit = {}) =
	ScoreboardEntity(name, entity).apply(init)

/**
 * Tests [score] against [range]. A score of several entities holds when one of them matches.
 *
 * ```kotlin
 * execute {
 * 	ifCondition { score(kills, rangeOrIntStart(10)) }
 * 	run { say("10 kills!") }
 * }
 * ```
 */
fun ExecuteCondition.score(score: ScoreboardEntity, range: IntRangeOrInt) = hasScore(score.entity, score.name, range)

/** Compares [left] with [right] through [relation], `if score <left> <relation> <right>`, both reading a single score holder. */
fun ExecuteCondition.score(left: ScoreboardEntity, relation: Relation, right: ScoreboardEntity) {
	left.entity.requireSingle("execute if score")
	right.entity.requireSingle("execute if score")
	score(left.entity.asScoreHolder(), left.name, right.entity.asScoreHolder(), right.name, relation)
}

context(fn: Function)
fun ScoreboardEntity.add(value: Int) = fn.scoreboard {
	objective(entity.asScoreHolder(), name) {
		add(value)
	}
}

/** Same as [subtract], named after the game's `scoreboard players remove`. Without a value, [remove] deletes the whole objective. */
context(fn: Function)
fun ScoreboardEntity.remove(value: Int) = subtract(value)

/** Subtracts [value] from this score, `scoreboard players remove`. */
context(fn: Function)
fun ScoreboardEntity.subtract(value: Int) = fn.scoreboard {
	objective(entity.asScoreHolder(), name) {
		subtract(value)
	}
}

context(fn: Function)
fun ScoreboardEntity.set(value: Int) = fn.scoreboard {
	objective(entity.asScoreHolder(), name) {
		set(value)
	}
}

context(fn: Function)
fun ScoreboardEntity.reset() = fn.scoreboard {
	objective(entity.asScoreHolder(), name) {
		reset()
	}
}

/** Copies this score into [target]'s [targetObjective] score. */
context(fn: Function)
fun ScoreboardEntity.copyTo(target: ScoreHolderArgument, targetObjective: String) = fn.scoreboard {
	objective(target, targetObjective) {
		operation(Operation.SET, entity.asScoreHolder(), name)
	}
}

/** Copies [source]'s [sourceObjective] score into this score. */
context(fn: Function)
fun ScoreboardEntity.copyFrom(source: ScoreHolderArgument, sourceObjective: String) = fn.scoreboard {
	objective(entity.asScoreHolder(), name) {
		operation(Operation.SET, source, sourceObjective)
	}
}

/** Copies the value of another score into this one, the way to persist a transient result. */
context(fn: Function)
fun ScoreboardEntity.copyFrom(source: ScoreboardEntity) = copyFrom(source.entity.asScoreHolder(), source.name)

/** Stores the current numeric NBT value from [source] at [path] into this score. */
context(fn: Function)
fun ScoreboardEntity.copyDataFrom(source: Entity, path: String, scale: Double = 1.0): Command {
	source.requireSingle("copyDataFrom")
	return fn.execute {
		storeResult { score(entity.asScoreHolder(), name) }
		run {
			data(source.asSelector()) {
				get(path, scale)
			}
		}
	}
}

/** Stores the current numeric NBT value from [source] at [path] into this score. */
context(fn: Function)
fun ScoreboardEntity.copyDataFrom(source: StorageArgument, path: String, scale: Double = 1.0) = fn.execute {
	storeResult { score(entity.asScoreHolder(), name) }
	run {
		data(source) {
			get(path, scale)
		}
	}
}

/** Stores how many entities currently match [source] into this score. */
context(fn: Function)
fun ScoreboardEntity.copyEntityCountFrom(source: Entity) = source.storeCountIn(this)

/** Stores how many members currently belong to [source] into this score. */
context(fn: Function)
fun ScoreboardEntity.copyMemberCountFrom(source: Team) = copyEntityCountFrom(source.members())

/** Stores this score value into an entity NBT path. */
context(fn: Function)
fun ScoreboardEntity.copyTo(target: Entity, path: String, type: DataType = DataType.INT, scale: Double = 1.0): Command {
	target.requireSingle("copyTo")
	entity.requireSingle("copyTo")
	return fn.execute {
		storeResult { entity(target.asSelector(), path, type, scale) }
		run {
			scoreboard {
				players {
					get(entity.asScoreHolder(), this@copyTo.name)
				}
			}
		}
	}
}

/** Stores this score value into a storage NBT path. */
context(fn: Function)
fun ScoreboardEntity.copyTo(target: StorageArgument, path: String, type: DataType = DataType.INT, scale: Double = 1.0): Command {
	entity.requireSingle("copyTo")
	return fn.execute {
		storeResult { storage(target, path, type, scale) }
		run {
			scoreboard {
				players {
					get(entity.asScoreHolder(), this@copyTo.name)
				}
			}
		}
	}
}

/** Emits `scoreboard players operation <this> <operation> <source>`. */
context(fn: Function)
fun ScoreboardEntity.operation(operation: Operation, source: ScoreboardEntity) = fn.scoreboard.players.operation(
	target = entity.asScoreHolder(),
	objective = name,
	operation = operation,
	source = source.entity.asScoreHolder(),
	sourceObjective = source.name,
)

context(fn: Function)
operator fun ScoreboardEntity.plusAssign(value: Int) {
	add(value)
}

context(fn: Function)
operator fun ScoreboardEntity.minusAssign(value: Int) {
	subtract(value)
}

context(fn: Function)
operator fun ScoreboardEntity.plusAssign(other: ScoreboardEntity) {
	operation(Operation.ADD, other)
}

context(fn: Function)
operator fun ScoreboardEntity.minusAssign(other: ScoreboardEntity) {
	operation(Operation.REMOVE, other)
}

context(fn: Function)
operator fun ScoreboardEntity.timesAssign(other: ScoreboardEntity) {
	operation(Operation.MULTIPLY, other)
}

context(fn: Function)
operator fun ScoreboardEntity.divAssign(other: ScoreboardEntity) {
	operation(Operation.DIVIDE, other)
}

context(fn: Function)
operator fun ScoreboardEntity.remAssign(other: ScoreboardEntity) {
	operation(Operation.MODULO, other)
}

/** Multiplies this score by [value], through the constant holder returned by [scoreboardConstant]. */
context(fn: Function)
operator fun ScoreboardEntity.timesAssign(value: Int) {
	operation(Operation.MULTIPLY, scoreboardConstant(value))
}

/** Divides this score by [value] using Minecraft's floored division, through [scoreboardConstant]. */
context(fn: Function)
operator fun ScoreboardEntity.divAssign(value: Int) {
	operation(Operation.DIVIDE, scoreboardConstant(value))
}

/** Reduces this score modulo [value] using Minecraft's floored modulo, through [scoreboardConstant]. */
context(fn: Function)
operator fun ScoreboardEntity.remAssign(value: Int) {
	operation(Operation.MODULO, scoreboardConstant(value))
}

/** Copies [other] into this score. */
context(fn: Function)
infix fun ScoreboardEntity.setTo(other: ScoreboardEntity) = operation(Operation.SET, other)

/** Keeps the smaller of this score and [other]. */
context(fn: Function)
infix fun ScoreboardEntity.minWith(other: ScoreboardEntity) = operation(Operation.MIN, other)

/** Keeps the larger of this score and [other]. */
context(fn: Function)
infix fun ScoreboardEntity.maxWith(other: ScoreboardEntity) = operation(Operation.MAX, other)

/** Swaps this score with [other]. */
context(fn: Function)
infix fun ScoreboardEntity.swapWith(other: ScoreboardEntity) = operation(Operation.SWAP, other)
