package io.github.ayfri.kore.bindings

import io.github.ayfri.kore.assertions.assertsIs
import io.github.ayfri.kore.bindings.api.DatapackConfiguration
import io.github.ayfri.kore.bindings.api.DatapackImportDsl
import io.github.ayfri.kore.bindings.api.exploreDatapacks
import io.github.ayfri.kore.bindings.download.CurseForgeDownloader
import io.github.ayfri.kore.bindings.download.GitHubDownloader
import io.github.ayfri.kore.bindings.download.ModrinthDownloader
import io.github.ayfri.kore.bindings.download.encodeUrlComponent
import io.github.ayfri.kore.generated.CatVariants
import io.github.ayfri.kore.generated.JukeboxSongs
import io.github.ayfri.kore.generated.WolfVariants
import io.github.cdimascio.dotenv.dotenv
import io.kotest.core.spec.style.FunSpec

private val configuration = dotenv {
	ignoreIfMalformed = true
	ignoreIfMissing = true
	systemProperties = true
}

fun testParsingLogic() = newTest("parsing-logic") {
	val ghRef = GitHubDownloader.parseReference("user.repo:tag:asset.zip")
	ghRef.owner assertsIs "user"
	ghRef.repo assertsIs "repo"
	ghRef.tag assertsIs "tag"
	ghRef.assetName assertsIs "asset.zip"
	GitHubDownloader.releaseAssetUrl(
		"""{"assets":[{"name":"other.zip","browser_download_url":"https://x/other.zip"},{"name":"pack.zip","uploader":{"login":"u","id":1},"browser_download_url":"https://x/pack.zip"}]}""",
		"pack.zip",
	) assertsIs "https://x/pack.zip"
	GitHubDownloader.releaseAssetUrl("""{"assets":[]}""", "pack.zip") assertsIs null
	cacheFileName("https://cdn.example/a/Dungeons%20and%20Taverns%20v4.7.3.zip?ref=1") assertsIs "Dungeons and Taverns v4.7.3.zip"
	cacheFileName("https://evil.example/x/..%2F..%2Fescape.zip") assertsIs ".._.._escape.zip"
	cacheFileName("https://evil.example/x/..") assertsIs "_"
	GitHubDownloader.buildApiHeaders(null).isEmpty() assertsIs true
	GitHubDownloader.buildApiHeaders("token_123")["Authorization"] assertsIs "Bearer token_123"
	val ghRefDottedRepo = GitHubDownloader.parseReference("xiaodou8593.math3.1:3.1.1")
	ghRefDottedRepo.owner assertsIs "xiaodou8593"
	ghRefDottedRepo.repo assertsIs "math3.1"
	ghRefDottedRepo.tag assertsIs "3.1.1"
	val config = DatapackConfiguration().apply {
		body("{\"hello\":\"world\"}")
		header("Authorization", "Bearer token")
		headers(mapOf("Accept" to "application/json"))
	}
	config.requestBody assertsIs "{\"hello\":\"world\"}"
	config.requestHeaders["Accept"] assertsIs "application/json"

	val mrRef = ModrinthDownloader.parseReference("slug:version")
	mrRef.slug assertsIs "slug"
	mrRef.version assertsIs "version"

	val mrRefLatest = ModrinthDownloader.parseReference("slug")
	mrRefLatest.slug assertsIs "slug"
	mrRefLatest.version assertsIs null

	val cfRef = CurseForgeDownloader.parseReference("123:456")
	cfRef.projectIdentifier assertsIs "123"
	cfRef.fileId assertsIs "456"

	val cfRefLatest = CurseForgeDownloader.parseReference("123")
	cfRefLatest.projectIdentifier assertsIs "123"
	cfRefLatest.fileId assertsIs null

	val cfRefSlug = CurseForgeDownloader.parseReference("my-slug")
	cfRefSlug.projectIdentifier assertsIs "my-slug"

	val cfRefUrl = CurseForgeDownloader.parseReference("https://www.curseforge.com/minecraft/data-packs/my-slug")
	cfRefUrl.projectIdentifier assertsIs "my-slug"

	val modrinthVersions = """[
		{"id":"m1","version_number":"2.0","loaders":["fabric"],"files":[{"url":"https://x/mod.jar","primary":true}]},
		{"id":"d1","version_number":"1.9","loaders":["datapack"],"files":[{"url":"https://x/extra.zip","primary":false},{"url":"https://x/pack.zip","primary":true}]}
	]"""
	ModrinthDownloader.downloadUrl(modrinthVersions, "slug", null) assertsIs "https://x/pack.zip"
	ModrinthDownloader.downloadUrl(modrinthVersions, "slug", "2.0") assertsIs "https://x/mod.jar"
	ModrinthDownloader.downloadUrl(modrinthVersions, "slug", "d1") assertsIs "https://x/pack.zip"

	CurseForgeDownloader.projectId("""{"data":[{"id":1,"slug":"my-slug-extra"},{"id":2,"slug":"my-slug"}]}""", "my-slug") assertsIs "2"
	CurseForgeDownloader.downloadUrl(
		"""{"data":[{"id":10,"fileName":"old.zip","downloadUrl":"https://x/old.zip"},{"id":12,"fileName":"hidden.zip","downloadUrl":null},{"id":11,"fileName":"new.zip","downloadUrl":"https://x/new.zip"}]}""",
		singleFile = false,
	) assertsIs "https://x/new.zip"
	CurseForgeDownloader.downloadUrl("""{"data":{"id":5,"downloadUrl":"https://x/five.zip"}}""", singleFile = true) assertsIs "https://x/five.zip"
	encodeUrlComponent("my slug/é") assertsIs "my%20slug%2F%C3%A9"

	println("Parsing logic tests passed")
}

