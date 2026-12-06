package io.github.ayfri.kore.helpers.state

import io.github.ayfri.kore.arguments.enums.Relation
import io.github.ayfri.kore.arguments.numbers.ranges.IntRangeOrInt
import io.github.ayfri.kore.arguments.scores.ExecuteScore
import io.github.ayfri.kore.arguments.scores.ScoreboardCriteria
import io.github.ayfri.kore.arguments.scores.ScoreboardCriterion
import io.github.ayfri.kore.arguments.types.resources.FunctionArgument
import io.github.ayfri.kore.arguments.types.resources.StorageArgument
import io.github.ayfri.kore.commands.Command
import io.github.ayfri.kore.commands.Data
import io.github.ayfri.kore.commands.data
import io.github.ayfri.kore.commands.execute.ExecuteCondition
import io.github.ayfri.kore.commands.execute.execute
import io.github.ayfri.kore.commands.scoreboard.scoreboard
import io.github.ayfri.kore.entities.Entity
import io.github.ayfri.kore.entities.getScoreEntity
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.functions.generatedFunction
import io.github.ayfri.kore.scoreboard.*
import io.github.ayfri.kore.serializers.splitNamespacedId
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty
import net.benwoodworth.knbt.NbtDouble
import net.benwoodworth.knbt.NbtLong
import net.benwoodworth.knbt.NbtTag

/**
 * A Kotlin property delegate that maps a scoreboard objective to a simple `var`.
 *
 * When the value is read, nothing is emitted (values can only be read via `execute store`
 * at Minecraft runtime). When the value is set, a `/scoreboard players set` command is emitted.
 * Use [plusAssign]/[minusAssign] on the returned [ScoreboardEntity] for relative changes.
 *
 * @property objectiveName The name of the scoreboard objective.
 * @property entity The target entity.
 * @property fn The function context used to emit commands.
 * @property default The initial value set the first time [getValue] is called (and whenever setValue is used).
 * @property criterion The scoreboard criterion (default: `dummy`).
 */
data class ScoreboardDelegate(
	val objectiveName: String,
	val entity: Entity,
	val fn: Function,
	val default: Int = 0,
	val criterion: ScoreboardCriterion = ScoreboardCriteria.DUMMY,
) : ReadWriteProperty<Any?, Int> {
	/** Whether this delegate already wrote its `scoreboard objectives add`, in [fn], each delegate writing it once. */
	private var initialized = false

	private fun ensureObjective() {
		if (!initialized) {
			fn.scoreboard {
				objectives {
					add(objectiveName, criterion)
				}
			}
			initialized = true
		}
	}

	/**
	 * Reading the value always returns [default] (actual runtime value lives in Minecraft's scoreboard).
	 * A call to getValue also ensures the scoreboard objective is created.
	 */
	override fun getValue(thisRef: Any?, property: KProperty<*>): Int {
		ensureObjective()
		return default
	}

	/** Emits `/scoreboard players set <entity> <objective> <value>`. */
	override fun setValue(thisRef: Any?, property: KProperty<*>, value: Int) {
		ensureObjective()
		fn.scoreboard {
			players {
				set(entity.asScoreHolder(), objectiveName, value)
			}
		}
	}

	fun asExecuteScore(): ExecuteScore {
		ensureObjective()
		return ExecuteScore(entity.asScoreHolder(), objectiveName)
	}

	fun scoreboardEntity(): ScoreboardEntity {
		ensureObjective()
		return ScoreboardEntity(objectiveName, entity)
	}
}

typealias ScoreRunCondition = ExecuteCondition.() -> Unit

private fun ScoreboardDelegate.condition(relation: Relation, other: ScoreboardDelegate): ScoreRunCondition {
	val left = scoreboardEntity()
	val right = other.scoreboardEntity()
	return { score(left, relation, right) }
}

private fun ScoreboardDelegate.condition(range: IntRangeOrInt): ScoreRunCondition {
	val entity = scoreboardEntity()
	return { score(entity, range) }
}

private fun inverted(condition: ScoreRunCondition): ScoreRunCondition = { inverted(condition) }

