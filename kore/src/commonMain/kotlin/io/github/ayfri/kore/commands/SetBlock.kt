package io.github.ayfri.kore.commands

import io.github.ayfri.kore.arguments.EnumArgument
import io.github.ayfri.kore.arguments.maths.Vec3
import io.github.ayfri.kore.arguments.types.literals.literal
import io.github.ayfri.kore.arguments.types.resources.BlockArgument
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.serializers.LowercaseSerializer
import kotlinx.serialization.Serializable

/** What `/setblock` does with the block already at the position: [REPLACE] is what the game does when no mode is written. */
@Serializable(SetBlockMode.Companion.SetBlockModeSerializer::class)
enum class SetBlockMode : EnumArgument {
	REPLACE,
	DESTROY,
	KEEP;

	companion object {
		data object SetBlockModeSerializer : LowercaseSerializer<SetBlockMode>(entries)
	}
}

/**
 * Places [block] at [pos].
 *
 * The optional [mode] controls what happens when a block is already present, and [strict] makes
 * the command fail on invalid placements instead of silently ignoring them.
 *
 * ```
 * setBlock(vec3(0, 64, 0), Blocks.STONE, SetBlockMode.DESTROY) // setblock 0 64 0 minecraft:stone destroy
 * ```
 *
 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/setblock)
 */
fun Function.setBlock(pos: Vec3, block: BlockArgument, mode: SetBlockMode? = null, strict: Boolean = false) =
	addLine(command("setblock", pos, block, mode, literal(if (strict) "strict" else null)))
