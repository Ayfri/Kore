package io.github.ayfri.kore.website.components.doc

import kotlin.math.round

internal enum class TracerDimension(val id: String, val constant: String, val scale: Double) {
	OVERWORLD("minecraft:overworld", "OVERWORLD", 1.0),
	NETHER("minecraft:the_nether", "THE_NETHER", 8.0),
	END("minecraft:the_end", "THE_END", 1.0);

	val label get() = id.removePrefix("minecraft:")
}

/** [skin] is the texture of the player skin the map crops the face from, null for a mob drawn as its spawn egg. */
internal class TracerActor(val name: String, val skin: String?, val x: Double, val y: Double, val z: Double, val yaw: Double) {
	val player get() = skin != null
}

/** Steve stands near the world spawn, Alex far away next to the zombie, so `@p` picks someone else once the position moves. */
internal val TRACER_ACTORS = listOf(
	TracerActor("Steve", "entity/player/wide/steve", x = 2.0, y = 64.0, z = 3.0, yaw = 0.0),
	TracerActor("Alex", "entity/player/slim/alex", x = 40.0, y = 70.0, z = -16.0, yaw = 180.0),
	TracerActor("Zombie", null, x = 36.0, y = 64.0, z = -12.0, yaw = 90.0),
)

internal data class TracerContext(
	val executor: TracerActor?,
	val x: Double,
	val y: Double,
	val z: Double,
	val yaw: Double,
	val pitch: Double,
	val dimension: TracerDimension,
) {
	fun distanceTo(actor: TracerActor) = (actor.x - x) * (actor.x - x) + (actor.y - y) * (actor.y - y) + (actor.z - z) * (actor.z - z)

	/** `execute in` scales x and z by the ratio of the coordinate scales, like a nether portal (`CommandSourceStack.withLevel`). */
	fun into(target: TracerDimension) = if (target == dimension) this else (dimension.scale / target.scale).let {
		copy(x = x * it, z = z * it, dimension = target)
	}
}

/** A function run by the server has no executor and runs at the world spawn. */
internal val TRACER_SERVER = TracerContext(executor = null, x = 0.0, y = 64.0, z = 0.0, yaw = 0.0, pitch = 0.0, dimension = TracerDimension.OVERWORLD)

/**
 * Without arguments, `@a`, `@e`, `@n` and `@p` search every dimension, `@n` and `@p` by distance from the current position.
 * `@n` counts the executor too, so it finds the zombie itself when run at the zombie.
 */
internal enum class TracerSelector(val text: String, val label: String, val kotlin: String, val pick: (TracerContext) -> List<TracerActor>) {
	ALL_PLAYERS("@a", "@a", "allPlayers()", { TRACER_ACTORS.filter { it.player } }),
	ZOMBIES("@e[type=minecraft:zombie]", "@e[type=zombie]", "allEntities { type = EntityTypes.ZOMBIE }", { TRACER_ACTORS.filter { !it.player } }),
	NEAREST_ENTITY("@n", "@n", "nearestEntity()", { listOf(TRACER_ACTORS.minBy(it::distanceTo)) }),
	NEAREST_PLAYER("@p", "@p", "nearestPlayer()", { context -> listOf(TRACER_ACTORS.filter { it.player }.minBy(context::distanceTo)) }),
	SELF("@s", "@s", "self()", { listOfNotNull(it.executor) }),
}

/** One subcommand: its text in the mcfunction, its Kore call, and the contexts it turns one context into, none when it fails. */
internal sealed interface TracerStep {
	val command: String
	val kotlin: String
	fun next(context: TracerContext): List<TracerContext>
}

internal data class TracerAs(val selector: TracerSelector) : TracerStep {
	override val command get() = "as ${selector.text}"
	override val kotlin get() = "asTarget(${selector.kotlin})"
	override fun next(context: TracerContext) = selector.pick(context).map { context.copy(executor = it) }
}

