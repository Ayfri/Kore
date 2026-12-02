package io.github.ayfri.kore.commands

import io.github.ayfri.kore.arguments.EnumArgument
import io.github.ayfri.kore.arguments.maths.Vec3
import io.github.ayfri.kore.arguments.types.literals.literal
import io.github.ayfri.kore.arguments.types.resources.BlockArgument
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.serializers.LowercaseSerializer
import kotlinx.serialization.Serializable

/** Behavior of the `/fill` command on existing blocks in the region. */
@Serializable(FillOption.Companion.FillOptionSerializer::class)
enum class FillOption : EnumArgument {
	DESTROY,
	HOLLOW,
	KEEP,
	OUTLINE;

	companion object {
		data object FillOptionSerializer : LowercaseSerializer<FillOption>(entries)
	}
}

/**
 * Fills the cuboid region between [from] and [to] with [block].
 *
 * The optional [fillOption] selects how the command handles existing blocks, and [strict] makes
 * the command fail instead of skipping invalid placements.
 *
 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/fill)
 */
fun Function.fill(from: Vec3, to: Vec3, block: BlockArgument, fillOption: FillOption? = null, strict: Boolean = false) =
	addLine(command("fill", from, to, block, fillOption, literal(if (strict) "strict" else null)))

/**
 * Fills the cuboid region [[from], [to]] with [block], only replacing blocks matching [filter].
 *
 * This is the filtered `/fill` form; [fillOption] controls the post-processing mode and [strict]
 * makes the command fail instead of skipping invalid placements.
 *
 * ```
 * fill(vec3(0, 64, 0), vec3(4, 68, 4), Blocks.GLASS, Blocks.STONE) // fill 0 64 0 4 68 4 minecraft:glass replace minecraft:stone
 * ```
 *
 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/fill)
 */
fun Function.fill(
	from: Vec3,
	to: Vec3,
	block: BlockArgument,
	filter: BlockArgument,
	fillOption: FillOption? = null,
	strict: Boolean = false,
) = addLine(
	command(
		"fill",
		from,
		to,
		block,
		literal("replace"),
		filter,
		fillOption,
		literal(if (strict) "strict" else null)
	)
)
