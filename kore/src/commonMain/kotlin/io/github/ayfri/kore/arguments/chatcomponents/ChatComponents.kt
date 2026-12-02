package io.github.ayfri.kore.arguments.chatcomponents

import io.github.ayfri.kore.arguments.Argument
import io.github.ayfri.kore.arguments.types.literals.literal
import io.github.ayfri.kore.serializers.NbtAsJsonSerializer
import io.github.ayfri.kore.serializers.nbtDecoder
import io.github.ayfri.kore.serializers.nbtEncoder
import io.github.ayfri.kore.utils.decodeFromNbtTag
import io.github.ayfri.kore.utils.jsonSerializer
import io.github.ayfri.kore.utils.toSnbt
import kotlinx.serialization.*
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.encoding.encodeCollection
import kotlinx.serialization.json.*
import net.benwoodworth.knbt.*

@Serializable(with = ChatComponents.Companion.ChatComponentsSerializer::class)
data class ChatComponents(
	val list: MutableList<ChatComponent> = mutableListOf(),
	var onlySimpleComponents: Boolean = false,
) : Iterable<ChatComponent>, Argument {
	constructor(vararg components: ChatComponent) : this(components.toMutableList())

	val containsOnlySimpleComponents get() = list.all { it is SimpleComponent }

	init {
		if (onlySimpleComponents) requireSimpleComponents()
	}

	/** Returns new [ChatComponents] with [textComponent] appended, leaving this one untouched so a shared prefix can be reused. */
	operator fun plus(textComponent: ChatComponent): ChatComponents {
		if (onlySimpleComponents) throw ONLY_SIMPLE_COMPONENTS_EXCEPTION
		return copy(list = (list + textComponent).toMutableList())
	}

	/** Returns new [ChatComponents] with the components of [chatComponents] appended, leaving both untouched. */
	operator fun plus(chatComponents: ChatComponents): ChatComponents {
		if (onlySimpleComponents) throw ONLY_SIMPLE_COMPONENTS_EXCEPTION
		return copy(list = (list + chatComponents.list).toMutableList())
	}

	override fun iterator() = list.iterator()

	fun requireSimpleComponents() {
		if (!containsOnlySimpleComponents) throw ONLY_SIMPLE_COMPONENTS_EXCEPTION
	}

	fun toJsonString(json: Json = Json) = json.encodeToString(NbtAsJsonSerializer, toNbtTag())
	fun toJsonListString(json: Json = Json) = json.encodeToString(NbtAsJsonSerializer, toNbtList())

	/** Each component as one element, the shape of a list of lines like `lore`. A single text uses [toNbtTag] instead. */
	fun toNbtList(): NbtTag = if (list.all { it.containsOnlyText() }) NbtList(list.map { NbtString(it.text) })
	else NbtList(list.map { it.toNbtTag() })

	fun toNbtTag(): NbtTag = when (list.size) {
		0 -> NbtString("")
		1 -> list[0].toNbt()
		else -> rooted().toNbtList()
	}

	/**
	 * The game reads `[a, b]` as `a` with `b` in its `extra`, so `b` inherits the style of `a`. An empty root first keeps
	 * every component styled on its own: `text("a", RED) + text("b")` gives `["", {text:"a",color:"red"}, "b"]`.
	 */
	internal fun rooted() = if (list.size > 1 && !list[0].containsOnlyText()) copy(list = (listOf(text()) + list).toMutableList()) else this

	/**
	 * Collapses these components into a single [ChatComponent]: a copy of the first is the root, the rest are appended to its
	 * `extra` siblings. The components themselves are left untouched.
	 */
	fun toComponent(): ChatComponent = when (list.size) {
		0 -> text()
		1 -> list[0]
		else -> list[0].shallowCopy().apply {
			extra = ChatComponents((extra?.list.orEmpty() + list.drop(1)).toMutableList())
		}
	}

	override fun asString() = toNbtTag().toSnbt()

	fun asJsonArg() = literal(toJsonString())

	fun asSnbtArg() = literal(asString())

	companion object {
		val ONLY_SIMPLE_COMPONENTS_EXCEPTION =
			IllegalArgumentException("This ChatComponent should only contain simple components.")

		/* Encodes a list of components as a serialized collection, each via [ChatComponentSerializer]. */
		private fun Encoder.encodeComponents(descriptor: SerialDescriptor, components: List<ChatComponent>) =
			encodeCollection(descriptor, components.size) {
				components.forEachIndexed { i, component ->
					encodeSerializableElement(descriptor, i, ChatComponentSerializer, component)
				}
			}

		/* Per-type serializers, keyed by the `type` discriminator Minecraft uses. */
		private fun serializerForType(type: String): KSerializer<out ChatComponent> = when (type) {
			"keybind" -> KeybindComponent.serializer()
			"nbt" -> NbtComponent.serializer()
			"object" -> ObjectTextComponent.serializer()
			"score" -> ScoreComponent.serializer()
			"selector" -> EntityComponent.serializer()
			"text" -> PlainTextComponent.serializer()
			"translatable" -> TranslatedTextComponent.serializer()
			else -> error("Unknown chat component type: '$type'.")
		}

		/* Minecraft allows omitting `type`; the present key then determines the component type, defaulting to text. */
		private fun inferType(keys: Set<String>) = when {
			"translate" in keys -> "translatable"
			"score" in keys -> "score"
			"selector" in keys -> "selector"
			"keybind" in keys -> "keybind"
			"nbt" in keys -> "nbt"
			"object" in keys -> "object"
			else -> "text"
		}

		/* Decodes a single component: a string is plain text, an array is a root with its siblings as `extra`, an object dispatches on `type`. */
		private fun decodeJson(element: JsonElement): ChatComponent = when (element) {
			is JsonArray -> {
				require(element.isNotEmpty()) { "Cannot decode an empty array as a chat component." }
				decodeJson(element[0]).also { root ->
					if (element.size > 1) root.extra =
						ChatComponents(element.drop(1).mapTo(mutableListOf(), ::decodeJson))
				}
			}

			is JsonObject -> {
				val type = element["type"]?.jsonPrimitive?.content ?: inferType(element.keys)
				jsonSerializer.decodeFromJsonElement(serializerForType(type), JsonObject(element - "type"))
			}

			else -> text((element as JsonPrimitive).content)
		}

		private fun decodeNbt(tag: NbtTag): ChatComponent = when (tag) {
			is NbtList<*> -> {
				require(tag.isNotEmpty()) { "Cannot decode an empty list as a chat component." }
				decodeNbt(tag[0]).also { root ->
					if (tag.size > 1) root.extra =
						ChatComponents(tag.drop(1).mapTo(mutableListOf()) { decodeNbt(it) })
				}
			}

			is NbtCompound -> {
				val type = (tag["type"] as? NbtString)?.value ?: inferType(tag.keys)
				decodeFromNbtTag(serializerForType(type), NbtCompound(tag.filterKeys { it != "type" }))
			}

			is NbtString -> text(tag.value)
			else -> text(tag.toString())
		}

		private data object ChatComponentSerializer : KSerializer<ChatComponent> {
			private val dispatcher = chatComponentSealedSerializer()
			override val descriptor = SerialDescriptor("ChatComponent", NbtTag.serializer().descriptor)

			override fun deserialize(decoder: Decoder) = when (decoder) {
				is JsonDecoder -> decodeJson(decoder.decodeJsonElement())
				else -> decodeNbt(decoder.nbtDecoder?.decodeNbtTag() ?: throw IllegalArgumentException("Unsupported decoder: $decoder"))
			}

			override fun serialize(encoder: Encoder, value: ChatComponent) = when (value) {
				is PlainTextComponent -> when {
					!value.containsOnlyText() -> encoder.encodeSerializableValue(PlainTextComponent.serializer(), value)
					/* A JSON tree encoder rejects a bare string as the root value (an `item_name` in a recipe result), a JSON primitive goes through. */
					encoder is JsonEncoder -> encoder.encodeJsonElement(JsonPrimitive(value.text))
					else -> encoder.encodeString(value.text)
				}

				else -> encoder.encodeSerializableValue(dispatcher.serializerOf(value), value)
			}
		}

		/** Serializes [ChatComponents] as one text, through [rooted] so the first component's style stays its own. */
		data object ChatComponentsSerializer : ChatComponentsListSerializer(rooted = true)

		/** Serializes [ChatComponents] as a list of separate elements (`extra`, `set_lore` lines), a list even for a single one, as the game requires. */
		data object ChatComponentsLinesSerializer : ChatComponentsListSerializer(rooted = false)

		sealed class ChatComponentsListSerializer(private val rooted: Boolean) : KSerializer<ChatComponents> {
			override val descriptor = ListSerializer(NbtTag.serializer()).descriptor

			override fun deserialize(decoder: Decoder) = when (decoder) {
				is JsonDecoder -> when (val element = decoder.decodeJsonElement()) {
					is JsonArray -> ChatComponents(element.mapTo(mutableListOf(), ::decodeJson)).unrooted()
					else -> ChatComponents(decodeJson(element))
				}

				else -> when (val tag = decoder.nbtDecoder?.decodeNbtTag() ?: throw IllegalArgumentException("Unsupported decoder: $decoder")) {
					is NbtList<*> -> ChatComponents(tag.mapTo(mutableListOf()) { decodeNbt(it) }).unrooted()
					else -> ChatComponents(decodeNbt(tag))
				}
			}

			/*
			 * A single text component is encoded alone, a plain text one as a string. An NBT list goes through [toNbtList] since
			 * it holds a single type, turning every element into a compound as soon as one isn't plain text.
			 */
			override fun serialize(encoder: Encoder, value: ChatComponents) {
				val components = if (rooted) value.rooted() else value
				when {
					rooted && components.list.size == 1 -> encoder.encodeSerializableValue(ChatComponentSerializer, components.list[0])
					else -> encoder.nbtEncoder?.encodeNbtTag(components.toNbtList()) ?: encoder.encodeComponents(descriptor, components.list)
				}
			}

			private fun ChatComponents.unrooted() = if (!rooted || list.size < 2 || list[0] != text()) this else copy(list = list.drop(1).toMutableList())
		}
	}
}
