package io.github.ayfri.kore.commands

import io.github.ayfri.kore.arguments.EnumArgument
import io.github.ayfri.kore.arguments.maths.Vec3
import io.github.ayfri.kore.arguments.types.resources.BlockArgument
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.serializers.LowercaseSerializer
import kotlinx.serialization.Serializable

/**
 * What `/setblock` does with the block already at the position, one per command: [REPLACE] is what the game does when no mode is
 * written, and [STRICT] makes the command fail on invalid placements instead of silently ignoring them.
 */
@Serializable(SetBlockMode.Companion.SetBlockModeSerializer::class)
enum class SetBlockMode : EnumArgument {
	REPLACE,
	DESTROY,
	KEEP,
	STRICT;

	companion object {
		data object SetBlockModeSerializer : LowercaseSerializer<SetBlockMode>(entries)
	}
}

/**
 * Places [block] at [pos].
 *
 * The optional [mode] controls what happens when a block is already present.
 *
 * ```
 * setBlock(vec3(0, 64, 0), Blocks.STONE, SetBlockMode.DESTROY) // setblock 0 64 0 minecraft:stone destroy
 * ```
 *
 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/setblock)
 */
fun Function.setBlock(pos: Vec3, block: BlockArgument, mode: SetBlockMode? = null) =
	addLine(command("setblock", pos, block, mode))
