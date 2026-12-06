package io.github.ayfri.kore

import io.github.ayfri.kore.annotations.FunctionsHolder
import io.github.ayfri.kore.arguments.chatcomponents.textComponent
import io.github.ayfri.kore.arguments.types.resources.FunctionArgument
import io.github.ayfri.kore.features.advancements.Advancement
import io.github.ayfri.kore.features.bannerpatterns.BannerPattern
import io.github.ayfri.kore.features.blocktransformers.BlockTransformerFile
import io.github.ayfri.kore.features.catsoundvariants.CatSoundVariant
import io.github.ayfri.kore.features.catvariants.CatVariant
import io.github.ayfri.kore.features.chattypes.ChatType
import io.github.ayfri.kore.features.chickensoundvariants.ChickenSoundVariant
import io.github.ayfri.kore.features.chickenvariants.ChickenVariant
import io.github.ayfri.kore.features.contextproviders.ContextFloatProviderFile
import io.github.ayfri.kore.features.contextproviders.ContextIntProviderFile
import io.github.ayfri.kore.features.cowsoundvariants.CowSoundVariant
import io.github.ayfri.kore.features.cowvariants.CowVariant
import io.github.ayfri.kore.features.damagetypes.DamageType
import io.github.ayfri.kore.features.decoratedpotpatterns.DecoratedPotPattern
import io.github.ayfri.kore.features.dialogs.Dialog
import io.github.ayfri.kore.features.enchantments.Enchantment
import io.github.ayfri.kore.features.enchantments.providers.EnchantmentProvider
import io.github.ayfri.kore.features.frogvariants.FrogVariant
import io.github.ayfri.kore.features.instruments.Instrument
import io.github.ayfri.kore.features.itemmodifiers.ItemModifier
import io.github.ayfri.kore.features.jukeboxsongs.JukeboxSong
import io.github.ayfri.kore.features.loottables.LootTable
import io.github.ayfri.kore.features.paintingvariant.PaintingVariant
import io.github.ayfri.kore.features.pigsoundvariants.PigSoundVariant
import io.github.ayfri.kore.features.pigvariants.PigVariant
import io.github.ayfri.kore.features.predicates.Predicate
import io.github.ayfri.kore.features.recipes.RecipeFile
import io.github.ayfri.kore.features.slotsources.SlotSourceFile
import io.github.ayfri.kore.features.sulfurcubearchetype.SulfurCubeArchetype
import io.github.ayfri.kore.features.tags.Tag
import io.github.ayfri.kore.features.testenvironments.TestEnvironmentFeature
import io.github.ayfri.kore.features.testinstances.TestInstanceFeature
import io.github.ayfri.kore.features.timelines.Timeline
import io.github.ayfri.kore.features.tradesets.TradeSet
import io.github.ayfri.kore.features.trialspawners.TrialSpawner
import io.github.ayfri.kore.features.trimmaterial.TrimMaterial
import io.github.ayfri.kore.features.trimpattern.TrimPattern
import io.github.ayfri.kore.features.villagertrades.VillagerTrade
import io.github.ayfri.kore.features.wolfsoundvariants.WolfSoundVariant
import io.github.ayfri.kore.features.wolfvariants.WolfVariant
import io.github.ayfri.kore.features.worldclock.WorldClock
import io.github.ayfri.kore.features.worldgen.biome.Biome
import io.github.ayfri.kore.features.worldgen.carver.Carver
import io.github.ayfri.kore.features.worldgen.configuredfeature.ConfiguredFeature
import io.github.ayfri.kore.features.worldgen.configuredfeature.blockstateprovider.BlockStateProviderFile
import io.github.ayfri.kore.features.worldgen.densityfunction.DensityFunction
import io.github.ayfri.kore.features.worldgen.dimension.Dimension
import io.github.ayfri.kore.features.worldgen.dimensiontype.DimensionType
import io.github.ayfri.kore.features.worldgen.flatlevelgeneratorpreset.FlatLevelGeneratorPreset
import io.github.ayfri.kore.features.worldgen.multinoisebiomesourceparameterlist.MultiNoiseBiomeSourceParameterList
import io.github.ayfri.kore.features.worldgen.noise.Noise
import io.github.ayfri.kore.features.worldgen.noisesettings.NoiseSettings
import io.github.ayfri.kore.features.worldgen.noisesettings.rules.MaterialRuleFile
import io.github.ayfri.kore.features.worldgen.noisesettings.rules.conditions.MaterialConditionFile
import io.github.ayfri.kore.features.worldgen.placedfeature.PlacedFeature
import io.github.ayfri.kore.features.worldgen.processorlist.ProcessorList
import io.github.ayfri.kore.features.worldgen.structures.Structure
import io.github.ayfri.kore.features.worldgen.structureset.StructureSet
import io.github.ayfri.kore.features.worldgen.templatepool.TemplatePool
import io.github.ayfri.kore.features.worldgen.worldpreset.WorldPreset
import io.github.ayfri.kore.features.zombienautilusvariants.ZombieNautilusVariant
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.generated.DEFAULT_PACK_FORMAT
import io.github.ayfri.kore.generation.DataPackGenerationOptions
import io.github.ayfri.kore.generation.DataPackGenerator
import io.github.ayfri.kore.generation.DataPackJarGenerationOptions
import io.github.ayfri.kore.generation.DatapackGenerationMode
import io.github.ayfri.kore.generation.platform.runSuspendBlocking
import io.github.ayfri.kore.optimization.runOptimizationPasses
import io.github.ayfri.kore.optimization.utils.namespacedIdToken
import io.github.ayfri.kore.pack.*
import io.github.ayfri.kore.serializers.DataPackJson
import io.github.ayfri.kore.serializers.JsonNamingSnakeCaseStrategy
import io.github.ayfri.kore.utils.*
import io.github.ayfri.kore.utils.KoreLogger.warn
import io.github.ayfri.kore.validation.runValidation
import kotlinx.io.files.Path
import kotlinx.serialization.json.Json

