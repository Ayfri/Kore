package io.github.ayfri.kore.features.catvariants

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.Generator
import io.github.ayfri.kore.arguments.types.resources.ModelArgument
import io.github.ayfri.kore.data.spawncondition.SpawnConditions
import io.github.ayfri.kore.data.spawncondition.SpawnConditionsHolder
import io.github.ayfri.kore.data.spawncondition.VariantSpawnEntry
import io.github.ayfri.kore.generated.arguments.types.CatVariantArgument
import io.github.ayfri.kore.register
import io.github.ayfri.kore.utils.babyTexture
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * Data-driven cat variant definition.
 *
 * Cat variants are used to define the appearance of cats in the world.
 * They can be associated with a biome and are used to create different colored cats in the world.
 *
 * Docs: https://kore.ayfri.com/docs/data-driven/variants
 * JSON format reference: https://minecraft.wiki/w/Mob_variant_definitions#Cat
 */
@Serializable
data class CatVariant(
	@Transient
	override var fileName: String = "cat_variant",
	/** The texture asset to use for the cat variant. */
	var assetId: ModelArgument,
	/** The texture asset used by kittens, required by the game. Defaults to [assetId] suffixed with `_baby`, the vanilla naming. */
	var babyAssetId: ModelArgument = assetId.babyTexture(),
	/** The spawn conditions for this cat variant. */
	override var spawnConditions: List<VariantSpawnEntry> = emptyList(),
) : Generator("cat_variant"), SpawnConditionsHolder {
	override fun generateJson(dataPack: DataPack) = dataPack.jsonEncoder.encodeToString(this)
}

@Deprecated(
	"Moved to `io.github.ayfri.kore.data.spawncondition.spawnConditions`, shared by every mob variant. Removed in the Kore releases for Minecraft 26.4 and later, 2.29 is the last version with it.",
	ReplaceWith("spawnConditions(block)", "io.github.ayfri.kore.data.spawncondition.spawnConditions"),
)
fun CatVariant.spawnConditions(block: SpawnConditions.() -> Unit) = apply { spawnConditions = SpawnConditions().apply(block).entries }

/**
 * Create and register a cat variant in this [DataPack].
 *
 * Produces `data/<namespace>/cat_variant/<fileName>.json`.
 *
 * Docs: https://kore.ayfri.com/docs/data-driven/variants
 * JSON format reference: https://minecraft.wiki/w/Cat#Variants
 */
fun DataPack.catVariant(
	fileName: String = "cat_variant",
	assetId: ModelArgument,
	spawnConditions: List<VariantSpawnEntry> = emptyList(),
	babyAssetId: ModelArgument = assetId.babyTexture(),
	init: CatVariant.() -> Unit = {},
): CatVariantArgument {
	val catVariant = CatVariant(fileName, assetId = assetId, babyAssetId = babyAssetId, spawnConditions = spawnConditions).apply(init)
	return register(catVariants, catVariant, CatVariantArgument.Companion::invoke)
}
