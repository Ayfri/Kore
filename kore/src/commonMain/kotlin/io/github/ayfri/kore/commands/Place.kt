package io.github.ayfri.kore.commands

import io.github.ayfri.kore.arguments.EnumArgument
import io.github.ayfri.kore.arguments.maths.Vec3
import io.github.ayfri.kore.arguments.maths.vec3
import io.github.ayfri.kore.arguments.types.literals.float
import io.github.ayfri.kore.arguments.types.literals.int
import io.github.ayfri.kore.arguments.types.literals.literal
import io.github.ayfri.kore.features.worldgen.configuredfeature.ConfiguredFeatures
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.generated.arguments.types.JigsawArgument
import io.github.ayfri.kore.generated.arguments.worldgen.types.FeatureArgument
import io.github.ayfri.kore.generated.arguments.worldgen.types.ConfiguredStructureArgument
import io.github.ayfri.kore.generated.arguments.worldgen.types.StructureArgument
import io.github.ayfri.kore.generated.arguments.worldgen.types.TemplatePoolArgument
import io.github.ayfri.kore.serializers.LowercaseSerializer
import io.github.ayfri.kore.utils.encodeToDataPackSnbt
import kotlinx.serialization.Serializable
import io.github.ayfri.kore.dataPack as dpFunction

/**
 * Places the configured [feature] at the executing position or at [pos].
 *
 * ```
 * placeFeature(Features.BONUS_CHEST, vec3(0, 64, 0)) // place feature minecraft:bonus_chest 0 64 0
 * ```
 */
fun Function.placeFeature(feature: FeatureArgument, pos: Vec3? = null) =
	addLine(command("place", literal("feature"), feature, pos))

/**
 * Builds a configured feature with [block] and places it inline, as SNBT, at the executing position or at [pos].
 *
 * The feature isn't written to the pack, so the file name given to the builder is unused.
 *
 * ```
 * placeFeature(vec3(0, 64, 0)) { simpleBlock("unused") { toPlace = simpleStateProvider(Blocks.STONE) } }
 * ```
 */
fun Function.placeFeature(pos: Vec3? = null, block: ConfiguredFeatures.() -> FeatureArgument): Command {
	val tempDp = dpFunction("") {}
	ConfiguredFeatures(tempDp).block()
	if (tempDp.configuredFeatures.isEmpty()) error("Please provide a configured feature to place.")
	return addLine(command("place", literal("feature"), literal(encodeToDataPackSnbt(tempDp.configuredFeatures.first().featureConfig)), pos))
}

/**
 * Starts jigsaw generation from the given template [pool] and [target] pool element.
 *
 * ```
 * placeJigsaw(TemplatePools.AncientCity.SCULK, JigsawArgument("baz"), 5, vec3(0, 64, 0))
 * // place jigsaw minecraft:ancient_city/sculk minecraft:baz 5 0 64 0
 * ```
 *
 * @param maxDepth Maximum jigsaw depth to generate.
 * @param pos Optional starting position (defaults to the executing position).
 */
fun Function.placeJigsaw(
	pool: TemplatePoolArgument,
	target: JigsawArgument,
	maxDepth: Int,
	pos: Vec3? = null,
) = addLine(command("place", literal("jigsaw"), pool, target, int(maxDepth), pos))

/**
 * Starts jigsaw generation using a raw [target] resource id.
 *
 * Prefer the [JigsawArgument] overload for type-safety.
 */
fun Function.placeJigsaw(
	pool: TemplatePoolArgument,
	target: String,
	maxDepth: Int,
	pos: Vec3? = null,
) = addLine(command("place", literal("jigsaw"), pool, literal(target), int(maxDepth), pos))

/**
 * Places the configured [structure] at the executing position or at [pos].
 *
 * [structure] is a worldgen structure ([ConfiguredStructureArgument]), not a saved template: [placeTemplate] takes those.
 *
 * ```
 * placeStructure(ConfiguredStructures.MINESHAFT, vec3(0, 64, 0)) // place structure minecraft:mineshaft 0 64 0
 * ```
 */
fun Function.placeStructure(structure: ConfiguredStructureArgument, pos: Vec3? = null) =
	addLine(command("place", literal("structure"), structure, pos))

/** Rotation applied to a placed template, written by name except [CLOCKWISE_180] which is written `180`. */
@Serializable(with = TemplateRotation.Companion.TemplateRotationSerializer::class)
enum class TemplateRotation : EnumArgument {
	NONE,
	CLOCKWISE_90,
	CLOCKWISE_180,
	COUNTERCLOCKWISE_90;

	override fun asString() = if (this == CLOCKWISE_180) "180" else name.lowercase()

	companion object {
		data object TemplateRotationSerializer : LowercaseSerializer<TemplateRotation>(entries, { asString() })
	}
}

/** Mirror applied to a placed template. */
@Serializable(with = TemplateMirror.Companion.TemplateMirrorSerializer::class)
enum class TemplateMirror : EnumArgument {
	NONE,
	FRONT_BACK,
	LEFT_RIGHT;

	companion object {
		data object TemplateMirrorSerializer : LowercaseSerializer<TemplateMirror>(entries)
	}
}

/**
 * Places the structure [template] with optional transformation parameters.
 *
 * ```
 * placeTemplate(Structures.Fossil.SKULL_1, vec3(0, 64, 0), TemplateRotation.CLOCKWISE_90, TemplateMirror.FRONT_BACK, 0.5f, 42)
 * // place template minecraft:fossil/skull_1 0 64 0 clockwise_90 front_back 0.5 42
 * placeTemplate(Structures.Fossil.SKULL_1, strict = true) // place template minecraft:fossil/skull_1 ~ ~ ~ none none 1 0 strict
 * ```
 *
 * @param integrity Fraction of blocks (0.0 to 1.0) that are actually placed; lower values create a ruined look.
 * @param seed Seed used to randomize which blocks are skipped when [integrity] is below 1.0.
 * @param strict When true, fails hard on invalid block states.
 */
fun Function.placeTemplate(
	template: StructureArgument,
	pos: Vec3? = null,
	rotation: TemplateRotation? = null,
	mirror: TemplateMirror? = null,
	integrity: Float? = null,
	seed: Int? = null,
	strict: Boolean = false,
): Command {
	/* The game reads each argument only after the previous one, so one missing before a given one is written with the game's default. */
	val hasSeed = seed != null || strict
	val hasIntegrity = integrity != null || hasSeed
	val hasMirror = mirror != null || hasIntegrity
	val hasRotation = rotation != null || hasMirror
	return addLine(
		command(
			"place",
			literal("template"),
			template,
			pos ?: vec3().takeIf { hasRotation },
			rotation ?: TemplateRotation.NONE.takeIf { hasRotation },
			mirror ?: TemplateMirror.NONE.takeIf { hasMirror },
			float(integrity ?: 1f.takeIf { hasIntegrity }),
			int(seed ?: 0.takeIf { hasSeed }),
			literal(if (strict) "strict" else null)
		)
	)
}