/**
* Represents a datapack being built in memory. A [DataPack] collects
* features such as functions, tags, recipes and worldgen resources and
* can generate them on disk or package them into archives.
*
 * Docs: https://kore.ayfri.com/docs/guides/creating-a-datapack
*
* @param name the datapack identifier used as default namespace
*/
@FunctionsHolder
class DataPack(val name: String) {
	val generators = mutableListOf<MutableList<out Generator>>()

	val functions = mutableListOf<Function>()
	val generatedFunctions = mutableListOf<Function>()

	val advancements = registerGenerator<Advancement>()
	val bannerPatterns = registerGenerator<BannerPattern>()
	val biomes = registerGenerator<Biome>()
	val blockStateProviders = registerGenerator<BlockStateProviderFile>()
	val blockTransformers = registerGenerator<BlockTransformerFile>()
	val carvers = registerGenerator<Carver>()
	val catSoundVariants = registerGenerator<CatSoundVariant>()
	val catVariants = registerGenerator<CatVariant>()
	val chatTypes = registerGenerator<ChatType>()
	val chickenSoundVariants = registerGenerator<ChickenSoundVariant>()
	val chickenVariants = registerGenerator<ChickenVariant>()
	val configuredFeatures = registerGenerator<ConfiguredFeature>()
	val contextFloatProviders = registerGenerator<ContextFloatProviderFile>()
	val contextIntProviders = registerGenerator<ContextIntProviderFile>()
	val cowSoundVariants = registerGenerator<CowSoundVariant>()
	val cowVariants = registerGenerator<CowVariant>()
	/** The resources added with [addGenerator], of types Kore has no builder for. */
	val customGenerators = registerGenerator<Generator>()
	val damageTypes = registerGenerator<DamageType>()
	val decoratedPotPatterns = registerGenerator<DecoratedPotPattern>()
	val densityFunctions = registerGenerator<DensityFunction>()
	val dialogs = registerGenerator<Dialog>()
	val dimensions = registerGenerator<Dimension>()
	val dimensionTypes = registerGenerator<DimensionType>()
	val enchantments = registerGenerator<Enchantment>()
	val enchantmentProviders = registerGenerator<EnchantmentProvider>()
	val flatLevelGeneratorPresets = registerGenerator<FlatLevelGeneratorPreset>()
	val frogVariants = registerGenerator<FrogVariant>()
	val instruments = registerGenerator<Instrument>()
	val itemModifiers = registerGenerator<ItemModifier>()
	val jukeboxSongs = registerGenerator<JukeboxSong>()
	val lootTables = registerGenerator<LootTable>()
	val materialConditions = registerGenerator<MaterialConditionFile>()
	val materialRules = registerGenerator<MaterialRuleFile>()
	val multiNoiseBiomeSourceParameterLists = registerGenerator<MultiNoiseBiomeSourceParameterList>()
	val noises = registerGenerator<Noise>()
	val noiseSettings = registerGenerator<NoiseSettings>()
	val paintingVariants = registerGenerator<PaintingVariant>()
	val pigSoundVariants = registerGenerator<PigSoundVariant>()
	val pigVariants = registerGenerator<PigVariant>()
	val placedFeatures = registerGenerator<PlacedFeature>()
	val predicates = registerGenerator<Predicate>()
	val processorLists = registerGenerator<ProcessorList>()
	val recipes = registerGenerator<RecipeFile>()
	val slotSources = registerGenerator<SlotSourceFile>()
	val structures = registerGenerator<Structure>()
	val structureSets = registerGenerator<StructureSet>()
	val sulfurCubeArchetypes = registerGenerator<SulfurCubeArchetype>()
	val tags = registerGenerator<Tag<*>>()
	val templatePools = registerGenerator<TemplatePool>()
	val testEnvironments = registerGenerator<TestEnvironmentFeature>()
	val testInstances = registerGenerator<TestInstanceFeature>()
	val timelines = registerGenerator<Timeline>()
	val tradeSets = registerGenerator<TradeSet>()
	val trialSpawners = registerGenerator<TrialSpawner>()
	val trimMaterials = registerGenerator<TrimMaterial>()
	val trimPatterns = registerGenerator<TrimPattern>()
	val villagerTrades = registerGenerator<VillagerTrade>()
	val wolfSoundVariants = registerGenerator<WolfSoundVariant>()
	val wolfVariants = registerGenerator<WolfVariant>()
	val worldClocks = registerGenerator<WorldClock>()
	val worldPresets = registerGenerator<WorldPreset>()
	val zombieNautilusVariants = registerGenerator<ZombieNautilusVariant>()

