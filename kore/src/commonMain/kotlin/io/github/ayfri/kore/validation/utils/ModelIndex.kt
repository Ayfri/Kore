package io.github.ayfri.kore.validation.utils

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.Generator
import io.github.ayfri.kore.features.tags.Tag
import io.github.ayfri.kore.validation.PackIndex
import io.github.ayfri.kore.validation.ResourceKinds
import io.github.ayfri.kore.validation.ValidatedAdvancement
import io.github.ayfri.kore.validation.ValidatedFunction
import io.github.ayfri.kore.validation.ValidatedFunctionTag
import io.github.ayfri.kore.validation.ValidatedResource
import io.github.ayfri.kore.validation.ValidatedTagEntry

/** The data folder of this resource, the type of the tag included for a tag. */
private val Generator.kind get() = if (this is Tag<*>) "tags/$type" else resourceFolder

/** The id of this resource in [pack], with `/` as the only path separator. */
private fun Generator.idIn(pack: DataPack) = "${namespace ?: pack.name}:$fileName".replace('\\', '/')

/** Reads the model of this pack, the typed functions and resources, into the source-neutral [PackIndex] the checks run on. */
internal fun DataPack.toPackIndex(isComplete: Boolean): PackIndex {
	val allFunctions = functions + generatedFunctions
	val files = generators.flatten()
	val definedIds = mutableMapOf<String, MutableSet<String>>()

	allFunctions.forEach { definedIds.getOrPut(ResourceKinds.FUNCTION, ::linkedSetOf) += it.asId() }
	files.forEach { definedIds.getOrPut(it.kind, ::linkedSetOf) += it.idIn(this) }

	return PackIndex(
		advancements = advancements.map { advancement ->
			val rewards = advancement.rewards
			ValidatedAdvancement(
				id = advancement.idIn(this),
				parent = advancement.parent?.asString(),
				rewardFunction = rewards?.function?.asId(),
				rewardLoot = rewards?.loot.orEmpty().map { it.asString() },
				rewardRecipes = rewards?.recipes.orEmpty().map { it.asString() },
			)
		},
		definedIds = definedIds,
		externalNamespaces = configuration.validation.externalNamespaces.toSet(),
		functions = allFunctions.map { ValidatedFunction(it.asId(), it.lines.toList(), it.suppressedChecks.toSet()) },
		functionTags = tags.filter { it.type == "function" }.map { tag ->
			ValidatedFunctionTag(tag.idIn(this), tag.values.map { ValidatedTagEntry(it.name, it.required != false) })
		},
		isComplete = isComplete,
		legacyIds = emptyMap(),
		overlayFunctions = emptyList(),
		overlayIds = emptyMap(),
		lazyPackMcMeta = lazy { runCatching { generatePackMCMetaFile() }.getOrNull() },
		/* A resource that can't be serialized is left out: writing the pack fails on it with its own message. */
		lazyResources = lazy {
			files.mapNotNull { runCatching { ValidatedResource(it.idIn(this), it.generateJsonElement(this), it.kind) }.getOrNull() }
		},
		unreadableResources = emptyList(),
	)
}
