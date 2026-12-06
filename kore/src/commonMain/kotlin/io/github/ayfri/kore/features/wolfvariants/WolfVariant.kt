package io.github.ayfri.kore.features.wolfvariants

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.Generator
import io.github.ayfri.kore.arguments.types.resources.ModelArgument
import io.github.ayfri.kore.data.spawncondition.SpawnConditions
import io.github.ayfri.kore.data.spawncondition.SpawnConditionsHolder
import io.github.ayfri.kore.data.spawncondition.VariantSpawnEntry
import io.github.ayfri.kore.generated.Textures
import io.github.ayfri.kore.generated.arguments.types.WolfVariantArgument
import io.github.ayfri.kore.register
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * Data-driven definition for a wolf variant, as used in Minecraft Java Edition 1.21+.
 *
 * A wolf variant specifies a unique model and texture for wolves. It can be associated with a biome
 * and is used to create different colored wolves in the world.
 *
 * Docs: https://kore.ayfri.com/docs/data-driven/variants
 * JSON format reference: https://minecraft.wiki/w/Mob_variant_definitions#Wolf
 */
@Serializable
data class WolfVariant(
	@Transient
	override var fileName: String = "wolf_variant",
	/** The different textures for the wolf variant, defaulting to vanilla. */
	var assets: Assets = Assets(),
	/** The different textures used by puppies, required by the game, defaulting to vanilla. */
	var babyAssets: Assets = Assets(Textures.Entity.Wolf.WOLF_ANGRY_BABY, Textures.Entity.Wolf.WOLF_TAME_BABY, Textures.Entity.Wolf.WOLF_BABY),
	override var spawnConditions: List<VariantSpawnEntry> = emptyList(),
) : Generator("wolf_variant"), SpawnConditionsHolder {
	override fun generateJson(dataPack: DataPack) = dataPack.jsonEncoder.encodeToString(this)
}

@Deprecated(
	"Moved to `io.github.ayfri.kore.data.spawncondition.spawnConditions`, shared by every mob variant. Removed in the Kore releases for Minecraft 26.4 and later, 2.29 is the last version with it.",
	ReplaceWith("spawnConditions(block)", "io.github.ayfri.kore.data.spawncondition.spawnConditions"),
)
fun WolfVariant.spawnConditions(block: SpawnConditions.() -> Unit) = apply { spawnConditions = SpawnConditions().apply(block).entries }

/** The different textures for a wolf variant, defaulting to vanilla. */
@Serializable
data class Assets(
	/** The texture for the angry state of the wolf variant. */
	var angry: ModelArgument = Textures.Entity.Wolf.WOLF_ANGRY,
	/** The texture for the tame state of the wolf variant. */
	var tame: ModelArgument = Textures.Entity.Wolf.WOLF_TAME,
	/** The texture for the wild state of the wolf variant. */
	var wild: ModelArgument = Textures.Entity.Wolf.WOLF,
)

/** Sets the different textures for this wolf variant. */
fun WolfVariant.assets(angry: ModelArgument, tame: ModelArgument, wild: ModelArgument) {
	assets = Assets(angry, tame, wild)
}

/** Sets the different textures used by puppies of this wolf variant. */
fun WolfVariant.babyAssets(angry: ModelArgument, tame: ModelArgument, wild: ModelArgument) {
	babyAssets = Assets(angry, tame, wild)
}

/**
 * Create and register a wolf variant in this [DataPack].
 *
 * Produces `data/<namespace>/wolf_variant/<fileName>.json`.
 *
 * Docs: https://kore.ayfri.com/docs/data-driven/variants
 * JSON format reference: https://minecraft.wiki/w/Wolf#Variants
 */
fun DataPack.wolfVariant(
	fileName: String = "wolf_variant",
	block: WolfVariant.() -> Unit = {},
): WolfVariantArgument = register(wolfVariants, WolfVariant(fileName).apply(block), WolfVariantArgument.Companion::invoke)
