package io.github.ayfri.kore.arguments.components.item

import io.github.ayfri.kore.arguments.components.Component
import io.github.ayfri.kore.arguments.components.ComponentsScope
import io.github.ayfri.kore.arguments.components.consumable.ApplyEffects
import io.github.ayfri.kore.arguments.components.consumable.ConsumeEffect
import io.github.ayfri.kore.arguments.components.consumable.ConsumeEffects
import io.github.ayfri.kore.generated.ItemComponentTypes
import kotlinx.serialization.Serializable

/**
 * Represents the `minecraft:death_protection` item component, which prevents death and applies effects when the holder would die (like a totem).
 *
 * Docs: https://kore.ayfri.com/docs/concepts/components
 * Minecraft Wiki: https://minecraft.wiki/w/Data_component_format#death_protection
 *
 * @property deathEffects The consume effects applied when the holder is saved, the same ones as [ConsumableComponent.onConsumeEffects].
 */
@Serializable
data class DeathProtectionComponent(
	var deathEffects: List<ConsumeEffect>? = null,
) : Component()

/** Prevents death and applies [deathEffects] when the holder would die (like a totem). */
fun ComponentsScope.deathProtection(deathEffects: List<ConsumeEffect>? = null) = apply {
	this[ItemComponentTypes.DEATH_PROTECTION] = DeathProtectionComponent(deathEffects)
}

/** Prevents death and gives the [effects] when the holder would die, as one `apply_effects` consume effect. */
fun ComponentsScope.deathProtection(vararg effects: Effect) = apply {
	this[ItemComponentTypes.DEATH_PROTECTION] = DeathProtectionComponent(listOf(ApplyEffects(effects.toList(), 1f)))
}

/**
 * Prevents death and applies the effects set in [block] when the holder would die, like the totem of undying:
 * ```
 * deathProtection {
 *     deathEffects {
 *         clearAllEffects()
 *         applyEffects(1f, Effect(Effects.REGENERATION, 900, 1, ambient = false, showParticles = true, showIcon = true))
 *     }
 * }
 * ```
 */
fun ComponentsScope.deathProtection(block: DeathProtectionComponent.() -> Unit) = apply {
	this[ItemComponentTypes.DEATH_PROTECTION] = DeathProtectionComponent().apply(block)
}

/** Sets the consume effects applied when the holder is saved from death. */
fun DeathProtectionComponent.deathEffects(block: ConsumeEffects.() -> Unit) {
	deathEffects = ConsumeEffects().apply(block).effects
}

/** Gives the [effects] when the holder is saved from death, as one `apply_effects` consume effect. */
fun DeathProtectionComponent.effects(vararg effects: Effect) {
	deathEffects = listOf(ApplyEffects(effects.toList(), 1f))
}