/** Builds an `execute if score ... = <value>` style condition from a scoreboard delegate. */
infix fun ScoreboardDelegate.equalTo(value: Int) = condition(Relation.EQUAL_TO.applyAsRange(value))

/** Builds an `execute unless score ... matches <value>` condition from a scoreboard delegate. */
infix fun ScoreboardDelegate.notEqualTo(value: Int) = inverted(equalTo(value))

/** Builds an `execute if score ... < <value>` style condition from a scoreboard delegate. */
infix fun ScoreboardDelegate.lessThan(value: Int) = condition(Relation.LESS_THAN.applyAsRange(value))

/** Builds an `execute if score ... <= <value>` style condition from a scoreboard delegate. */
infix fun ScoreboardDelegate.lessThanOrEqualTo(value: Int) = condition(Relation.LESS_THAN_OR_EQUAL_TO.applyAsRange(value))

/** Builds an `execute if score ... > <value>` style condition from a scoreboard delegate. */
infix fun ScoreboardDelegate.greaterThan(value: Int) = condition(Relation.GREATER_THAN.applyAsRange(value))

/** Builds an `execute if score ... >= <value>` style condition from a scoreboard delegate. */
infix fun ScoreboardDelegate.greaterThanOrEqualTo(value: Int) = condition(Relation.GREATER_THAN_OR_EQUAL_TO.applyAsRange(value))

/** Builds an `execute if score ... matches <range>` condition from a scoreboard delegate. */
infix fun ScoreboardDelegate.matches(value: IntRangeOrInt) = condition(value)

/** Builds an `execute if score <left> = <right>` condition between two scoreboard delegates. */
infix fun ScoreboardDelegate.equalTo(other: ScoreboardDelegate) = condition(Relation.EQUAL_TO, other)

/** Builds an `execute unless score <left> = <right>` condition between two scoreboard delegates. */
infix fun ScoreboardDelegate.notEqualTo(other: ScoreboardDelegate) = inverted(equalTo(other))

/** Builds an `execute if score <left> < <right>` condition between two scoreboard delegates. */
infix fun ScoreboardDelegate.lessThan(other: ScoreboardDelegate) = condition(Relation.LESS_THAN, other)

/** Builds an `execute if score <left> <= <right>` condition between two scoreboard delegates. */
infix fun ScoreboardDelegate.lessThanOrEqualTo(other: ScoreboardDelegate) = condition(Relation.LESS_THAN_OR_EQUAL_TO, other)

/** Builds an `execute if score <left> > <right>` condition between two scoreboard delegates. */
infix fun ScoreboardDelegate.greaterThan(other: ScoreboardDelegate) = condition(Relation.GREATER_THAN, other)

/** Builds an `execute if score <left> >= <right>` condition between two scoreboard delegates. */
infix fun ScoreboardDelegate.greaterThanOrEqualTo(other: ScoreboardDelegate) = condition(Relation.GREATER_THAN_OR_EQUAL_TO, other)

/**
 * Runs [block] inside a generated function only if [condition] matches.
 *
 * This is a small convenience wrapper over `execute { ifCondition { ... }; run(...) }`
 * that keeps state delegate conditions close to the delegated score definitions.
 *
 * @param condition The delegated score condition to evaluate.
 * @param name The generated function name used for the conditional branch.
 * @param block The commands emitted when [condition] matches.
 */
context(fn: Function)
fun runIf(
	condition: ScoreRunCondition,
	name: String = "state_delegate_if_${fn.name}_${fn.lines.size}",
	block: Function.() -> Unit,
) = fn.execute {
	val runFunction = fn.datapack.generatedFunction(name, namespace = fn.namespace, block = block)
	ifCondition {
		condition()
	}

	run(runFunction)
}

/**
 * Runs [block] inside a generated function only if [condition] does NOT match, the `unless` counterpart of [runIf].
 *
 * @param condition The delegated score condition to evaluate.
 * @param name The generated function name used for the conditional branch.
 * @param block The commands emitted when [condition] doesn't match.
 */
context(fn: Function)
fun runUnless(
	condition: ScoreRunCondition,
	name: String = "state_delegate_unless_${fn.name}_${fn.lines.size}",
	block: Function.() -> Unit,
) = runIf(inverted(condition), name, block)

