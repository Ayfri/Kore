package io.github.ayfri.kore.bindings

import io.github.ayfri.kore.bindings.api.importDatapacks
import io.kotest.core.spec.style.FunSpec

fun dungeonsAndTavernsTests() = newTest("dungeonsAndTaverns") {
    importDatapacks {
        configuration {
			outputPath(srcDir().toKotlinxIoPath())
		}

        url("https://cdn.modrinth.com/data/tpehi7ww/versions/oEMI4EMf/Dungeons%20and%20Taverns%20v6.2.0.zip")
    }
}

class DungeonsAndTavernsTests : FunSpec({
	test("dungeons and taverns") {
		dungeonsAndTavernsTests()
	}
})
