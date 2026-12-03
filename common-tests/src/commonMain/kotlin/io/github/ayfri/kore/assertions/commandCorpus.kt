package io.github.ayfri.kore.assertions

/** Appends [command] to the commands of the folder named by `KORE_TEST_CORPUS`, one per line. Only the JVM writes it. */
internal expect fun recordCommand(command: String)

/** Appends the resource written at [path] (`data/...`) to the resources of the folder named by `KORE_TEST_CORPUS`. Only the JVM writes it. */
internal expect fun recordResource(path: String, json: String)
