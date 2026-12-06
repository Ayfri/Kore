package io.github.ayfri.kore.bindings

import io.github.ayfri.kore.generated.DATAPACK_FOLDER_TO_ARGUMENT

/** Checks that a datapack folder has a Kore `*Argument` interface, so no code is generated for an unsupported resource type. */
fun isValidResourceType(resourceType: String) = resourceType in DATAPACK_FOLDER_TO_ARGUMENT
