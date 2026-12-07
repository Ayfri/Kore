package io.github.ayfri.kore.helpers.inventorymanager

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.arguments.CONTAINER
import io.github.ayfri.kore.arguments.CONTENTS
import io.github.ayfri.kore.arguments.ItemSlotType
import io.github.ayfri.kore.arguments.components.buildPartial
import io.github.ayfri.kore.arguments.components.item.customData
import io.github.ayfri.kore.arguments.components.itemPredicate
import io.github.ayfri.kore.arguments.maths.Vec3
import io.github.ayfri.kore.arguments.types.ContainerArgument
import io.github.ayfri.kore.arguments.types.EntityArgument
import io.github.ayfri.kore.arguments.types.literals.allEntities
import io.github.ayfri.kore.arguments.types.literals.self
import io.github.ayfri.kore.arguments.types.resources.FunctionArgument
import io.github.ayfri.kore.arguments.types.resources.ItemArgument
import io.github.ayfri.kore.commands.data
import io.github.ayfri.kore.commands.execute.execute
import io.github.ayfri.kore.commands.items
import io.github.ayfri.kore.commands.kill
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.functions.hashedGeneratedFunction
import io.github.ayfri.kore.generated.EntityTypes
import io.github.ayfri.kore.generated.ItemComponentTypes
import io.github.ayfri.kore.generated.Items
import io.github.ayfri.kore.utils.nbt
import io.github.ayfri.kore.utils.set

enum class SlotEventType {
	/** Every tick while the slot doesn't hold the listener's item. */
	DURING_TAKEN,
	/** Once each time the item leaves the slot, again only after it came back. */
	WHEN_TAKEN,
}

data class SlotEventListener(
	val container: ContainerArgument,
	val slot: ItemSlotType,
	var item: ItemArgument,
) {
	val events = mutableListOf<SlotEvent>()
	/** Marks this listener's item, derived from its container and slot so builds stay reproducible. */
	var randomTag = "${container.asString()}#${slot.asIndex()}".hashCode().toUInt().toString(16)
	internal var onTick: (Function.() -> Unit)? = null
	internal var onTickFunction: FunctionArgument? = null
	private var buildingEvent = false

	/** The entity the manager runs `execute as` for each event handler of an entity container, so `@s` there, else [container]. */
	private val target: ContainerArgument get() = if (buildingEvent && container is EntityArgument) self() else container

	val randomTagNbt
		get() = nbt {
			this["slot_event_listener"] = randomTag
		}

	/** Matches any item carrying this listener's tag, `*[custom_data~{slot_event_listener:"<tag>"}]`. */
	val taggedItemPredicate
		get() = itemPredicate { buildPartial(ItemComponentTypes.CUSTOM_DATA) { this["slot_event_listener"] = randomTag } }

	init {
		item {
			customData(randomTagNbt)
		}
	}

	fun onTick(block: Function.() -> Unit) {
		onTick = block
	}

	fun onTick(function: FunctionArgument) {
		onTickFunction = function
	}

	/** Members win over the `context(fn: Function)` extensions, two extensions are ambiguous in a `function { }` of a `dataPack { }`. */
	context(dp: DataPack)
	fun duringTake(block: Function.() -> Unit) = event(SlotEventType.DURING_TAKEN, block)

	context(dp: DataPack)
	fun event(type: SlotEventType, block: Function.() -> Unit) = events.add(
		SlotEvent(
			dp.hashedGeneratedFunction("${type.name.lowercase()}_event") {
				buildingEvent = true
				try {
					block()
				} finally {
					buildingEvent = false
				}
			},
			type,
		)
	)

	context(dp: DataPack)
	fun onTake(block: Function.() -> Unit) = event(SlotEventType.WHEN_TAKEN, block)

	/**
	 * Clears the other slots of [fromContainer], this listener's [container] by default, which is `@s` inside an event handler of
	 * an entity container. Only the listener's own container keeps its slot.
	 */
	context(fn: Function)
	fun clearAllItemsNotInSlot(fromContainer: ContainerArgument? = null) {
		val cleared = fromContainer ?: target
		val keepsSlot = fromContainer == null || fromContainer == container

		when (cleared) {
			is EntityArgument -> fn.items {
				fun executeIfItem(index: Int) = fn.execute {
					ifCondition {
						items(cleared, ItemSlotType.fromIndex(index, true), taggedItemPredicate)
					}

					run {
						items.replace(cleared, ItemSlotType.fromIndex(index, true), Items.AIR)
					}
				}

				repeat(36) {
					if (keepsSlot && it == slot.asIndex()) return@repeat
					executeIfItem(it)
				}
				executeIfItem(-106)
			}

			is Vec3 -> fn.data(cleared) {
				val itemNbt = ",components:{custom_data:$randomTagNbt}"
				(0..CONTAINER.endInclusive).filter { !keepsSlot || it != slot.asIndex() }
					.map { remove("Items[{Slot:${it}b$itemNbt}]") }.last()
			}

			else -> error("Unsupported container type: $cleared")
		}
	}

	context(fn: Function)
	fun killAllItemsNotInSlot() = fn.execute {
		asTarget(allEntities { type = EntityTypes.ITEM })
		ifCondition { items(self(), CONTENTS, taggedItemPredicate) }
		run { kill(self()) }
	}

	/** Puts the item back in [slot] of the listener's [container], which is `@s` inside an event handler of an entity container. */
	context(fn: Function)
	fun setItemInSlot() = fn.items.replace(target, slot, item)
}

fun InventoryManager<*>.slotEvent(
	slot: ItemSlotType,
	item: ItemArgument,
	block: SlotEventListener.() -> Unit,
) {
	slotsListeners += SlotEventListener(container, slot, item).apply(block)
}
