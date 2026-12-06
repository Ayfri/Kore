package io.github.ayfri.kore.commands.execute

import io.github.ayfri.kore.arguments.Argument
import io.github.ayfri.kore.arguments.EnumArgument
import io.github.ayfri.kore.arguments.enums.HeightMap
import io.github.ayfri.kore.arguments.maths.Axes
import io.github.ayfri.kore.arguments.maths.Vec3
import io.github.ayfri.kore.arguments.selector.Sort
import io.github.ayfri.kore.arguments.types.EntityArgument
import io.github.ayfri.kore.arguments.types.literals.*
import io.github.ayfri.kore.arguments.types.resources.FunctionArgument
import io.github.ayfri.kore.commands.Command
import io.github.ayfri.kore.commands.function
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.functions.emptyFunction
import io.github.ayfri.kore.functions.generatedFunction
import io.github.ayfri.kore.functions.generatedRunFunction
import io.github.ayfri.kore.functions.runScope
import io.github.ayfri.kore.generated.arguments.types.DimensionArgument
import io.github.ayfri.kore.generated.arguments.types.EntityTypeArgument
import io.github.ayfri.kore.generated.arguments.types.PredicateArgument
import io.github.ayfri.kore.serializers.LowercaseSerializer
import kotlinx.serialization.Serializable

@Serializable(Anchor.Companion.AnchorSerializer::class)
enum class Anchor : EnumArgument {
	FEET,
	EYES;

	companion object {
		data object AnchorSerializer : LowercaseSerializer<Anchor>(entries)
	}
}

@Serializable(Relation.Companion.RelationSerializer::class)
enum class Relation : EnumArgument {
	ATTACKER,
	CONTROLLER,
	LEASHER,
	OWNER,
	ORIGIN,
	PASSENGERS,
	TARGET,
	VEHICLE;

	companion object {
		data object RelationSerializer : LowercaseSerializer<Relation>(entries)
	}
}

class Execute {
	private val array = mutableListOf<Argument>()
	internal var run: FunctionArgument = emptyFunction()

	private fun <T> MutableList<T>.addAll(vararg args: T?) = addAll(args.filterNotNull())

	/** The single entity the chain runs as, `null` once `on`, `summon` or a move of the position may select another one. */
	private var asArg: EntityArgument? = null

	/**
	 * [arg] as `@s` when it selects the entity the chain already runs as:
	 * ```
	 * execute { asTarget(allEntities(true)); run { kill(allEntities(true)) } } // execute as @e[limit=1] run kill @s
	 * execute { asTarget(allEntities(true)); run { kill(allPlayers(true)) } }  // kill @a[limit=1], another base
	 * ```
	 */
	internal fun targetArg(arg: Argument) = when {
		asArg is UUIDArgument && arg is UUIDArgument && asArg == arg -> self()

		(asArg as? SelectorArgument)?.selector?.let {
			it.nbtData.limit == 1 && it.nbtData.sort != Sort.RANDOM && it.toString() == (arg as? SelectorArgument)?.selector?.toString()
		} == true -> self()

		else -> arg
	}

	/** Forgets [asArg] when it picks its entity from the execution position, about to change. */
	private fun moveExecutionPosition() {
		val arguments = (asArg as? SelectorArgument)?.selector?.nbtData ?: return
		val usesPosition = listOf(arguments.x, arguments.y, arguments.z, arguments.dx, arguments.dy, arguments.dz, arguments.distance)
			.any { it != null } || arguments.sort == Sort.NEAREST || arguments.sort == Sort.FURTHEST
		if (usesPosition) asArg = null
	}

	/** Returns the accumulated execute arguments as an array. */
	fun getArguments() = array.toTypedArray()

	/**
	 * Floors the execution position onto the block grid on the given axes.
	 *
	 * ```
	 * execute { align(Axes.XZ); run { say("hi") } } // execute align xz run say hi
	 * ```
	 */
	fun align(axis: Axes) = array.addAll(literal("align"), axis).also { moveExecutionPosition() }

	/**
	 * Sets the execution anchor (`FEET` or `EYES`), affecting `^ ^ ^` local coordinates and `facing` behavior.
	 *
	 * ```
	 * execute { anchored(Anchor.EYES); run { say("hi") } } // execute anchored eyes run say hi
	 * ```
	 */
	fun anchored(anchor: Anchor) = array.addAll(literal("anchored"), anchor)

	/** Executes as the given target, changing the `@s` selector and the executor of the command. */
	fun asTarget(target: EntityArgument) = array.addAll(literal("as"), target).also { asArg = target }

	/** Executes at the given target, changing the position, rotation and dimension to the target's. */
	fun at(target: EntityArgument) = array.addAll(literal("at"), targetArg(target)).also { moveExecutionPosition() }

	/**
	 * Rotates the execution to face the given absolute position.
	 *
	 * ```
	 * execute { facing(vec3(0, 64, 0)); run { say("hi") } } // execute facing 0 64 0 run say hi
	 * ```
	 */
	fun facing(target: Vec3) = array.addAll(literal("facing"), target)

	/**
	 * Rotates the execution to face the given entity, at its [anchor] (`FEET` or `EYES`).
	 *
	 * ```
	 * execute { facingEntity(nearestPlayer(), Anchor.EYES); run { say("hi") } } // execute facing entity @p eyes run say hi
	 * ```
	 */
	fun facingEntity(target: EntityArgument, anchor: Anchor) =
		array.addAll(literal("facing"), literal("entity"), targetArg(target), anchor)

	/**
	 * Sets the execution dimension to the given one.
	 *
	 * ```
	 * execute { inDimension(Dimensions.THE_END); run { say("hi") } } // execute in minecraft:the_end run say hi
	 * ```
	 */
	fun inDimension(dimension: DimensionArgument) = array.addAll(literal("in"), dimension).also { moveExecutionPosition() }

