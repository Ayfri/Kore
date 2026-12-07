package io.github.ayfri.kore.entities

import io.github.ayfri.kore.arguments.types.literals.UUIDArgument
import io.github.ayfri.kore.generated.arguments.types.EntityTypeArgument
import io.github.ayfri.kore.utils.nbt

/**
 * OOP entity handle targeting the one spawned entity of [type] whose UUID is [uuid], such as an entity summoned through
 * `EntitySummonData.summon(position, uuid)`. The summon helpers of the `helpers` module return its subclasses,
 * [InteractionEntity], [MannequinEntity] and the display entities.
 *
 * Commands target it by its UUID, which the game looks up directly. A selector with filters added through [asSelector]
 * matches its `UUID` NBT instead, which reads the NBT of every candidate entity.
 * ```
 * entity.kill()                               // kill 00000000-0000-0000-0000-000000000001
 * entity.asSelector { tag = "shown" }         // @e[limit=1,nbt={UUID:[I;0,0,0,1]},tag=shown,type=minecraft:mannequin]
 * ```
 */
open class UUIDEntity(val uuid: UUIDArgument, override val type: EntityTypeArgument) : Entity() {
	init {
		selector.type = type
		selector.nbt = nbt { put("UUID", uuid.toNBTIntArray()) }
	}

	override fun asArgument() = uuid

	override fun asScoreHolder() = uuid
}