/**
 * Re-runs a generated function while [condition] remains true.
 *
 * The returned [FunctionArgument] points to the generated loop body, which can be reused
 * elsewhere if needed.
 *
 * @param condition The delegated score condition that keeps the loop alive.
 * @param name The generated function name used for the loop body.
 * @param block The commands emitted on each iteration while [condition] stays true.
 */
context(fn: Function)
fun runWhile(
	condition: ScoreRunCondition,
	name: String = "state_delegate_while_${fn.name}_${fn.lines.size}",
	block: Function.() -> Unit,
): FunctionArgument {
	val loopFunction = FunctionArgument(name, fn.namespace, fn.datapack.configuration.generatedFunctionsFolder)
	fn.execute {
		ifCondition {
			condition()
		}

		run(loopFunction)
	}

	return fn.datapack.generatedFunction(name, namespace = fn.namespace) {
		block()
		execute {
			ifCondition {
				condition()
			}

			run(loopFunction)
		}
	}
}

/**
 * Repeats [block] while a loop counter stays above `0`.
 *
 * By default, a dedicated internal counter score is generated from [name] and initialized from [times],
 * so the source score is left untouched. Pass [counter] when you want to reuse an existing delegated
 * score as the loop counter instead.
 *
 * The lambda parameter exposes the current iteration index as another [ScoreboardDelegate],
 * which makes it easy to write `repeat(times) { iteration -> ... }` and delegate it with
 * `var index by iteration` if needed.
 *
 * @param times The delegated score representing how many iterations should run.
 * @param counter The delegated score decremented after each iteration. If omitted, an internal counter is generated and initialized from [times].
 * @param name The generated function name used for the loop body and iteration score.
 * @param block The commands emitted on each iteration, receiving a delegate for the current iteration index.
 */
context(fn: Function)
fun repeat(
	times: ScoreboardDelegate,
	counter: ScoreboardDelegate? = null,
	name: String = "state_delegate_repeat_${fn.name}_${fn.lines.size}",
	block: Function.(ScoreboardDelegate) -> Unit,
): FunctionArgument {
	val effectiveCounter = counter ?: ScoreboardDelegate("${name}_counter", times.entity, fn)
	val counterScore = effectiveCounter.scoreboardEntity()
	val iteration = ScoreboardDelegate("${name}_iteration", times.entity, fn)
	val iterationScore = iteration.scoreboardEntity()
	if (counter == null) {
		counterScore.copyFrom(times.entity.asScoreHolder(), times.objectiveName)
	}
	iterationScore.set(0)
	return runWhile(effectiveCounter greaterThan 0, name) {
		block(iteration)
		iterationScore += 1
		counterScore -= 1
	}
}

/**
 * A Kotlin property delegate that maps a NBT storage path to a simple `var`.
 *
 * When the value is set, a `/data modify storage <storage> <path> set value <value>` is emitted.
 *
 * @property storageId The storage resource location (e.g. `"my_namespace:data"`), a bare name being in `minecraft`.
 * @property path The NBT path inside the storage (e.g. `"customTag"`).
 * @property fn The function context used to emit commands.
 * @property default The compile-time default value (actual runtime value lives in storage).
 * @property write Emits the `data modify ... set value` of a value. Each [storage] overload picks it from the value's
 * static type, as Kotlin/JS can't tell an `Int` from a `Double` at runtime.
 */
class StorageDelegate<T : Any>(
	val storageId: String,
	val path: String,
	val fn: Function,
	val default: T,
	private val write: Data.(path: String, value: T) -> Command,
) : ReadWriteProperty<Any?, T> {
	private val storage = storageId.splitNamespacedId().let { (name, namespace) -> StorageArgument(name, namespace) }

	/** Returns [default] at compile time (actual value lives in Minecraft's storage). */
	override fun getValue(thisRef: Any?, property: KProperty<*>): T = default

	/** Emits a `/data modify storage` command. */
	override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
		fn.data(storage).write(path, value)
	}
}