	var configuration = Configuration()
	var features: Features? = null
	var filter: Filter? = null
	var overlays: PackOverlays? = null
	var generated = false
		internal set
	var iconPath: Path? = null
	/**
	 * Overrides the output folder/archive base name, independently of [name] (which stays the default
	 * namespace for functions and generators). Set this when the folder name is dictated by an external
	 * toolchain, e.g. Fabric Loom's datagen expects a fixed `generated` output directory while the resources
	 * inside should use the mod ID as namespace.
	 */
	var folderName: String? = null
	var path = Path("out")
	@Suppress("DEPRECATION_ERROR")
	val pack = PackSection(
		description = textComponent("Generated by Kore"),
		minFormat = DEFAULT_PACK_FORMAT,
		maxFormat = DEFAULT_PACK_FORMAT,
		packFormat = DEFAULT_PACK_FORMAT.toMajorOnly(),
	)

	internal val cleanPath get() = path.let {
		if (!it.exists()) it.makeDirectories()
		it.absolute()
	}

	private val states = mutableMapOf<DataPackStateKey<*>, Any>()

	/** Lookups for [addGeneratedFunction], keyed on the body snapshot taken at registration, re-checked on each hit since `lines` stays mutable. */
	private val generatedFunctionsByBody = HashMap<List<String>, Function>()
	private val generatedFunctionsByPath = HashMap<String, Function>()

	private fun <T : Generator> registerGenerator() = mutableListOf<T>().also { generators += it }

	/**
	 * Returns the state stored under [key] on this pack, creating it with [default] on first access. Modules keep their
	 * per-pack bookkeeping here so it lives and dies with the pack, instead of in global maps.
	 */
	@Suppress("UNCHECKED_CAST")
	fun <T : Any> state(key: DataPackStateKey<T>, default: () -> T) = states.getOrPut(key, default) as T

	/** Returns the state stored under [key] on this pack, or `null` when nothing created it yet. */
	@Suppress("UNCHECKED_CAST")
	fun <T : Any> stateOrNull(key: DataPackStateKey<T>) = states[key] as T?

	/**
	 * Adds [generator] to the files of the pack, for a resource type Kore has no builder for. It is written to
	 * `data/<namespace>/<resourceFolder>/<fileName>.json` and checked against the other files like any resource.
	 *
	 * ```
	 * @Serializable
	 * data class MyResource(@Transient override var fileName: String = "", val power: Int) : Generator("my_resource") {
	 *     override fun generateJson(dataPack: DataPack) = dataPack.jsonEncoder.encodeToString(serializer(), this)
	 * }
	 *
	 * addGenerator(MyResource("strong", 5)) // data/<pack>/my_resource/strong.json
	 * ```
	 *
	 * Prefer it over [rawResource][io.github.ayfri.kore.features.rawResource]: a typed class is checked by the compiler.
	 */
	fun <T : Generator> addGenerator(generator: T) = generator.also { customGenerators += it }

	/**
	* Adds a user-defined function to the datapack.
	* Returns the same function as a [FunctionArgument] for convenience.
	*/
	fun addFunction(function: Function): FunctionArgument {
		functions += function
		return function
	}

