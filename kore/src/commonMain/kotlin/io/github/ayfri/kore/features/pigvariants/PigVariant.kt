package io.github.ayfri.kore.features.pigvariants

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.Generator
import io.github.ayfri.kore.arguments.types.resources.ModelArgument
import io.github.ayfri.kore.data.spawncondition.SpawnConditions
import io.github.ayfri.kore.data.spawncondition.SpawnConditionsHolder
import io.github.ayfri.kore.data.spawncondition.VariantSpawnEntry
import io.github.ayfri.kore.generated.arguments.types.PigVariantArgument
import io.github.ayfri.kore.register
import io.github.ayfri.kore.utils.babyTexture
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * Data-driven definition for a pig variant, as used in Minecraft Java Edition 1.21+.
 *
 * A pig variant specifies a unique model and texture for pigs. It can be associated with a biome
 * and is used to create different colored pigs in the world.
 *
 * Docs: https://kore.ayfri.com/docs/data-driven/variants
 * JSON format reference: https://minecraft.wiki/w/Mob_variant_definitions#Pig
 */
@Serializable
data class PigVariant(
	@Transient
	override var fileName: String = "pig_variant",
	/** The texture asset to use for the pig variant. */
	var assetId: ModelArgument,
	/** The texture asset used by piglets, required by the game. Defaults to [assetId] suffixed with `_baby`, the vanilla naming. */
	var babyAssetId: ModelArgument = assetId.babyTexture(),
	/** The model to use for the pig variant. */
	var model: PigModel = PigModel.NORMAL,
	/** The spawn conditions for this pig variant. */
	override var spawnConditions: List<VariantSpawnEntry> = emptyList(),
) : Generator("pig_variant"), SpawnConditionsHolder {
	override fun generateJson(dataPack: DataPack) = dataPack.jsonEncoder.encodeToString(this)
}

@Deprecated(
	"Moved to `io.github.ayfri.kore.data.spawncondition.spawnConditions`, shared by every mob variant. Removed in the Kore releases for Minecraft 26.4 and later, 2.29 is the last version with it.",
	ReplaceWith("spawnConditions(block)", "io.github.ayfri.kore.data.spawncondition.spawnConditions"),
)
fun PigVariant.spawnConditions(block: SpawnConditions.() -> Unit) = apply { spawnConditions = SpawnConditions().apply(block).entries }

/**
 * Create and register a pig variant in this [DataPack].
 *
 * Produces `data/<namespace>/pig_variant/<fileName>.json`.
 *
 * Docs: https://kore.ayfri.com/docs/data-driven/variants
 * JSON format reference: https://minecraft.wiki/w/Pig#Variants
 */
fun DataPack.pigVariant(
	fileName: String = "pig_variant",
	assetId: ModelArgument,
	model: PigModel = PigModel.NORMAL,
	babyAssetId: ModelArgument = assetId.babyTexture(),
	block: PigVariant.() -> Unit = {},
): PigVariantArgument {
	val pigVariant = PigVariant(fileName, assetId = assetId, babyAssetId = babyAssetId, model = model).apply(block)
	return register(pigVariants, pigVariant, PigVariantArgument.Companion::invoke)
}
