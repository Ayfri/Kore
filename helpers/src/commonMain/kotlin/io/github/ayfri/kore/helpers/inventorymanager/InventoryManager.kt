package io.github.ayfri.kore.helpers.inventorymanager

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.DataPackStateKey
import io.github.ayfri.kore.arguments.CONTAINER
import io.github.ayfri.kore.arguments.SlotsArgument
import io.github.ayfri.kore.arguments.enums.Relation
import io.github.ayfri.kore.arguments.maths.Vec3
import io.github.ayfri.kore.arguments.numbers.ranges.rangeOrInt
import io.github.ayfri.kore.arguments.scores.score
import io.github.ayfri.kore.arguments.selector.scores
import io.github.ayfri.kore.arguments.types.ContainerArgument
import io.github.ayfri.kore.arguments.types.EntityArgument
import io.github.ayfri.kore.arguments.types.literals.allEntities
import io.github.ayfri.kore.arguments.types.literals.self
import io.github.ayfri.kore.arguments.types.resources.BlockArgument
import io.github.ayfri.kore.arguments.types.resources.ItemArgument
import io.github.ayfri.kore.commands.*
import io.github.ayfri.kore.commands.execute.execute
import io.github.ayfri.kore.commands.scoreboard.scoreboard
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.functions.load
import io.github.ayfri.kore.functions.tick
import io.github.ayfri.kore.generated.EntityTypes
import io.github.ayfri.kore.generated.Items
import io.github.ayfri.kore.generated.arguments.types.ItemModifierArgument
import io.github.ayfri.kore.utils.nbtListOf
import io.github.ayfri.kore.utils.set

/**
 * Inventory Manager
 *
 * A high-level helper around Minecraft inventories that lets you:
 * - Register slot listeners which react when a slot contents is taken/changed.
 * - Enforce desired items in slots each tick (e.g. GUIs, kiosks, rule-based containers).
 * - Operate on both entity inventories and block containers (`Vec3`).
 *
 * The manager wires the necessary scoreboard objective and, for block containers, a helper marker entity
 * to detect state changes. It auto-generates minimal `load`/`tick` functions to run the listeners.
 *
 * See docs: https://kore.ayfri.com/docs/helpers/inventory-manager
 */
data class InventoryManager<T : ContainerArgument>(val container: T) {
	val slotsListeners = mutableListOf<SlotEventListener>()

	internal var listenersGenerated = false

	/** Index of this manager in [dataPack], by identity since equal containers make equal managers, so names only depend on the pack. */
	internal fun id(dataPack: DataPack): Int {
		val managers = dataPack.state(managersKey) { mutableListOf() }
		return managers.indexOfFirst { it === this }.takeIf { it >= 0 } ?: managers.size.also { managers += this }
	}

	fun getScoreName(dataPack: DataPack) = "_inventory_manager_${dataPack.name}_click_listener_${id(dataPack)}"

	/** Empty every slot selected by [slot]. */
	context(fn: Function)
	fun clear(slot: SlotsArgument) = fn.items.fill(container, slot, Items.AIR)

	/** Clear all items for this [container] (entity or block). */
	context(fn: Function)
	fun clearAll() = when (container) {
		is EntityArgument -> fn.clear(container)
		is Vec3 -> fn.data(container).remove("Items")
		else -> error("Cannot clear items from $container")
	}

	/** Clear all occurrences of a specific [item] in this [container]. */
	context(fn: Function)
	fun clearAll(item: ItemArgument) = when (container) {
		is EntityArgument -> fn.clear(container, item)
		is Vec3 -> fn.data(container)
			.remove("Items[{id:\"${item.asId()}\",${item.components?.let { "components:${it.asJson()}" } ?: ""}}]")

		else -> error("Cannot clear items from $container")
	}

	/** Fill every slot selected by [slot] with an [item] and optional [count]. */
	context(fn: Function)
	fun fill(slot: SlotsArgument, item: ItemArgument, count: Int? = null) = fn.items.fill(container, slot, item, count)

	/** Apply an item [modifier] to every slot selected by [slot]. */
	context(fn: Function)
	fun modify(slot: SlotsArgument, modifier: ItemModifierArgument) = fn.items.modify(container, slot, modifier)

	/** Replace the first slot selected by [slot] with an [item] and optional [count]. */
	context(fn: Function)
	fun replace(slot: SlotsArgument, item: ItemArgument, count: Int? = null) =
		fn.items.replace(container, slot, item, count)

	/** Copy the items of [withSlot] into [slot], in order, optionally applying a [modifier]. */
	context(fn: Function)
	fun replace(slot: SlotsArgument, withSlot: SlotsArgument, modifier: ItemModifierArgument? = null) =
		fn.items.replace(container, slot, container, withSlot, modifier)

	/** Shortcut: assign an [item] into a [slot]. */
	context(fn: Function)
	operator fun set(slot: SlotsArgument, item: ItemArgument) = replace(slot, item)

	/**
	 * Emit the `load` and `tick` functions that power all registered slot listeners for this manager.
	 * Handles scoreboard set-up and entity scoping for both entity and block containers.
	 * Only the first call generates anything, so calling it inside an [inventoryManager] builder, which calls it too, is safe.
	 */
	context(dp: DataPack)
	fun generateSlotsListeners() = writeSlotsListeners()