/**
 * Creates a scoreboard delegate for an entity, mapping a scoreboard objective to a `var`.
 *
 * Usage:
 * ```kotlin
 * var mana by player.scoreboard("mana_obj", default = 100)
 * mana = 80 // emits: /scoreboard players set <player> mana_obj 80
 * ```
 *
 * @param objectiveName The name of the scoreboard objective.
 * @param default The compile-time default (runtime value lives in the scoreboard).
 * @param criterion The scoreboard criterion (default: `dummy`).
 */
context(fn: Function)
fun Entity.scoreboard(
	objectiveName: String,
	default: Int = 0,
	criterion: ScoreboardCriterion = ScoreboardCriteria.DUMMY,
) = ScoreboardDelegate(objectiveName, this, fn, default, criterion)

@Deprecated(
	"Use oop's getScoreEntity. Removed in the Kore releases for Minecraft 26.4 and later, 2.29 is the last version with it.",
	ReplaceWith("getScoreEntity(objectiveName)", "io.github.ayfri.kore.entities.getScoreEntity"),
)
context(fn: Function)
fun Entity.scoreboardEntity(objectiveName: String) = getScoreEntity(objectiveName)

/**
 * Creates a storage delegate, mapping a NBT storage path to a `var`. A storage is global, not tied to an entity.
 *
 * Usage:
 * ```kotlin
 * var customTag by storage("my_namespace:data", "customTag", default = "hello")
 * customTag = "world" // emits: /data modify storage my_namespace:data customTag set value world
 * ```
 *
 * The overloads write each type with its NBT type: `true`, `2.5d`, `2.5f`, `3`, `3L`, a string, or any [NbtTag].
 *
 * @param storageId The storage resource location in format `"namespace:name"`, a bare name being in `minecraft`.
 * @param path The NBT path inside the storage.
 * @param default The value the property reads while the pack is built, never written to the storage.
 */
context(fn: Function)
fun storage(storageId: String, path: String, default: Boolean) =
	StorageDelegate(storageId, path, fn, default) { at, value -> modify(at, value) }

context(fn: Function)
fun storage(storageId: String, path: String, default: Double) =
	StorageDelegate(storageId, path, fn, default) { at, value -> modify(at, NbtDouble(value)) }

context(fn: Function)
fun storage(storageId: String, path: String, default: Float) =
	StorageDelegate(storageId, path, fn, default) { at, value -> modify(at, value) }

context(fn: Function)
fun storage(storageId: String, path: String, default: Int) =
	StorageDelegate(storageId, path, fn, default) { at, value -> modify(at, value) }

context(fn: Function)
fun storage(storageId: String, path: String, default: Long) =
	StorageDelegate(storageId, path, fn, default) { at, value -> modify(at, NbtLong(value)) }

context(fn: Function)
fun <T : NbtTag> storage(storageId: String, path: String, default: T) =
	StorageDelegate(storageId, path, fn, default) { at, value -> modify(at, value) }

context(fn: Function)
fun storage(storageId: String, path: String, default: String) =
	StorageDelegate(storageId, path, fn, default) { at, value -> modify(at, value) }

private const val ENTITY_STORAGE_DEPRECATION = "A storage is global, the entity was never used. " +
	"Removed in the Kore releases for Minecraft 26.4 and later, 2.29 is the last version with it."

@Deprecated(ENTITY_STORAGE_DEPRECATION, ReplaceWith("storage(storageId, path, default)", "io.github.ayfri.kore.helpers.state.storage"))
context(fn: Function)
fun Entity.storage(storageId: String, path: String, default: Boolean) = io.github.ayfri.kore.helpers.state.storage(storageId, path, default)

@Deprecated(ENTITY_STORAGE_DEPRECATION, ReplaceWith("storage(storageId, path, default)", "io.github.ayfri.kore.helpers.state.storage"))
context(fn: Function)
fun Entity.storage(storageId: String, path: String, default: Double) = io.github.ayfri.kore.helpers.state.storage(storageId, path, default)

@Deprecated(ENTITY_STORAGE_DEPRECATION, ReplaceWith("storage(storageId, path, default)", "io.github.ayfri.kore.helpers.state.storage"))
context(fn: Function)
fun Entity.storage(storageId: String, path: String, default: Float) = io.github.ayfri.kore.helpers.state.storage(storageId, path, default)

