package io.github.ayfri.kore.commands

import io.github.ayfri.kore.arguments.EnumArgument
import io.github.ayfri.kore.arguments.maths.Vec3
import io.github.ayfri.kore.arguments.types.literals.literal
import io.github.ayfri.kore.arguments.types.resources.BlockArgument
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.serializers.LowercaseSerializer
import kotlinx.serialization.Serializable

/**
 * What the `/fill` command does with the blocks already in the region, one per command. [STRICT] makes the command fail instead
 * of skipping invalid placements, and with a `filter` only [DESTROY], [HOLLOW], [OUTLINE] and [STRICT] are allowed.
 */
@Serializable(FillOption.Companion.FillOptionSerializer::class)
enum class FillOption : EnumArgument {
	DESTROY,
	HOLLOW,
	KEEP,
	OUTLINE,
	REPLACE,
	STRICT;

	companion object {
		data object FillOptionSerializer : LowercaseSerializer<FillOption>(entries)
	}
}

/**
 * Fills the cuboid region between [from] and [to] with [block], [fillOption] selecting how the command handles the blocks
 * already there.
 *
 * ```
 * fill(vec3(0, 64, 0), vec3(4, 68, 4), Blocks.GLASS, FillOption.HOLLOW) // fill 0 64 0 4 68 4 minecraft:glass hollow
 * ```
 *
 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/fill)
 */
fun Function.fill(from: Vec3, to: Vec3, block: BlockArgument, fillOption: FillOption? = null) =
	addLine(command("fill", from, to, block, fillOption))

/**
 * Fills the cuboid region [[from], [to]] with [block], only replacing blocks matching [filter], [fillOption] being one of
 * [FillOption.DESTROY], [FillOption.HOLLOW], [FillOption.OUTLINE] or [FillOption.STRICT].
 *
 * ```
 * fill(vec3(0, 64, 0), vec3(4, 68, 4), Blocks.GLASS, Blocks.STONE) // fill 0 64 0 4 68 4 minecraft:glass replace minecraft:stone
 * ```
 *
 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/fill)
 */
fun Function.fill(from: Vec3, to: Vec3, block: BlockArgument, filter: BlockArgument, fillOption: FillOption? = null): Command {
	require(fillOption != FillOption.KEEP && fillOption != FillOption.REPLACE) {
		"A filtered fill takes no '${fillOption?.name?.lowercase()}' option, only destroy, hollow, outline or strict."
	}
	return addLine(command("fill", from, to, block, literal("replace"), filter, fillOption))
}