	/** Sets the execution dimension to a custom dimension, identified by [customDimension] and [namespace]. */
	fun inDimension(customDimension: String, namespace: String = "minecraft") =
		inDimension(DimensionArgument(customDimension, namespace))

	/**
	 * Sets the execution position to the given absolute position.
	 *
	 * ```
	 * execute { positioned(vec3(0, 64, 0)); run { say("hi") } } // execute positioned 0 64 0 run say hi
	 * execute { positioned(vec3(0, 0, 1).local); run { say("hi") } } // execute positioned ^ ^ ^1 run say hi
	 * ```
	 */
	fun positioned(pos: Vec3) = array.addAll(literal("positioned"), pos).also { moveExecutionPosition() }

	/** Sets the execution position to the given target's position. */
	fun positionedAs(target: EntityArgument) =
		array.addAll(literal("positioned"), literal("as"), targetArg(target)).also { moveExecutionPosition() }

	/**
	 * Sets the execution rotation to the given rotation.
	 *
	 * ```
	 * execute { rotated(rotation(90, 0)); run { say("hi") } } // execute rotated 90 0 run say hi
	 * ```
	 */
	fun rotated(rotation: RotationArgument) = array.addAll(literal("rotated"), rotation)

	/** Sets the execution rotation to the given target's rotation. */
	fun rotatedAs(target: EntityArgument) = array.addAll(literal("rotated"), literal("as"), targetArg(target))

	/** Runs the chained command only if the conditions defined in [block] match. */
	fun ifCondition(block: ExecuteCondition.() -> Unit) = array.addAll(ExecuteCondition(this, false).apply(block).arguments)

	/** Runs the chained command only if all the given [predicates] match. */
	fun ifCondition(vararg predicates: PredicateArgument) =
		array.addAll(ExecuteCondition(this, false).apply { predicates.forEach(::predicate) }.arguments)

	/** Runs the chained command only if the conditions defined in [block] do NOT match. */
	fun unlessCondition(block: ExecuteCondition.() -> Unit) = array.addAll(ExecuteCondition(this, true).apply(block).arguments)

	/** Runs the chained command only if none of the given [predicates] match. */
	fun unlessCondition(vararg predicates: PredicateArgument) =
		array.addAll(ExecuteCondition(this, true).apply { predicates.forEach(::predicate) }.arguments)

	/** Executes the command as/at an entity derived from the current executor via the given [relation] (e.g. `OWNER`, `VEHICLE`, `TARGET`). */
	fun on(relation: Relation) = array.addAll(literal("on"), relation).also { asArg = null }

	/**
	 * Sets the execution Y position to the top block matching the given heightmap at the current X/Z.
	 *
	 * ```
	 * execute { positionedOver(HeightMap.WORLD_SURFACE); run { say("hi") } } // execute positioned over world_surface run say hi
	 * ```
	 */
	fun positionedOver(heightMap: HeightMap) =
		array.addAll(literal("positioned"), literal("over"), heightMap).also { moveExecutionPosition() }

	/** Stores the return value of the chained command into the destination defined in [block]. */
	fun storeResult(block: ExecuteStore.() -> List<Argument>) =
		array.addAll(literal("store"), literal("result"), *ExecuteStore(this).block().toTypedArray())

	/** Stores the success value (0 or 1) of the chained command into the destination defined in [block]. */
	fun storeSuccess(block: ExecuteStore.() -> List<Argument>) =
		array.addAll(literal("store"), literal("success"), *ExecuteStore(this).block().toTypedArray())

	/** Summons a new entity of the given type and executes the chained command as/at it. */
	fun summon(entity: EntityTypeArgument) = array.addAll(literal("summon"), entity).also { asArg = null }

	/** Rewrites the entity arguments of a command inlined into the chain, so a selector equal to the `as` target becomes `@s`. */
	private fun inlineTargets(command: Command) = command.arguments.indices.forEach { index ->
		val argument = command.arguments[index]
		if (argument is EntityArgument) command.arguments[index] = targetArg(argument)
	}

	/**
	 * Runs the given [block] as the final command of the execute chain.
	 *
	 * [block] is evaluated exactly once. If it produced no command, the execute chain does nothing. If it produced a
	 * single command, it is inlined directly; otherwise a generated function is created and invoked. Entity arguments
	 * of an inlined command are rewritten through [targetArg] to keep `@s` semantics consistent.
	 */
	context(fn: Function)
	fun run(block: Function.() -> Unit): FunctionArgument {
		val function = fn.runScope().apply(block)

		val commandLineCount = function.commandLines.size
		if (commandLineCount == 0) {
			run = emptyFunction(fn.datapack)
			return run
		}

		if (function.commands.size == 1 && commandLineCount == 1) {
			val command = function.commands.single().also(::inlineTargets)
			if (command.hasMacro) {
				command.hasMacro = false
				fn.nextLineHasMacro = true
			}
			run = emptyFunction(fn.datapack) { addLine(command) }
			return run
		}

		val generatedFunction = fn.generatedRunFunction(function.lines)
		run = generatedFunction

		return generatedFunction
	}

	/**
	 * Runs a newly generated function with the given [name], [namespace] and [directory] as the final command of the execute chain,
	 * the namespace defaulting to the one of the function the chain is written in.
	 */
	context(fn: Function)
	fun run(name: String, namespace: String = fn.namespace.ifEmpty { fn.datapack.name }, directory: String = "", block: Function.() -> Unit) =
		fn.datapack.generatedFunction(name, namespace, directory, block).also { run = it }

	/** Runs the given existing [function] as the final command of the execute chain. */
	fun run(function: FunctionArgument) {
		run = emptyFunction { function(function) }
	}
}