	/** Shortcut: assign an [item] into a numeric [slot] using `CONTAINER[index]`. */
	context(fn: Function)
	operator fun set(slot: Int, item: ItemArgument) = replace(CONTAINER[slot], item)

	companion object {
		/** Tag assigned to helper marker entities used for block containers. */
		var INVENTORY_MANAGER_ENTITY_TAG = "inventory_manager"
		private val managersKey = DataPackStateKey<MutableList<InventoryManager<*>>>("helpers.inventoryManagers")

		/** Remove the scoreboard objectives of every Inventory Manager this pack registered so far. */
		context(dp: DataPack)
		fun removeClickDetectors() {
			dp.load("inventory_manager_remover") {
				repeat(dp.stateOrNull(managersKey)?.size ?: 0) {
					scoreboard.objectives.remove("_inventory_manager_${dp.name}_click_listener_$it")
				}
			}
		}
	}
}

/** Generate load/tick wiring for all registered slot listeners on a specific [dp]. */
fun InventoryManager<*>.generateSlotsListeners(dp: DataPack) = with(dp) { generateSlotsListeners() }

/** Generate load/tick wiring using the current function’s datapack. */
context(fn: Function)
fun InventoryManager<*>.generateSlotsListeners() = generateSlotsListeners(fn.datapack)

context(dp: DataPack)
private fun InventoryManager<*>.writeSlotsListeners() {
	if (listenersGenerated) return
	listenersGenerated = true

	val id = id(dp)
	val scoreName = getScoreName(dp)
	val entityTag = "${scoreName}_marker"

	/** The tracked entities, or the block's marker, which hold the taken state of each slot as a tag, filtered by [tagFilter]. */
	fun holders(tagFilter: String? = null) = allEntities(container !is EntityArgument) {
		if (container is EntityArgument) scores { score(scoreName, rangeOrInt(0)) }
		else {
			type = EntityTypes.MARKER
			tag = entityTag
		}
		if (tagFilter != null) tag = tagFilter
	}
	val stateHolder = if (container is EntityArgument) self() else holders()

	dp.load("load_inventory_manager_$id") {
		scoreboard.objectives.add(scoreName)
		if (container is EntityArgument) return@load
		kill(allEntities {
			type = EntityTypes.MARKER
			tag = entityTag
		})
		summon(EntityTypes.MARKER) {
			this["Tags"] = nbtListOf(entityTag, InventoryManager.INVENTORY_MANAGER_ENTITY_TAG)
		}
	}

	dp.tick("tick_inventory_manager_$id") {
		if (container is EntityArgument) execute {
			asTarget(container)
			unlessCondition { score(self(), scoreName, self(), scoreName, Relation.EQUAL_TO) }
			run { scoreboard.players.set(self(), scoreName, 0) }
		}

		slotsListeners.forEachIndexed { index, slotListener ->
			slotListener.onTick?.let(::apply)
			slotListener.onTickFunction?.let { function(it) }

			val takenTag = "${scoreName}_${index}_taken"
			val slotSource = if (container is EntityArgument) self() else container
			val takes = slotListener.events.filter { it.type == SlotEventType.WHEN_TAKEN }
			val durings = slotListener.events.filter { it.type == SlotEventType.DURING_TAKEN }

			fun whenSlot(filled: Boolean, tagFilter: String?, block: Function.() -> Unit) = execute {
				if (container is EntityArgument) asTarget(holders(tagFilter)) else ifCondition { entity(holders(tagFilter)) }
				if (filled) ifCondition { items(slotSource, slotListener.slot, slotListener.taggedItemPredicate) }
				else unlessCondition { items(slotSource, slotListener.slot, slotListener.taggedItemPredicate) }
				run(block)
			}

			/** Re-arming last lets a `duringTake` putting the item back re-arm `onTake` within the same tick. */
			if (takes.isNotEmpty()) whenSlot(false, "!$takenTag") {
				tag(stateHolder) { add(takenTag) }
				takes.forEach { function(it.function) }
			}
			if (durings.isNotEmpty()) whenSlot(false, null) { durings.forEach { function(it.function) } }
			if (takes.isNotEmpty()) whenSlot(true, takenTag) { tag(stateHolder) { remove(takenTag) } }
		}
	}
}

/** For block containers, place a [block] at the managed position. */
context(fn: Function)
fun InventoryManager<Vec3>.setBlock(block: BlockArgument) = fn.setBlock(container, block)

/** Create an Inventory Manager for the given [container]. */
fun <T : ContainerArgument> inventoryManager(container: T) = InventoryManager(container)

/** Create, configure via [block], then generate listeners in this datapack. */
fun <T : ContainerArgument> DataPack.inventoryManager(container: T, block: InventoryManager<T>.() -> Unit) =
	InventoryManager(container).apply(block).apply { generateSlotsListeners(this@inventoryManager) }

/** Create, configure via [block], then generate listeners using the current function’s datapack. */
context(fn: Function)
fun <T : ContainerArgument> inventoryManager(container: T, block: InventoryManager<T>.() -> Unit) =
	InventoryManager(container).apply(block).apply { generateSlotsListeners(fn.datapack) }
