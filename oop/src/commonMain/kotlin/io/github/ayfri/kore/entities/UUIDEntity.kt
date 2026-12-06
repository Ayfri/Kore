package io.github.ayfri.kore.entities

import io.github.ayfri.kore.arguments.types.literals.UUIDArgument
import io.github.ayfri.kore.generated.arguments.types.EntityTypeArgument
import io.github.ayfri.kore.utils.nbt

/**
 * OOP entity handle targeting the one spawned entity of [type] whose UUID is [uuid], such as an entity summoned through
 * `EntitySummonData.summon(position, uuid)`. The summon helpers of the `helpers` module return its subclasses,
 * [InteractionEntity], [MannequinEntity] and the display entities.
 */
open class UUIDEntity(val uuid: UUIDArgument, override val type: EntityTypeArgument) : Entity() {
	init {
		selector.type = type
		selector.nbt = nbt { put("UUID", uuid.toNBTIntArray()) }
	}
}
