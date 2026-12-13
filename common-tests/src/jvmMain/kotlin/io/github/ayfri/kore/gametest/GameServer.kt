package io.github.ayfri.kore.gametest

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.functions.load
import io.github.ayfri.kore.generated.MINECRAFT_VERSION
import io.github.ayfri.kore.gradle.internal.Rcon
import io.kotest.core.spec.style.scopes.FunSpecRootScope
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.ServerSocket
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.HexFormat
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.io.path.Path
import kotlin.io.path.absolutePathString
import kotlin.io.path.createDirectories
import kotlin.io.path.div
import kotlin.io.path.exists
import kotlin.io.path.writeBytes
import kotlin.io.path.writeText
import kotlinx.io.files.Path as KotlinxPath

/**
 * A vanilla server of [MINECRAFT_VERSION], started by the first call of a test JVM and driven over RCON.
 *
 * The game stays frozen, so a scenario only moves forward by the [ticks] it asks for and reads the same results on every run.
 * A [load] takes one tick, during which the tick functions of the packs run once.
 * The chunks from `-16 -16` to `15 15` are force-loaded: with no player online, they are the only ones that tick.
 *
 * ```kotlin
 * gameTest("adds scores") {
 *     load(dataPack("scores") { function("run") { ... } })
 *     command("function scores:run")
 *     score("#total", "scores") shouldBe 3
 * }
 * ```
 */
object GameServer {
	val enabled = System.getProperty("kore.gameTests").toBoolean()

	private const val HOST = "127.0.0.1"
	private const val PASSWORD = "kore"
	private const val READY_PACK = "kore_game_test"
	private const val TIMEOUT_MILLIS = 60_000L

	private val cache = Path(System.getProperty("kore.gameTests.cache") ?: "build/minecraft-server")
	private val directory = Path(System.getProperty("kore.gameTests.dir") ?: "build/game-tests")
	private val datapacks = directory / "world" / "datapacks"
	private val http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build()
	private val log = mutableListOf<String>()
	private val rconPort by lazy(::start)

	private var loadedPacks = listOf<String>()
	private var reloads = 0

	/** Sends [command] without its `/` and returns the server's answer, the error message included when it fails. */
	@Synchronized
	fun command(command: String) = Rcon.send(HOST, rconPort, PASSWORD, command, TIMEOUT_MILLIS.toInt())

	/**
	 * Replaces the packs of the previous call by [packs], reloads, and runs the one tick their load functions need, so
	 * their tick functions run once too. Throws with the server's errors when it refuses part of them.
	 *
	 * Only what `/reload` reads can be tested: worldgen, enchantments, variants and every other folder outside
	 * [reloadedFolders] are read when the world starts, so a pack holding one throws.
	 */
	@Synchronized
	fun load(vararg packs: DataPack) {
		check(rconPort > 0) // Starts the server before writing the packs, since starting it deletes the world.
		loadedPacks.forEach { (datapacks / it).toFile().deleteRecursively() }
		val token = ++reloads
		val ready = dataPack("${READY_PACK}_$token") { load { addLine("data modify storage $READY_PACK:state reload set value $token") } }
		val all = packs.toList() + ready
		all.forEach {
			it.path = KotlinxPath(datapacks.absolutePathString())
			it.generate()
		}
		loadedPacks = all.map { it.name }

		val worldOnly = packs.flatMap(::resourceFolders).toSet() - reloadedFolders
		require(worldOnly.isEmpty()) { "`/reload` doesn't read ${worldOnly.joinToString()}, which the game only loads when the world starts." }

		val logStart = synchronized(log) { log.size }
		command("reload")
		waitUntil({ "the reload" }) {
			if (logSince(logStart).any { "Failed to execute reload" in it }) throw AssertionError("The reload failed:\n${logSince(logStart).joinToString("\n")}")
			"file/${ready.name} (" in command("datapack list enabled")
		}
		ticks(1)
		check(command("data get storage $READY_PACK:state reload").endsWith(": $token")) { "The load functions didn't run." }

		val errors = logSince(logStart).filter { "/ERROR]" in it || "/WARN]" in it && ("Failed" in it || "Couldn't" in it) }
		if (errors.isNotEmpty()) throw AssertionError("The server refused part of the packs:\n${errors.joinToString("\n")}")
	}

	/** The resource folders `/reload` reads. */
	private val reloadedFolders = setOf(
		"advancement", "context_float_provider", "context_int_provider", "function", "item_modifier", "loot_table", "predicate", "recipe",
		"slot_source", "structure", "tags",
	)

	private fun logSince(start: Int) = synchronized(log) { log.drop(start) }

	private fun resourceFolders(pack: DataPack) =
		(datapacks / pack.name / "data").toFile().listFiles().orEmpty().flatMap { namespace -> namespace.listFiles().orEmpty().map { it.name } }

	/** Returns the score of [holder] in [objective], throwing when it has none. */
	fun score(holder: String, objective: String) = query("scoreboard players get $holder $objective", " has ").substringBefore(' ').toInt()

	/** Returns the SNBT at [path] in [storage], `"text"` for a string, `1.5d` for a double. Throws when nothing is there. */
	fun storage(storage: String, path: String) = query("data get storage $storage $path", "has the following contents: ")

