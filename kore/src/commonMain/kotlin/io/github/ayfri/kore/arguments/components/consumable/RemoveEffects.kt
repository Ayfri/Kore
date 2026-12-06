package io.github.ayfri.kore.arguments.components.consumable

import io.github.ayfri.kore.generated.arguments.MobEffectOrTagArgument
import io.github.ayfri.kore.serializers.InlinableList
import kotlinx.serialization.Serializable

/**
 * Removes the [effects] from the consumer, written as one id, a list of ids or a `#tag`.
 *
 * ```
 * removeEffects(Effects.POISON)                     // {type:"minecraft:remove_effects",effects:"minecraft:poison"}
 * removeEffects(MobEffectTagArgument("harmful", "my_pack")) // effects:"#my_pack:harmful"
 * ```
 */
@Serializable
data class RemoveEffects(
	var effects: InlinableList<MobEffectOrTagArgument> = emptyList(),
) : ConsumeEffect()

/** Removes the [effects], mob effect ids or a single mob effect tag, from the consumer. */
fun ConsumeEffects.removeEffects(vararg effects: MobEffectOrTagArgument) = apply { this.effects += RemoveEffects(effects.toList()) }
