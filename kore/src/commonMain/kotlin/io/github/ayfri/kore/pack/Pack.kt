package io.github.ayfri.kore.pack

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.arguments.chatcomponents.ChatComponents
import io.github.ayfri.kore.utils.KoreLogger.warn
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.descriptors.element
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.encoding.decodeStructure
import kotlinx.serialization.encoding.encodeStructure

/**
 * A `pack.mcmeta` section declaring the formats it supports, the [PackSection] or a [PackOverlayEntry].
 *
 * [minFormat] and [maxFormat] are the primary fields since Minecraft 1.21.9 (25w31a).
 */
sealed interface PackFormatRange {
	/** Whether this is a resource pack (`true`) or a data pack (`false`). Affects [supportsOldVersions] threshold. Not serialized. */
	var isResourcePack: Boolean
	var maxFormat: PackFormat
	var minFormat: PackFormat

	/** Returns `true` if [minFormat] is below the legacy threshold (data pack < 82, resource pack < 65). */
	fun supportsOldVersions() = minFormat < packFormat(if (isResourcePack) 65 else 82)
}

/** Warns about a decimal [PackFormatRange.minFormat] or [PackFormatRange.maxFormat], [location] naming the overlay. */
private fun PackFormatRange.warnDecimalFormats(location: String = "") {
	if (minFormat is PackFormatDecimal) warn("minFormat (${minFormat.asFormatString()})$location cannot be a decimal")
	if (maxFormat is PackFormatDecimal) warn("maxFormat (${maxFormat.asFormatString()})$location cannot be a decimal")
}

/**
 * Represents the `pack` section of a `pack.mcmeta` file.
 *
 * The legacy `pack_format` is written when the current format falls inside the declared range or when
 * [supportsOldVersions] is `true`, the legacy `supported_formats` only in the latter case.
 *
 * @see [Pack.mcmeta – Minecraft Wiki](https://minecraft.wiki/w/Pack.mcmeta)
 */
@Serializable(with = PackSection.Companion.PackSectionSerializer::class)
data class PackSection(
	var description: ChatComponents,
	override var minFormat: PackFormat,
	override var maxFormat: PackFormat,
	@Deprecated(
		"Set `minFormat` and `maxFormat` instead, Kore writes `pack_format` from them. Removed in the Kore releases for Minecraft 26.4 and later, 2.29 is the last version with it.",
		level = DeprecationLevel.ERROR,
	)
	var packFormat: PackFormat? = null,
	@Deprecated(
		"Set `minFormat` and `maxFormat` instead, Kore writes `supported_formats` from them. Removed in the Kore releases for Minecraft 26.4 and later, 2.29 is the last version with it.",
		level = DeprecationLevel.ERROR,
	)
	var supportedFormats: SupportedFormats? = null,
) : PackFormatRange {
	@Transient
	override var isResourcePack: Boolean = false

	init {
		if (minFormat.toComparable(isMax = false) > maxFormat.toComparable(isMax = true)) {
			warn("minFormat (${minFormat.asFormatString()}) is greater than maxFormat (${maxFormat.asFormatString()})")
		}
		warnDecimalFormats()
		@Suppress("DEPRECATION_ERROR")
		packFormat?.let {
			if (!it.overlaps(minFormat, maxFormat)) {
				warn("packFormat (${it.asFormatString()}) is outside the range [${minFormat.asFormatString()}, ${maxFormat.asFormatString()}]")
			}
			if (it !is PackFormatMajor) {
				warn("packFormat (${it.asFormatString()}) must be a plain integer, not a [major, minor] array or a decimal")
			}
		}
	}

	@Deprecated(
		"Set `minFormat` and `maxFormat` instead, Kore writes `supported_formats` from them. Removed in the Kore releases for Minecraft 26.4 and later, 2.29 is the last version with it.",
		level = DeprecationLevel.ERROR,
	)
	@Suppress("DEPRECATION_ERROR")
	fun supportedFormats(range: IntRange) {
		if (range.isEmpty()) {
			warn("supportedFormats range is empty")
		}
		supportedFormats = SupportedFormats(
			minInclusive = range.first,
			maxInclusive = range.last
		)
	}

	@Deprecated(
		"Set `minFormat` and `maxFormat` instead, Kore writes `supported_formats` from them. Removed in the Kore releases for Minecraft 26.4 and later, 2.29 is the last version with it.",
		level = DeprecationLevel.ERROR,
	)
	@Suppress("DEPRECATION_ERROR")
	fun supportedFormats(min: Int, max: Int? = null) {
		if (max != null && min > max) {
			warn("supportedFormats min ($min) is greater than max ($max)")
		}
		supportedFormats = if (max == null || min == max) {
			SupportedFormats(number = min)
		} else {
			SupportedFormats(minInclusive = min, maxInclusive = max)
		}
	}

	companion object {
		data object PackSectionSerializer : KSerializer<PackSection> {
			override val descriptor = buildClassSerialDescriptor("PackSection") {
				element<ChatComponents>("description")
				element<PackFormat>("min_format")
				element<PackFormat>("max_format")
				element<PackFormat>("pack_format", isOptional = true)
				element<SupportedFormats>("supported_formats", isOptional = true)
			}

			override fun deserialize(decoder: Decoder): PackSection = decoder.decodeStructure(descriptor) {
				var description: ChatComponents? = null
				var minFormat: PackFormat? = null
				var maxFormat: PackFormat? = null
				var packFormat: PackFormat? = null
				var supportedFormats: SupportedFormats? = null

				while (true) {
					when (val index = decodeElementIndex(descriptor)) {
						0 -> description = decodeSerializableElement(descriptor, 0, ChatComponents.serializer())
						1 -> minFormat = decodeSerializableElement(descriptor, 1, PackFormat.serializer())
						2 -> maxFormat = decodeSerializableElement(descriptor, 2, PackFormat.serializer())
						3 -> packFormat = decodeSerializableElement(descriptor, 3, PackFormat.serializer())
						4 -> supportedFormats = decodeSerializableElement(descriptor, 4, SupportedFormats.serializer())
						-1 -> break
						else -> throw kotlinx.serialization.SerializationException("Unknown index $index")
					}
				}

				@Suppress("DEPRECATION_ERROR")
				PackSection(
					description = description ?: throw kotlinx.serialization.SerializationException("description is missing"),
					minFormat = minFormat ?: throw kotlinx.serialization.SerializationException("min_format is missing"),
					maxFormat = maxFormat ?: throw kotlinx.serialization.SerializationException("max_format is missing"),
					packFormat = packFormat,
					supportedFormats = supportedFormats
				)
			}

			override fun serialize(encoder: Encoder, value: PackSection) = encoder.encodeStructure(descriptor) {
				encodeSerializableElement(descriptor, 0, ChatComponents.serializer(), value.description)
				encodeSerializableElement(descriptor, 1, PackFormat.serializer(), value.minFormat)
				encodeSerializableElement(descriptor, 2, PackFormat.serializer(), value.maxFormat)

				val supportsOld = value.supportsOldVersions()

				/* The default pack carries the current format, which a range set afterwards may not contain. */
				@Suppress("DEPRECATION_ERROR")
				val packFormat = value.packFormat?.takeIf { it.overlaps(value.minFormat, value.maxFormat) }
				if (supportsOld || packFormat != null) {
					encodeSerializableElement(descriptor, 3, PackFormat.serializer(), packFormat ?: value.minFormat.toMajorOnly())
				}

				@Suppress("DEPRECATION_ERROR")
				if (supportsOld) {
					val sf = value.supportedFormats ?: SupportedFormats(
						minInclusive = value.minFormat.major,
						maxInclusive = value.maxFormat.major
					)
					encodeSerializableElement(descriptor, 4, SupportedFormats.serializer(), sf)
				}
			}
		}
	}
}

