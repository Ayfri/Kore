package io.github.ayfri.kore.entities

import io.github.ayfri.kore.arguments.types.literals.UUIDArgument
import io.github.ayfri.kore.generated.EntityTypes

/** Handle on one spawned interaction, returned by `Interaction.summon` of the `helpers` module. */
class InteractionEntity(uuid: UUIDArgument) : UUIDEntity(uuid, EntityTypes.INTERACTION)
