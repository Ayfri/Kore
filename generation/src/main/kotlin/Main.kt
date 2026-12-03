import generators.*
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Paths
import java.util.*
import kotlin.io.path.absolute

const val HEADER = """// Automatically generated - do not modify!"""
const val MAIN_GITHUB_URL = "https://raw.githubusercontent.com/PixiGeko/Minecraft-generated-data"
const val CODE_FOLDER = "src/commonMain/kotlin"
const val CODE_PACKAGE = "io.github.ayfri.kore"
const val GENERATED_FOLDER = "$CODE_FOLDER/io/github/ayfri/kore/generated"
const val GENERATED_PACKAGE = "$CODE_PACKAGE.generated"

val rootDir: File = Paths.get(".").absolute().normalize().let {
	if (it.endsWith("generation")) it.parent
	else it
}.toFile()

val libDir = File(rootDir, "kore")
val cacheDir = File(rootDir, "generation/build/cache")

val properties = Properties().apply { load(File(rootDir, "gradle.properties").inputStream()) }
val minecraftVersion: String = properties.getProperty("minecraft.version")

val client = HttpClient(CIO) {
	install(ContentNegotiation) {
		json(Json {
			ignoreUnknownKeys = true
			coerceInputValues = true
		}, ContentType.Any)
	}
}

/** Resolves a `PixiGeko/Minecraft-generated-data` path for the current [minecraftVersion]. */
fun url(path: String) = "$MAIN_GITHUB_URL/$minecraftVersion/$path"

fun clearGeneratedPackage() {
	println("Clearing generated packages")
	val generatedDir = File(libDir, GENERATED_FOLDER)
	if (generatedDir.exists()) generatedDir.deleteRecursively()
	generatedDir.mkdirs()
}

/** Entry point for `:generation:run`. Regenerates `kore/src/commonMain/kotlin/io/github/ayfri/kore/generated`; pass `--reload-cache` after a version bump. */
suspend fun main(args: Array<String>) {
	if ("--reload-cache" in args) clearCache()
	clearGeneratedPackage()

	println("Generating assets for Minecraft version $minecraftVersion")

	downloadCommandTree()
	downloadDataPacks()
	downloadDefaultDatapackVersion()
	downloadGamerules()
	downloadItemComponentTypes()
	downloadVanillaIds()
	val allGenerators = launchAllSimpleGenerators()
	generateDatapackFolderRegistry(allGenerators)
	val tagArguments = launchArgumentTypeGenerators()
	generateTagArgumentFactories(tagArguments)
	writeMinecraftVersion()
}