	/**
	 * Runs exactly [count] game ticks. `tick step` rather than `tick sprint`, which unfreezes the game as soon as it is sent
	 * and lets the tick the server already planned run too.
	 */
	@Synchronized
	fun ticks(count: Int) {
		require(count > 0) { "The game can only move forward by at least one tick." }
		val target = gameTime() + count
		command("tick step $count")
		waitUntil({ "$count ticks" }) { gameTime() >= target }
	}

	private fun gameTime() = Regex("""\d+""").find(command("time query gametime"))?.value?.toLong() ?: error("No game time in the answer.")

	private fun query(command: String, marker: String): String {
		val answer = command(command)
		if (marker !in answer) throw AssertionError("`$command` answered: $answer")
		return answer.substringAfter(marker)
	}

	private fun waitUntil(what: () -> String, condition: () -> Boolean) {
		val deadline = System.currentTimeMillis() + TIMEOUT_MILLIS
		while (!condition()) {
			check(System.currentTimeMillis() < deadline) { "Timed out waiting for ${what()}." }
			Thread.sleep(5)
		}
	}

	private fun start(): Int {
		val jar = serverJar()
		(directory / "world").toFile().deleteRecursively()
		datapacks.createDirectories()

		val rconPort = freePort()
		(directory / "eula.txt").writeText("eula=true\n")
		(directory / "server.properties").writeText(
			listOf(
				"enable-rcon=true", "enable-status=false", "function-permission-level=4", "generate-structures=false",
				"level-type=minecraft\\:flat", "max-tick-time=-1", "online-mode=false", "rcon.password=$PASSWORD", "rcon.port=$rconPort",
				"server-ip=$HOST", "server-port=${freePort()}", "simulation-distance=2", "spawn-protection=0", "sync-chunk-writes=false",
				"view-distance=2",
			).joinToString("\n")
		)

		val java = ProcessHandle.current().info().command().orElse("java")
		val process = ProcessBuilder(java, "-Xmx2G", "-jar", jar.absolutePathString(), "--nogui")
			.directory(directory.toFile())
			.redirectErrorStream(true)
			.start()
		thread(isDaemon = true, name = "minecraft-server-log") {
			process.inputStream.bufferedReader().forEachLine { synchronized(log) { log += it } }
		}
		Runtime.getRuntime().addShutdownHook(thread(start = false) {
			runCatching { Rcon.send(HOST, rconPort, PASSWORD, "stop", 5_000) }
			if (!process.waitFor(30, TimeUnit.SECONDS)) process.destroyForcibly()
		})

		val deadline = System.currentTimeMillis() + 3 * TIMEOUT_MILLIS
		while (synchronized(log) { log.none { "RCON running on" in it } }) {
			if (!process.isAlive || System.currentTimeMillis() > deadline) {
				process.destroyForcibly()
				error("The server didn't start:\n${synchronized(log) { log.takeLast(30).joinToString("\n") }}")
			}
			Thread.sleep(50)
		}

		/** `tick step` runs at the tick rate: 200 ticks per second makes a step of 20 ticks take 0.1 s. */
		listOf("tick freeze", "tick rate 200", "forceload add -16 -16 15 15").forEach {
			Rcon.send(HOST, rconPort, PASSWORD, it, TIMEOUT_MILLIS.toInt())
		}
		return rconPort
	}

	private fun freePort() = ServerSocket(0).use { it.localPort }

	private fun json(uri: String) =
		Json.parseToJsonElement(http.send(HttpRequest.newBuilder(URI(uri)).build(), HttpResponse.BodyHandlers.ofString()).body()).jsonObject

	private fun JsonObject.string(key: String) = getValue(key).jsonPrimitive.content

	/** Downloads the server jar once into a cache shared by every module, checked against Mojang's SHA-1. */
	private fun serverJar(): Path {
		val jar = cache / "server-$MINECRAFT_VERSION.jar"
		if (jar.exists()) return jar

		val version = json("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json").getValue("versions").jsonArray
			.map { it.jsonObject }
			.firstOrNull { it.string("id") == MINECRAFT_VERSION }
			?: error("Minecraft $MINECRAFT_VERSION isn't in Mojang's version manifest.")
		val server = json(version.string("url")).getValue("downloads").jsonObject.getValue("server").jsonObject
		val bytes = http.send(HttpRequest.newBuilder(URI(server.string("url"))).build(), HttpResponse.BodyHandlers.ofByteArray()).body()
		check(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(bytes)) == server.string("sha1")) {
			"The downloaded Minecraft $MINECRAFT_VERSION server doesn't match Mojang's SHA-1."
		}

		cache.createDirectories()
		val partial = Files.createTempFile(cache, "server", ".jar").apply { writeBytes(bytes) }
		Files.move(partial, jar, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
		return jar
	}
}

/** Registers a test run on the [GameServer], skipped unless the build runs with `-Pkore.gameTests=true`. */
fun FunSpecRootScope.gameTest(name: String, test: suspend GameServer.() -> Unit) =
	test(name).config(enabled = GameServer.enabled) { GameServer.test() }
