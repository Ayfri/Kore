package io.github.ayfri.kore.commands

import io.github.ayfri.kore.arguments.maths.Vec3
import io.github.ayfri.kore.arguments.types.EntityArgument
import io.github.ayfri.kore.arguments.types.literals.RotationArgument
import io.github.ayfri.kore.arguments.types.literals.literal
import io.github.ayfri.kore.commands.execute.Anchor
import io.github.ayfri.kore.functions.Function

/**
 * Rotates [target] to [rotation], written as yaw then pitch.
 *
 * ```
 * rotate(self(), rotation(90, 45)) // rotate @s 90 45
 * ```
 *
 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/rotate)
 */
fun Function.rotate(target: EntityArgument, rotation: RotationArgument) = addLine(command("rotate", target, rotation))

/**
 * Rotates [target] to face [facingLocation].
 *
 * ```
 * rotateFacing(self(), vec3(0, 64, 0)) // rotate @s facing 0 64 0
 * ```
 *
 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/rotate)
 */
fun Function.rotateFacing(target: EntityArgument, facingLocation: Vec3) =
	addLine(command("rotate", target, literal("facing"), facingLocation))

/**
 * Rotates [target] to face [facingTarget], optionally using [facingAnchor].
 *
 * ```
 * rotateFacingEntity(self(), nearestPlayer(), Anchor.EYES) // rotate @s facing entity @p eyes
 * ```
 *
 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/rotate)
 */
fun Function.rotateFacingEntity(target: EntityArgument, facingTarget: EntityArgument, facingAnchor: Anchor? = null) =
	addLine(command("rotate", target, literal("facing"), literal("entity"), facingTarget, facingAnchor))