	/**
	* Adds or reuses a generated function. Two generated functions with the
	* exact same body will be merged and the first instance will be returned.
	* Throws when another generated function already uses the same path with a different body.
	*/
	fun addGeneratedFunction(function: Function): FunctionArgument {
		generatedFunctionsByBody[function.lines]?.takeIf { it.lines == function.lines }?.let {
			it.suppressedChecks += function.suppressedChecks
			return it
		}

		val path = function.getFinalPath()
		generatedFunctionsByPath[path]?.let { existing ->
			check(existing.lines == function.lines) {
				"Generated function '${function.asId()}' already exists with a different body, give one of them another name."
			}
			existing.suppressedChecks += function.suppressedChecks
			return existing
		}

		generatedFunctionsByPath[path] = function
		generatedFunctionsByBody[function.lines.toList()] = function
		generatedFunctions += function
		return function
	}

	/** Generates the `pack.mcmeta` file. */
	fun generatePackMCMetaFile() = jsonEncoder.encodeToString(PackMCMeta(pack, overlays, features, filter))

	/** Checks if the datapack is compatible with the other pack by comparing pack format ranges. */
	fun isCompatibleWith(otherPack: PackMCMeta): Boolean {
		if (pack.isCompatibleWith(otherPack.pack)) return true

		val packFormatPrint = "Format range: current: ${pack.formatRangeString()} other: ${otherPack.pack.formatRangeString()}."
		warn("The pack format range of the other pack is different from the current one. This may cause issues.")
		warn(packFormatPrint)
		return false
	}

	/**
	 * Generates the datapack as raw files.
	 *
	 * Synchronous: only supported where a real synchronous filesystem exists (JVM, Node.js). On the browser,
	 * use [generateZipBytes] instead.
	 */
	fun generate(init: DataPackGenerationOptions.() -> Unit = {}) {
		val options = DataPackGenerationOptions().apply(init)
		runSuspendBlocking { DataPackGenerator(this, options).generate() }
	}

	/**
	 * Generates the datapack as a jar file, must be used as a mod.
	 *
	 * Synchronous: only supported where a real synchronous filesystem exists (JVM, Node.js).
	 */
	fun generateJar(init: DataPackJarGenerationOptions.() -> Unit = {}) {
		val options = DataPackJarGenerationOptions(this).apply(init)
		runSuspendBlocking { DataPackGenerator(this, options, DatapackGenerationMode.JAR).generate() }
	}

	/**
	 * Generates the datapack as a zip file for easy distribution and faster loading.
	 *
	 * Synchronous: only supported where a real synchronous filesystem exists (JVM, Node.js). On the browser,
	 * use [generateZipBytes] instead.
	 */
	fun generateZip(init: DataPackGenerationOptions.() -> Unit = {}) {
		val options = DataPackGenerationOptions().apply(init)
		runSuspendBlocking { DataPackGenerator(this, options, DatapackGenerationMode.ZIP).generate() }
	}

	/**
	 * Generates the datapack as a zip file and returns its bytes, without requiring a real filesystem. Works on
	 * every target, including the browser (staged through OPFS behind the scenes).
	 */
	suspend fun generateZipBytes(init: DataPackGenerationOptions.() -> Unit = {}): ByteArray {
		val options = DataPackGenerationOptions().apply(init)
		return DataPackGenerator(this, options, DatapackGenerationMode.ZIP).generate()
			?: error("Generating the datapack as a zip unexpectedly produced no bytes.")
	}

	private var jsonEncoderCacheKey: Pair<Boolean, String>? = null
	private lateinit var jsonEncoderCacheValue: DataPackJson

	val jsonEncoder: DataPackJson
		get() {
			val key = configuration.prettyPrint to configuration.prettyPrintIndent
			if (jsonEncoderCacheKey != key) {
				jsonEncoderCacheKey = key
				jsonEncoderCacheValue = DataPackJson(Json(jsonFormat) {
					prettyPrint = configuration.prettyPrint
					if (prettyPrint) prettyPrintIndent = configuration.prettyPrintIndent
				})
			}
			return jsonEncoderCacheValue
		}

	companion object {
		/** The default folder where the generated functions are stored, can be changed with [Configuration.generatedFunctionsFolder]. */
		const val DEFAULT_GENERATED_FUNCTIONS_FOLDER = "generated_scopes"

		/** The JSON settings of every data pack file, [jsonEncoder] adds the pack's pretty printing and the canonical number text on top. */
		val jsonFormat = Json {
			encodeDefaults = true
			explicitNulls = false
			ignoreUnknownKeys = true
			namingStrategy = JsonNamingSnakeCaseStrategy
			useAlternativeNames = false
		}
	}
}

