package io.github.ayfri.kore.features.frogvariants

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.Generator
import io.github.ayfri.kore.arguments.types.resources.ModelArgument
import io.github.ayfri.kore.data.spawncondition.SpawnConditions
import io.github.ayfri.kore.data.spawncondition.SpawnConditionsHolder
import io.github.ayfri.kore.data.spawncondition.VariantSpawnEntry
import io.github.ayfri.kore.register
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * Data-driven frog variant definition.
 *
 * Frog variants are used to define the appearance of frogs in the world.
 * They can be associated with a biome and are used to create different colored frogs in the world.
 *
 * Docs: https://kore.ayfri.com/docs/data-driven/variants
 * JSON format reference: https://minecraft.wiki/w/Mob_variant_definitions#Frog
 */
@Serializable
data class FrogVariant(
	@Transient
	override var fileName: String = "frog_variant",
	/** The texture asset to use for the frog variant. */
	var assetId: ModelArgument,
	/** The spawn conditions for this frog variant. */
	override var spawnConditions: List<VariantSpawnEntry> = emptyList()
) : Generator("frog_variant"), SpawnConditionsHolder {
	override fun generateJson(dataPack: DataPack) = dataPack.jsonEncoder.encodeToString(this)
}

@Deprecated(
	"Moved to `io.github.ayfri.kore.data.spawncondition.spawnConditions`, shared by every mob variant. Removed in the Kore releases for Minecraft 26.4 and later, 2.29 is the last version with it.",
	ReplaceWith("spawnConditions(block)", "io.github.ayfri.kore.data.spawncondition.spawnConditions"),
)
fun FrogVariant.spawnConditions(block: SpawnConditions.() -> Unit) = apply { spawnConditions = SpawnConditions().apply(block).entries }

/**
 * Create and register a frog variant in this [DataPack].
 *
 * Produces `data/<namespace>/frog_variant/<fileName>.json`.
 *
 * Docs: https://kore.ayfri.com/docs/data-driven/variants
 * JSON format reference: https://minecraft.wiki/w/Frog#Variants
 */
fun DataPack.frogVariant(
	fileName: String = "frog_variant",
	assetId: ModelArgument,
	spawnConditions: List<VariantSpawnEntry> = emptyList(),
	init: FrogVariant.() -> Unit = {},
): ModelArgument = register(frogVariants, FrogVariant(fileName, assetId, spawnConditions).apply(init), ModelArgument.Companion::invoke)
