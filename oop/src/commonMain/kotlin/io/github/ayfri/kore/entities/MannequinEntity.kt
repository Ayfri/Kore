package io.github.ayfri.kore.entities

import io.github.ayfri.kore.arguments.types.literals.UUIDArgument
import io.github.ayfri.kore.generated.EntityTypes

/** Handle on one spawned mannequin, returned by `Mannequin.summon` of the `helpers` module. */
class MannequinEntity(uuid: UUIDArgument) : UUIDEntity(uuid, EntityTypes.MANNEQUIN)