/**
 * Typed key for [DataPack.state], compared by identity: declare each one once, as a top-level `val`.
 *
 * ```kotlin
 * private val initializedTimers = DataPackStateKey<MutableSet<String>>("oop.timers")
 * if (state(initializedTimers) { mutableSetOf() }.add(timer.name)) load("init") { ... }
 * ```
 */
class DataPackStateKey<T : Any>(val name: String) {
	override fun toString() = "DataPackStateKey($name)"
}

/** Creates a new [DataPack] and applies the provided configuration block. */
fun dataPack(name: String, block: DataPack.() -> Unit) = DataPack(name).apply(block)

/** Applies the given block to the datapack configuration, on top of what an earlier call set. */
fun DataPack.configuration(block: Configuration.() -> Unit) {
	configuration.block()
}

/** Sets the icon path of the pack displayed in-game. */
fun DataPack.iconPath(path: String) {
	iconPath = Path(path)
}

/** Sets the icon path of the pack displayed in-game. */
fun DataPack.iconPath(path: Path) {
	iconPath = path
}

/** Sets the output path of the pack. */
fun DataPack.path(path: String) {
	this.path = Path(path)
}

/** Sets the output path of the pack. */
fun DataPack.path(path: Path) {
	this.path = path
}

/**
 * Sets the output folder/archive base name, independently of [DataPack.name].
 *
 * Docs: https://kore.ayfri.com/docs/guides/creating-a-datapack
 */
fun DataPack.folderName(folderName: String) {
	this.folderName = folderName
}

/**
 * Exports the whole datapack as an in-memory map of relative path (`data/...` or `pack.mcmeta`) to file content,
 * after running the enabled optimization passes and validating the pack like [generate] does.
 *
 * @throws io.github.ayfri.kore.validation.PackValidationException when a check reports an error
 *
 * This is the platform-neutral distribution path (works on JS): it never touches the filesystem, so the host
 * is free to write the returned entries however it wants. For on-disk/archive generation on the JVM, use
 * [generate]/[generateZip]/[generateJar] instead.
 */
fun DataPack.exportAsStrings(): Map<String, String> {
	runOptimizationPasses()
	return packFiles().also { runValidation(it) }.files
}

/**
 * Every file of the pack, and the checks each one suppresses.
 *
 * @property files the pack-relative path (`pack.mcmeta`, `data/...`) to the content, the `pack.mcmeta` first
 * @property suppressed the ids of the checks silenced by `suppress(...)`, by path, the union of what the resources writing one path name
 */
internal data class PackFiles(val files: Map<String, String>, val suppressed: Map<String, Set<String>>)

/** Every file of the pack. Two resources claiming one path must have the same content, else it throws instead of silently keeping one of them. */
internal fun DataPack.packFiles(): PackFiles {
	val files = linkedMapOf("pack.mcmeta" to generatePackMCMetaFile())
	val suppressed = mutableMapOf<String, Set<String>>()

	fun add(path: String, content: String, suppressedChecks: Set<String>) {
		check(files.getOrPut(path) { content } == content) {
			"Two resources of datapack '$name' write '$path' with different contents, rename one of them."
		}
		if (suppressedChecks.isNotEmpty()) suppressed[path] = suppressed[path].orEmpty() + suppressedChecks
	}

	val callers = if (configuration.generateCommentOfGeneratedFunctionCall) functionCallers() else emptyMap()
	functions.forEach { add(it.getFinalPath().replace('\\', '/'), it.fileContent(), it.suppressedChecks) }
	generatedFunctions.forEach {
		val header = callers[it.asId()]?.joinToString("") { caller -> "# Called by $caller\n" }.orEmpty()
		add(it.getFinalPath().replace('\\', '/'), header + it.fileContent(), it.suppressedChecks)
	}
	generators.flatten().forEach {
		val path = it.getPathFromDataDir(Path("data"), it.namespace ?: name).asInvariantPathSeparator
		add(path, it.generateJsonWithLoadConditions(this), it.suppressedChecks)
	}

	return PackFiles(files, suppressed)
}

private val functionReference = Regex("""\bfunction (${namespacedIdToken.pattern})""")

/** Maps each function id to the ids of the functions calling it, in pack order. */
private fun DataPack.functionCallers() = buildMap<String, MutableSet<String>> {
	(functions + generatedFunctions).forEach { caller ->
		caller.lines.forEach { line ->
			functionReference.findAll(line).forEach { getOrPut(it.groupValues[1]) { linkedSetOf() } += caller.asId() }
		}
	}
}
