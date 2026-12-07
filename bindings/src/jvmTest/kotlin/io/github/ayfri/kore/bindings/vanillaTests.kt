package io.github.ayfri.kore.bindings

import io.github.ayfri.kore.bindings.api.importDatapacks
import io.github.ayfri.kore.generated.MINECRAFT_VERSION
import io.kotest.core.spec.style.FunSpec

/** The `PixiGeko/Minecraft-default-data` branch archive of the targeted version, replaced on every Minecraft bump. */
const val vanillaDatapackName = "Minecraft-default-data-$MINECRAFT_VERSION.zip"

fun importingVanilla() = newTest("vanilla") {
    importDatapacks {
        configuration {
            debug = true
            outputPath(srcDir().toKotlinxIoPath())
        }

        val resourceUrl = Thread.currentThread().contextClassLoader
            .getResource(vanillaDatapackName) ?: error("Vanilla datapack resource not found")

        url(resourceUrl)
    }
}

class VanillaImportTests : FunSpec({
	test("importing vanilla") {
		importingVanilla()
	}
})
