package io.github.ayfri.kore.features.enchantments.effects.builders

import io.github.ayfri.kore.commands.AttributeModifierOperation
import io.github.ayfri.kore.features.enchantments.effects.entity.AllOf
import io.github.ayfri.kore.features.enchantments.effects.entity.Attribute
import io.github.ayfri.kore.features.enchantments.effects.entity.EntityEffect
import io.github.ayfri.kore.features.enchantments.values.Constant
import io.github.ayfri.kore.features.enchantments.values.LevelBased
import io.github.ayfri.kore.features.predicates.Predicate
import io.github.ayfri.kore.features.predicates.toCondition
import io.github.ayfri.kore.generated.arguments.types.AttributeArgument
import io.github.ayfri.kore.generated.arguments.types.AttributeModifierArgument
import io.github.ayfri.kore.serializers.InlineAutoSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.serializer

/** Receiver of the `location_changed` effects: every entity effect, plus [attribute], which no other component reads. */
interface LocationChangedEffectScope : EntityEffectScope {
	/**
	 * Appends an `all_of` effect running every effect built in [block] in order, [attribute] included. A member, so it wins
	 * over the `allOf` extension of [EntityEffectScope], whose block can't take [attribute].
	 */
	fun allOf(block: LocationChangedAllOfScope.() -> Unit = {}) = addEffect(LocationChangedAllOfScope().apply(block).allOf)
}

/**
 * The list of conditional effects of the `location_changed` component, serialized as the bare list.
 *
 * Minecraft Wiki: https://minecraft.wiki/w/Enchantment_definition#Location-based_effects
 */
@Serializable(with = LocationChangedEffectBuilder.Companion.LocationChangedEffectBuilderSerializer::class)
data class LocationChangedEffectBuilder(var effects: List<ConditionalEffect> = emptyList()) : EffectBuilder(), LocationChangedEffectScope {
	override fun addEffect(effect: EntityEffect) {
		effects += ConditionalEffect(effect, effect.requirements)
	}

	companion object {
		data object LocationChangedEffectBuilderSerializer : InlineAutoSerializer<LocationChangedEffectBuilder, List<ConditionalEffect>>(
			serializer<List<ConditionalEffect>>(),
			LocationChangedEffectBuilder::effects,
			::LocationChangedEffectBuilder,
			serialName = "LocationChangedEffectBuilder",
		)
	}
}

/** Collects the effects of an `all_of` block of `location_changed`, where [attribute] is allowed too. */
class LocationChangedAllOfScope internal constructor(internal val allOf: AllOf = AllOf()) : LocationChangedEffectScope {
	override fun addEffect(effect: EntityEffect) {
		allOf.effects += effect
	}
}

/** Sets the conditions the whole `all_of` block runs under. */
fun LocationChangedAllOfScope.requirements(block: Predicate.() -> Unit = {}) {
	allOf.requirements = Predicate().apply(block).toCondition()
}

/**
 * Appends an `attribute` effect, a modifier of [amount] applied to [attribute] with [operation] while the requirements
 * hold, identified by [id].
 *
 * ```kotlin
 * locationChanged {
 *     attribute(AttributeModifierArgument("soul_speed", name), Attributes.MOVEMENT_SPEED, ADD_VALUE, linearLevelBased(0.0405f, 0.0105f)) {
 *         requirements { enchantmentActiveCheck(true) }
 *     }
 * }
 * ```
 *
 * Minecraft Wiki: https://minecraft.wiki/w/Enchantment_definition#attribute
 */
fun LocationChangedEffectScope.attribute(
	id: AttributeModifierArgument,
	attribute: AttributeArgument,
	operation: AttributeModifierOperation,
	amount: LevelBased = Constant(0f),
	block: Attribute.() -> Unit = {},
) = addEffect(Attribute(id, attribute, operation, amount).apply(block))

/** Appends an `attribute` effect whose modifier is identified by `namespace:name`, see [attribute]. */
fun LocationChangedEffectScope.attribute(
	name: String,
	namespace: String = "minecraft",
	attribute: AttributeArgument,
	operation: AttributeModifierOperation,
	amount: LevelBased = Constant(0f),
	block: Attribute.() -> Unit = {},
) = attribute(AttributeModifierArgument(name, namespace), attribute, operation, amount, block)
