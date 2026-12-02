package io.github.ayfri.kore.commands

import io.github.ayfri.kore.arguments.maths.Vec3
import io.github.ayfri.kore.arguments.maths.vec3
import io.github.ayfri.kore.arguments.types.literals.compound
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.generated.arguments.types.EntityTypeArgument
import net.benwoodworth.knbt.NbtCompound
import net.benwoodworth.knbt.NbtCompoundBuilder
import net.benwoodworth.knbt.buildNbtCompound

/**
 * Summons [entity] at [pos] and writes the NBT payload as SNBT.
 *
 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/summon)
 */
fun Function.summon(entity: EntityTypeArgument, pos: Vec3, nbt: NbtCompound?) = addLine(command("summon", entity, pos, compound(nbt)))

/**
 * Summons [entity] at [pos] and serializes the builder output as SNBT. Without a [pos], the entity spawns at the executing position (`~ ~ ~`).
 *
 * ```
 * summon(EntityTypes.ZOMBIE, vec3(0, 64, 0)) { this["NoAI"] = true } // summon minecraft:zombie 0 64 0 {NoAI:1b}
 * summon(EntityTypes.BAT) // summon minecraft:bat ~ ~ ~
 * ```
 *
 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/summon)
 */
fun Function.summon(entity: EntityTypeArgument, pos: Vec3 = vec3(), nbt: (NbtCompoundBuilder.() -> Unit)? = null) =
	summon(entity, pos, nbt?.let { buildNbtCompound(it) })