/** Represents the `overlays` section of a `pack.mcmeta` file. Order of [entries] matters; first is applied first. */
@Serializable
data class PackOverlays(
	@Serializable(with = PackOverlayEntriesSerializer::class)
	var entries: List<PackOverlayEntry>,
)

/** Once an entry starts below the legacy threshold, the game requires `formats` in all of them, else it ignores the whole pack. */
internal data object PackOverlayEntriesSerializer : KSerializer<List<PackOverlayEntry>> {
	private val delegate = ListSerializer(PackOverlayEntry.Companion.PackOverlayEntrySerializer)

	override val descriptor get() = delegate.descriptor

	override fun deserialize(decoder: Decoder) = delegate.deserialize(decoder)

	override fun serialize(encoder: Encoder, value: List<PackOverlayEntry>) =
		ListSerializer(OverlayEntrySerializer(requiresFormats = value.any { it.supportsOldVersions() })).serialize(encoder, value)
}

/** Writes `formats` in an entry starting below the legacy threshold, and in any entry when [requiresFormats] is set. */
private class OverlayEntrySerializer(private val requiresFormats: Boolean) : KSerializer<PackOverlayEntry> {
	override val descriptor = buildClassSerialDescriptor("PackOverlayEntry") {
		element<String>("directory")
		element<PackFormat>("min_format")
		element<PackFormat>("max_format")
		element<SupportedFormats>("formats", isOptional = true)
	}

	override fun deserialize(decoder: Decoder): PackOverlayEntry = decoder.decodeStructure(descriptor) {
		var directory: String? = null
		var minFormat: PackFormat? = null
		var maxFormat: PackFormat? = null
		var formats: SupportedFormats? = null

		while (true) {
			when (val index = decodeElementIndex(descriptor)) {
				0 -> directory = decodeStringElement(descriptor, 0)
				1 -> minFormat = decodeSerializableElement(descriptor, 1, PackFormat.serializer())
				2 -> maxFormat = decodeSerializableElement(descriptor, 2, PackFormat.serializer())
				3 -> formats = decodeSerializableElement(descriptor, 3, SupportedFormats.serializer())
				-1 -> break
				else -> throw kotlinx.serialization.SerializationException("Unknown index $index")
			}
		}

		@Suppress("DEPRECATION_ERROR")
		PackOverlayEntry(
			directory = directory ?: throw kotlinx.serialization.SerializationException("directory is missing"),
			minFormat = minFormat ?: throw kotlinx.serialization.SerializationException("min_format is missing"),
			maxFormat = maxFormat ?: throw kotlinx.serialization.SerializationException("max_format is missing"),
			formats = formats
		)
	}

