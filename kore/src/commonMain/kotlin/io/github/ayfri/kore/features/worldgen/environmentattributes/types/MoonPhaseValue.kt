package io.github.ayfri.kore.features.worldgen.environmentattributes.types

import io.github.ayfri.kore.features.worldgen.environmentattributes.EnvironmentAttributeModifier
import io.github.ayfri.kore.features.worldgen.environmentattributes.EnvironmentAttributesScope
import io.github.ayfri.kore.features.worldgen.environmentattributes.environmentAttributeValue
import io.github.ayfri.kore.generated.EnvironmentAttributes
import io.github.ayfri.kore.serializers.LowercaseSerializer
import io.github.ayfri.kore.serializers.InlineAutoSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.serializer

/** The eight phases of the moon, in the order the moon goes through them. */
@Serializable(with = MoonPhase.Companion.MoonPhaseSerializer::class)
enum class MoonPhase {
	FULL_MOON,
	WANING_GIBBOUS,
	THIRD_QUARTER,
	WANING_CRESCENT,
	NEW_MOON,
	WAXING_CRESCENT,
	FIRST_QUARTER,
	WAXING_GIBBOUS;

	companion object {
		data object MoonPhaseSerializer : LowercaseSerializer<MoonPhase>(entries)
	}
}

/** Represents a moon phase environment attribute value. */
@Serializable(with = MoonPhaseValue.Companion.MoonPhaseValueSerializer::class)
data class MoonPhaseValue(
	var value: MoonPhase,
) : EnvironmentAttributesType() {
	companion object {
		data object MoonPhaseValueSerializer : InlineAutoSerializer<MoonPhaseValue, MoonPhase>(
			serializer<MoonPhase>(),
			MoonPhaseValue::value,
			::MoonPhaseValue,
			serialName = "MoonPhaseValue",
		)
	}
}

/** Controls the moon phase, `full_moon` by default. */
fun EnvironmentAttributesScope.moonPhase(
	value: MoonPhase,
	mod: EnvironmentAttributeModifier? = null,
) = apply {
	this[EnvironmentAttributes.Visual.MOON_PHASE] = environmentAttributeValue(MoonPhaseValue(value), mod)
}
