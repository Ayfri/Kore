package io.github.ayfri.kore.entities.display

import io.github.ayfri.kore.arguments.types.literals.UUIDArgument
import io.github.ayfri.kore.entities.UUIDEntity
import io.github.ayfri.kore.generated.EntityTypes

/** Handle on one spawned block display, returned by `DisplayEntityInterpolable.toEntity` of the `helpers` module. */
class BlockDisplayEntity(uuid: UUIDArgument) : UUIDEntity(uuid, EntityTypes.BLOCK_DISPLAY)