internal data class TracerAt(val selector: TracerSelector) : TracerStep {
	override val command get() = "at ${selector.text}"
	override val kotlin get() = "at(${selector.kotlin})"
	override fun next(context: TracerContext) = selector.pick(context).map {
		context.copy(x = it.x, y = it.y, z = it.z, yaw = it.yaw, pitch = 0.0, dimension = TracerDimension.OVERWORLD)
	}
}

/** The game centers a whole absolute x or z on its block (`0` is `0.5`), never y nor a relative offset (`WorldCoordinate.parseDouble`). */
internal data class TracerPositioned(val x: Int, val y: Int, val z: Int, val relative: Boolean) : TracerStep {
	override val command get() = "positioned " + if (relative) listOf(x, y, z).joinToString(" ") { if (it == 0) "~" else "~$it" } else "$x $y $z"
	override val kotlin get() = "positioned(vec3($x, $y, $z)${if (relative) ".relative" else ""})"
	override fun next(context: TracerContext) = listOf(
		if (relative) context.copy(x = context.x + x, y = context.y + y, z = context.z + z)
		else context.copy(x = x + 0.5, y = y.toDouble(), z = z + 0.5)
	)
}

internal data class TracerRotated(val yaw: Int, val pitch: Int) : TracerStep {
	override val command get() = "rotated $yaw $pitch"
	override val kotlin get() = "rotated(rotation($yaw, $pitch))"
	override fun next(context: TracerContext) = listOf(context.copy(yaw = yaw.toDouble(), pitch = pitch.toDouble()))
}

internal data class TracerIn(val dimension: TracerDimension) : TracerStep {
	override val command get() = "in ${dimension.id}"
	override val kotlin get() = "inDimension(Dimensions.${dimension.constant})"
	override fun next(context: TracerContext) = listOf(context.into(dimension))
}

/** Each subcommand the chain editor can add, with the arguments it starts with. */
internal enum class TracerStepKind(val label: String, val create: () -> TracerStep) {
	AS("as", { TracerAs(TracerSelector.ALL_PLAYERS) }),
	AT("at", { TracerAt(TracerSelector.SELF) }),
	POSITIONED("positioned", { TracerPositioned(0, 2, 0, relative = true) }),
	ROTATED("rotated", { TracerRotated(90, 0) }),
	IN("in", { TracerIn(TracerDimension.NETHER) }),
}

internal class TracerPreset(val label: String, val caption: String, val steps: List<TracerStep>)

internal val TRACER_PRESETS = listOf(
	TracerPreset(
		"@p after at", "`@p` is measured from the current position: after `at @s` it is the zombie's, so Alex is picked. Remove `at @s` and Steve, nearest to the world spawn, is.",
		listOf(TracerAs(TracerSelector.ZOMBIES), TracerAt(TracerSelector.SELF), TracerAs(TracerSelector.NEAREST_PLAYER)),
	),
	TracerPreset(
		"at @a forks", "Each player runs the rest at every player: 2 players give 4 contexts, so `say hi` runs 4 times. `at @s` keeps one context per player.",
		listOf(TracerAs(TracerSelector.ALL_PLAYERS), TracerAt(TracerSelector.ALL_PLAYERS)),
	),
	TracerPreset(
		"as without at", "`as` only changes the executor: both players still run at the world spawn, so `~ ~2 ~` is 2 blocks above it. Add `at @s` after `as @a` to move to each player.",
		listOf(TracerAs(TracerSelector.ALL_PLAYERS), TracerPositioned(0, 2, 0, relative = true)),
	),
	TracerPreset(
		"nether scale", "Entering the nether divides x and z by 8, like a portal: Alex at 40 -16 runs at 5 -2. y doesn't change.",
		listOf(TracerAs(TracerSelector.ALL_PLAYERS), TracerAt(TracerSelector.SELF), TracerIn(TracerDimension.NETHER)),
	),
)

/** Three decimals at most, a round Double printing as `5` on JS. */
internal fun Double.tracerShort() = (round(this * 1000) / 1000 + 0.0).toString()
