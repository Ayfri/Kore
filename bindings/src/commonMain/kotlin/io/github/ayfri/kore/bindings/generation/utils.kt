package io.github.ayfri.kore.bindings.generation

import io.github.ayfri.kore.bindings.generation.codegen.KtRef
import io.github.ayfri.kore.generated.DATAPACK_FOLDER_TO_ARGUMENT

/** Names of the Kotlin types generated for one datapack resource folder, and the Kore `*Argument` interface they implement. */
data class ResourceTypeInfo(
	val singularName: String,
	val pluralName: String,
	val argument: KtRef,
)

/** Gets the type names for the resource [folder] (`"loot_table"`, `"worldgen/biome"`), which must be a key of [DATAPACK_FOLDER_TO_ARGUMENT]. */
fun getResourceTypeInfo(folder: String): ResourceTypeInfo {
	val singularName = folder.substringAfterLast("/").pascalCase()
	val argument = DATAPACK_FOLDER_TO_ARGUMENT.getValue(folder)
	return ResourceTypeInfo(
		singularName = singularName,
		pluralName = singularName + if (folder.endsWith("s")) "" else "s",
		argument = KtRef(argument.substringBeforeLast("."), argument.substringAfterLast(".")),
	)
}