@Deprecated(ENTITY_STORAGE_DEPRECATION, ReplaceWith("storage(storageId, path, default)", "io.github.ayfri.kore.helpers.state.storage"))
context(fn: Function)
fun Entity.storage(storageId: String, path: String, default: Int) = io.github.ayfri.kore.helpers.state.storage(storageId, path, default)

@Deprecated(ENTITY_STORAGE_DEPRECATION, ReplaceWith("storage(storageId, path, default)", "io.github.ayfri.kore.helpers.state.storage"))
context(fn: Function)
fun Entity.storage(storageId: String, path: String, default: Long) = io.github.ayfri.kore.helpers.state.storage(storageId, path, default)

@Deprecated(ENTITY_STORAGE_DEPRECATION, ReplaceWith("storage(storageId, path, default)", "io.github.ayfri.kore.helpers.state.storage"))
context(fn: Function)
fun <T : NbtTag> Entity.storage(storageId: String, path: String, default: T) = io.github.ayfri.kore.helpers.state.storage(storageId, path, default)

@Deprecated(ENTITY_STORAGE_DEPRECATION, ReplaceWith("storage(storageId, path, default)", "io.github.ayfri.kore.helpers.state.storage"))
context(fn: Function)
fun Entity.storage(storageId: String, path: String, default: String) = io.github.ayfri.kore.helpers.state.storage(storageId, path, default)

/** Emits `... += <other>` between two delegated scores. */
context(fn: Function)
operator fun ScoreboardDelegate.plusAssign(other: ScoreboardDelegate) {
	scoreboardEntity() += other.scoreboardEntity()
}

/** Emits `... -= <other>` between two delegated scores. */
context(fn: Function)
operator fun ScoreboardDelegate.minusAssign(other: ScoreboardDelegate) {
	scoreboardEntity() -= other.scoreboardEntity()
}

/** Emits `... *= <other>` between two delegated scores. */
context(fn: Function)
operator fun ScoreboardDelegate.timesAssign(other: ScoreboardDelegate) {
	scoreboardEntity() *= other.scoreboardEntity()
}

/** Emits `... /= <other>` between two delegated scores, using Minecraft's floored integer division. */
context(fn: Function)
operator fun ScoreboardDelegate.divAssign(other: ScoreboardDelegate) {
	scoreboardEntity() /= other.scoreboardEntity()
}

/** Emits `... %= <other>` between two delegated scores, using Minecraft's floored modulo. */
context(fn: Function)
operator fun ScoreboardDelegate.remAssign(other: ScoreboardDelegate) {
	scoreboardEntity() %= other.scoreboardEntity()
}

/** Emits `... *= #<value>` against a generated constant holder. */
context(fn: Function)
operator fun ScoreboardDelegate.timesAssign(value: Int) {
	scoreboardEntity() *= value
}

/** Emits `... /= #<value>` against a generated constant holder. */
context(fn: Function)
operator fun ScoreboardDelegate.divAssign(value: Int) {
	scoreboardEntity() /= value
}

/** Emits `... %= #<value>` against a generated constant holder. */
context(fn: Function)
operator fun ScoreboardDelegate.remAssign(value: Int) {
	scoreboardEntity() %= value
}

/** Emits `... = <other>` between two delegated scores. */
context(fn: Function)
infix fun ScoreboardDelegate.setTo(other: ScoreboardDelegate) = scoreboardEntity() setTo other.scoreboardEntity()

/** Emits `... < <other>`, keeping the smaller of the two delegated scores. */
context(fn: Function)
infix fun ScoreboardDelegate.minWith(other: ScoreboardDelegate) = scoreboardEntity() minWith other.scoreboardEntity()

/** Emits `... > <other>`, keeping the larger of the two delegated scores. */
context(fn: Function)
infix fun ScoreboardDelegate.maxWith(other: ScoreboardDelegate) = scoreboardEntity() maxWith other.scoreboardEntity()

/** Emits `... >< <other>`, swapping both delegated scores. */
context(fn: Function)
infix fun ScoreboardDelegate.swapWith(other: ScoreboardDelegate) = scoreboardEntity() swapWith other.scoreboardEntity()
