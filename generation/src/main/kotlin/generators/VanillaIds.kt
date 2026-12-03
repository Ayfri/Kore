package generators

import GENERATED_PACKAGE
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeSpec
import generateFile
import getFromCacheOrDownloadTxt
import logGenerated
import url

private const val OBJECT_NAME = "GeneratedVanillaIds"

/** A string constant of a class file holds 65535 bytes at most, and the encoding is ASCII. */
private const val MAX_SIZE = 60_000

/** The registries read from `custom-generated/registries/<name>.txt`, by the name of their constant, and the folder of their tags. */
private val vanillaRegistries = mapOf<String, Pair<String, String?>>(
	"BLOCK" to ("block" to "block"),
	"ENTITY_TYPE" to ("entity_type" to "entity_type"),
	"ITEM" to ("item" to "item"),
	"MOB_EFFECT" to ("mob_effect" to null),
)

/**
 * Writes the ids of the blocks, items, entity types and mob effects of the game, and the tags of the first three, as
 * `GeneratedVanillaIds`, which `validation/utils/VanillaIds.kt` reads. Each constant is the paths of a registry without their
 * `minecraft:` namespace, separated by spaces, which is far smaller than an enum per registry:
 * ```
 * BLOCK = "acacia_button acacia_door ..."
 * BLOCK_TAG = "acacia_logs air ... mineable/axe ..."
 * ```
 */
suspend fun downloadVanillaIds() {
	val tags = getFromCacheOrDownloadTxt("tags.txt", url("custom-generated/lists/tags.txt")).lines().filter { it.endsWith(".json") }
	val sourceUrl = url("custom-generated/registries")
	val constants = linkedMapOf<String, String>()

	vanillaRegistries.toSortedMap().forEach { (constant, names) ->
		val (registry, tagFolder) = names
		val ids = getFromCacheOrDownloadTxt("$registry.txt", "$sourceUrl/$registry.txt").lines().filter(String::isNotBlank)
		constants[constant] = ids.map { it.removePrefix("minecraft:") }.sorted().joinToString(" ")

		if (tagFolder != null) {
			constants["${constant}_TAG"] = tags.filter { it.startsWith("$tagFolder/") }
				.map { it.removePrefix("$tagFolder/").removeSuffix(".json") }
				.sorted()
				.joinToString(" ")
		}
	}

	val ids = TypeSpec.objectBuilder(OBJECT_NAME).apply {
		addModifiers(KModifier.INTERNAL)

		constants.toSortedMap().forEach { (name, value) ->
			if (value.length > MAX_SIZE) error("The ids of `$name` take ${value.length} characters, a constant holds $MAX_SIZE at most")
			addProperty(PropertySpec.builder(name, String::class, KModifier.CONST).initializer("%S", value).build())
		}
	}

	val file = generateFile(OBJECT_NAME, sourceUrl, ids)
	logGenerated("object", "$GENERATED_PACKAGE.$OBJECT_NAME", "${constants.values.sumOf { it.length }} characters", file)
}