	override fun serialize(encoder: Encoder, value: PackOverlayEntry) = encoder.encodeStructure(descriptor) {
		encodeStringElement(descriptor, 0, value.directory)
		encodeSerializableElement(descriptor, 1, PackFormat.serializer(), value.minFormat)
		encodeSerializableElement(descriptor, 2, PackFormat.serializer(), value.maxFormat)

		@Suppress("DEPRECATION_ERROR")
		if (requiresFormats || value.supportsOldVersions()) {
			val formats = value.formats ?: SupportedFormats(
				minInclusive = value.minFormat.major,
				maxInclusive = value.maxFormat.major
			)
			encodeSerializableElement(descriptor, 3, SupportedFormats.serializer(), formats)
		}
	}
}

/**
 * Represents a single entry in the `overlays.entries` list of a `pack.mcmeta` file.
 *
 * The legacy [formats] field is only emitted when this entry, or another one of the same [PackOverlays], has
 * [supportsOldVersions] `true` (data pack < 82, resource pack < 65).
 */
@Serializable(with = PackOverlayEntry.Companion.PackOverlayEntrySerializer::class)
data class PackOverlayEntry(
	var directory: String,
	override var minFormat: PackFormat,
	override var maxFormat: PackFormat,
	@Deprecated(
		"Set `minFormat` and `maxFormat` instead, Kore writes `formats` from them. Removed in the Kore releases for Minecraft 26.4 and later, 2.29 is the last version with it.",
		level = DeprecationLevel.ERROR,
	)
	var formats: SupportedFormats? = null,
) : PackFormatRange {
	@Transient
	override var isResourcePack: Boolean = false

	init {
		warnDecimalFormats(" in overlay '$directory'")
	}

	/** Warns if this overlay's format range is outside [pack]'s declared range. */
	fun validateAgainst(pack: PackSection) {
		if (minFormat < pack.minFormat || maxFormat.toComparable(isMax = true) > pack.maxFormat.toComparable(isMax = true)) {
			warn("Overlay entry '$directory' range [${minFormat.asFormatString()}, ${maxFormat.asFormatString()}] is outside pack range [${pack.minFormat.asFormatString()}, ${pack.maxFormat.asFormatString()}]")
		}
	}

	companion object {
		/** Serializes an entry on its own, [PackOverlays] also writing `formats` when only another entry needs it. */
		data object PackOverlayEntrySerializer : KSerializer<PackOverlayEntry> by OverlayEntrySerializer(requiresFormats = false)
	}
}

/** Sets the pack of the datapack. */
fun DataPack.pack(block: PackSection.() -> Unit) = pack.run(block)

fun PackFormatRange.minFormat(major: Int) {
	minFormat = packFormat(major)
}

fun PackFormatRange.minFormat(major: Int, minor: Int) {
	minFormat = packFormat(major, minor)
}

/** Reads [value] in the `major.minor` notation of the wiki: `minFormat(94.1)` writes `[94, 1]`, the game rejecting decimals. */
fun PackFormatRange.minFormat(value: Double) {
	minFormat = packFormat(value).let { packFormat(it.major, it.minor) }
}

fun PackFormatRange.minFormat(format: PackFormat) {
	minFormat = format
}

fun PackFormatRange.maxFormat(major: Int) {
	maxFormat = packFormat(major)
}

fun PackFormatRange.maxFormat(major: Int, minor: Int) {
	maxFormat = packFormat(major, minor)
}

/** Reads [value] in the `major.minor` notation of the wiki: `maxFormat(94.1)` writes `[94, 1]`, the game rejecting decimals. */
fun PackFormatRange.maxFormat(value: Double) {
	maxFormat = packFormat(value).let { packFormat(it.major, it.minor) }
}

fun PackFormatRange.maxFormat(format: PackFormat) {
	maxFormat = format
}

/** DSL builder for [PackOverlays]. Use [entry] to add overlay entries. */
class PackOverlaysBuilder {
	val entries = mutableListOf<PackOverlayEntry>()

	/** Adds an overlay entry for the given [directory], configured via [block]. */
	fun entry(directory: String, block: PackOverlayEntry.() -> Unit) {
		val entry = PackOverlayEntry(directory, packFormat(0), packFormat(0))
		entry.block()
		entries += entry
	}

	/** Builds and returns the [PackOverlays] instance. */
	fun build() = PackOverlays(entries)
}

/** Sets the overlays of the datapack using a [PackOverlaysBuilder] DSL. */
fun DataPack.overlays(block: PackOverlaysBuilder.() -> Unit) {
	overlays = PackOverlaysBuilder().apply(block).build()
}
