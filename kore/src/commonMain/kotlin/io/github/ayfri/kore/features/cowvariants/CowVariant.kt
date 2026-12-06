package io.github.ayfri.kore.features.cowvariants

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.Generator
import io.github.ayfri.kore.arguments.types.resources.ModelArgument
import io.github.ayfri.kore.data.spawncondition.SpawnConditions
import io.github.ayfri.kore.data.spawncondition.SpawnConditionsHolder
import io.github.ayfri.kore.data.spawncondition.VariantSpawnEntry
import io.github.ayfri.kore.generated.arguments.types.CowVariantArgument
import io.github.ayfri.kore.register
import io.github.ayfri.kore.utils.babyTexture
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * Data-driven cow variant definition.
 *
 * A cow variant specifies a unique model and texture for cows. It can be associated with a biome
 * and is used to create different colored cows in the world.
 *
 * Docs: https://kore.ayfri.com/docs/data-driven/variants
 * JSON format reference: https://minecraft.wiki/w/Mob_variant_definitions#Cow
 */
@Serializable
data class CowVariant(
	@Transient
	override var fileName: String = "cow_variant",
	/** The texture asset to use for the cow variant. */
	var assetId: ModelArgument,
	/** The texture asset used by calves, required by the game. Defaults to [assetId] suffixed with `_baby`, the vanilla naming. */
	var babyAssetId: ModelArgument = assetId.babyTexture(),
	/** The model to use for the cow variant. */
	var model: CowModel,
	/** The spawn conditions for this cow variant. */
	override var spawnConditions: List<VariantSpawnEntry> = emptyList(),
) : Generator("cow_variant"), SpawnConditionsHolder {
	override fun generateJson(dataPack: DataPack) = dataPack.jsonEncoder.encodeToString(this)
}

@Deprecated(
	"Moved to `io.github.ayfri.kore.data.spawncondition.spawnConditions`, shared by every mob variant. Removed in the Kore releases for Minecraft 26.4 and later, 2.29 is the last version with it.",
	ReplaceWith("spawnConditions(block)", "io.github.ayfri.kore.data.spawncondition.spawnConditions"),
)
fun CowVariant.spawnConditions(block: SpawnConditions.() -> Unit) = apply { spawnConditions = SpawnConditions().apply(block).entries }

/**
 * Create and register a cow variant in this [DataPack].
 *
 * Produces `data/<namespace>/cow_variant/<fileName>.json`.
 *
 * Docs: https://kore.ayfri.com/docs/data-driven/variants
 * JSON format reference: https://minecraft.wiki/w/Cow#Variants
 */
fun DataPack.cowVariant(
	fileName: String = "cow_variant",
	assetId: ModelArgument,
	model: CowModel,
	babyAssetId: ModelArgument = assetId.babyTexture(),
	block: CowVariant.() -> Unit = {}
): CowVariantArgument {
	val cowVariant = CowVariant(fileName, assetId = assetId, babyAssetId = babyAssetId, model = model).apply(block)
	return register(cowVariants, cowVariant, CowVariantArgument.Companion::invoke)
}