private fun runDownloadTest(
	displayName: String,
	downloadBlock: DatapackImportDsl.() -> Unit,
	afterBlock: (List<Datapack>) -> Unit = {},
) {
	println("Downloading $displayName...")
	try {
		val datapacks = exploreDatapacks {
			configuration { debug = true }
			downloadBlock()
		}
		(datapacks.isNotEmpty()) assertsIs true
		afterBlock(datapacks)
		println("$displayName download test passed")
	} catch (e: Exception) {
		println("$displayName download test skipped:")
		e.printStackTrace()
	}
}

fun testGitHubMinecraftDefaultData() = newTest("github-minecraft-default-data") {
	runDownloadTest("pixigeko.minecraft-default-data:${MINECRAFT_VERSION}", {
		github("pixigeko.minecraft-default-data:${MINECRAFT_VERSION}")
	}, { datapacks ->
		println("Explored datapacks: ${datapacks.size}")
		datapacks.forEach { pack ->
			println("  - ${pack.name}: ${pack.functions.size} functions, ${pack.resources.size} resource types")
			pack.resources.forEach { (type, resources) ->
				println("    - $type: ${resources.size} resources")
			}
		}

		val pack = datapacks[0]
		(pack.resources["cat_variant"]?.size == CatVariants.entries.size) assertsIs true
		(pack.resources["jukebox_song"]?.size == JukeboxSongs.entries.size) assertsIs true
		(pack.resources["wolf_variant"]?.size == WolfVariants.entries.size) assertsIs true
	})
}

fun testCurseForgeDownload() = newTest("mes-biomes-o-plenty-compat-download") {
	val apiKey = configuration["CURSEFORGE_API_KEY", ""]
	if (apiKey.isNullOrEmpty()) {
		println("Mes Biomes O' Plenty Compat download test skipped: No API key")
		return@newTest
	}
	System.setProperty("curseforge.api.key", apiKey)

	runDownloadTest("Mes Biomes O' Plenty Compat from CurseForge", {
		curseforge("mes-biomes-o-plenty-compat-pack")
	})
}

fun testModrinthDownload() = newTest("terralith-download") {
	runDownloadTest("Terralith from Modrinth", {
		modrinth("terralith")
	})
}

class DownloadTests : FunSpec({
	test("parsing logic") { testParsingLogic() }
	test("curseforge download") { testCurseForgeDownload() }
	test("github minecraft default data") { testGitHubMinecraftDefaultData() }
	test("modrinth download") { testModrinthDownload() }
})
