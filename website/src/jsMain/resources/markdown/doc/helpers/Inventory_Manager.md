---
root: .components.layouts.MarkdownLayout
title: Minecraft Inventory Slot Events and Containers
nav-title: Inventory Manager
description: Listen to slot events and control player or block containers in Minecraft with Kore's Inventory Manager, keeping slots filled or cleared.
keywords: minecraft, datapack, kore, inventory, container, slots, events, gui
date-created: 2025-08-11
date-modified: 2026-12-07
routeOverride: /docs/helpers/inventory-manager
---

# Inventory Manager

Kore's Inventory Manager lets you declaratively control [inventories](https://minecraft.wiki/w/Inventory) on entities or
blocks and react to slot events.

- Manage items in any `ContainerArgument` (players, entities, or block containers).
- Register slot listeners that fire when an item is taken from a slot.
- Keep a slot populated, clear other slots, or run custom logic every tick.
- Auto-generate the required load/tick functions and minimal scoreboards to drive the listeners.

> [!FOOTPRINT]
> - **Objectives:** `_inventory_manager_<pack>_click_listener_<n>`, one per manager.
> - **Storage:** none.
> - **Entities:** none on an entity container. A block container gets one `minecraft:marker` tagged `_inventory_manager_<pack>_click_listener_<n>_marker`, killed and summoned again on each load. While a listener's item is out of its slot, the entity or marker carries the tag `_inventory_manager_<pack>_click_listener_<n>_<listener>_taken`.
> - **Forceloaded chunks:** none.
> - **Every tick:** `tick_inventory_manager_<n>` starts tracking the entities the container selects that have no score yet, then checks each listener's slot on every tracked entity, plus what `onTick` adds: `clearAllItemsNotInSlot()` tests the 36 inventory slots and the offhand.
> - **Load and files:** `load_inventory_manager_<n>` creates the objective, and each handler gets its own `when_taken_event_<hash>` / `during_taken_event_<hash>` function.

## Quick start

```kotlin
import io.github.ayfri.kore.arguments.types.literals.nearestPlayer
import io.github.ayfri.kore.arguments.colors.Color
import io.github.ayfri.kore.arguments.chatcomponents.textComponent
import io.github.ayfri.kore.commands.TitleLocation
import io.github.ayfri.kore.generated.Items
import io.github.ayfri.kore.helpers.inventorymanager.inventoryManager

function("inventory_demo") {
    val playerInv = inventoryManager(nearestPlayer())

    playerInv.slotEvent(HOTBAR[0], Items.NETHER_STAR {
        customName("Do not move me", Color.RED)
    }) {
        onTake {
            title(self(), TitleLocation.ACTIONBAR, textComponent("Stop taking me!", color = Color.RED))
        }

        duringTake { setItemInSlot() }
        onTick { clearAllItemsNotInSlot(); killAllItemsNotInSlot() }

        setItemInSlot() // seed the slot once
    }

    // Start listeners for this manager
    playerInv.generateSlotsListeners()
}
```

{{{ .components.mc.InventoryManagerMockup }}}

Tip: Use the builder variant to both declare listeners and auto-generate them in one go:

```kotlin
inventoryManager(nearestPlayer()) {
    slotEvent(HOTBAR[0], Items.DIAMOND) { setItemInSlot() }
    generateSlotsListeners()
}
```

## Block containers

You can target block inventories as well by passing a `Vec3` and (optionally) placing a container block first:

```kotlin
val chestPos = vec3(0, -59, 0)

inventoryManager(chestPos) {
    setBlock(Blocks.CHEST)

    slotEvent(CONTAINER[0], Items.DIAMOND_SWORD) {
        onTake { tellraw(allPlayers(), text("You took the sword!", Color.RED)) }
        duringTake { setItemInSlot() }
        onTick { clearAllItemsNotInSlot(); killAllItemsNotInSlot() }
        setItemInSlot()
    }

    generateSlotsListeners()
}
```

## API overview

- `inventoryManager(container)` - Create a manager for any `ContainerArgument` (`EntityArgument` or `Vec3`). Internally
  uses [`/item`](https://minecraft.wiki/w/Commands/item) to place items in slots.
- `slotEvent(slot, expectedItem) { … }` - Register handlers for a single slot.
    - `onTake { … }` - Fires once each time the expected item leaves the slot, and again only after it came back.
    - `duringTake { … }` - Fires every tick while the slot is not holding the expected item, right after `onTake` on the
      first one; useful to enforce state. When it puts the item back, the next take fires `onTake` again.
    - `onTick { … }` - Runs every tick regardless of state; convenient for housekeeping.
  - Helpers inside the scope:
      - `setItemInSlot()` - Put back the expected item into the slot.
      - `clearAllItemsNotInSlot([targets])` - Clear all other slots.
      - On an entity container, both target `@s` in `onTake` and `duringTake`, which run as the tracked entity.
      - `killAllItemsNotInSlot()` - Remove dropped items that don't belong to this slot.
- `generateSlotsListeners()` - Emits the `load`/`tick` functions and scoreboard wiring for all registered listeners.
- `setBlock(block)` - When the container is a position, place a block (e.g., a chest) before managing its contents.
- `clear(slot)`, `clearAll()`, `clearAll(item)` - Utilities to wipe inventory content.
- `fill(slot, item)`, `replace(slot, item)`, `modify(slot, modifier)`, `manager[slot] = item` - `/item` on the managed
  container. `slot` is any [slot selection](/docs/data-driven/slot-sources#in-commands): one slot, a range like `HOTBAR`
  or a slot source. `fill` and `clear` write every selected slot, `replace` only the first one.

Internally, an entity container tracks every entity its selector picked once through a scoreboard objective, so a
player joining later is tracked from their first tick, and a block container keeps a tiny marker entity. Each slot's
taken state is a tag on the tracked entity or the marker. Names are auto-namespaced and numbered in the order managers generate their listeners within the datapack, so the same pack always produces the same names.

## Removing detectors

To clean up the objectives of every Inventory Manager the pack generated before this call:

```kotlin
dataPack("my_dp") {
    InventoryManager.removeClickDetectors()
}
```

## Full example

This combines a player inventory policy with messaging and a chest that constantly re-seeds its first slot. It mirrors the test coverage used in Kore's own suite.

```kotlin
fun Function.inventoryManagerTests() {
    val counter = "take_counter"
    val playerInv = inventoryManager(nearestPlayer())

    playerInv.slotEvent(HOTBAR[0], Items.NETHER_STAR) {
        onTake {
            title(self(), TitleLocation.ACTIONBAR, text("Don't take me", Color.RED))
            scoreboard.players.add(self(), counter, 1)
        }
        duringTake { setItemInSlot() }
        onTick { clearAllItemsNotInSlot(); killAllItemsNotInSlot() }
        setItemInSlot()
    }

    playerInv.generateSlotsListeners()

    datapack.load {
        scoreboard.objectives.add(counter)
        scoreboard.players.set(playerInv.container as ScoreHolderArgument, counter, 0)
    }

    inventoryManager(vec3(0, -59, 0)) {
        setBlock(Blocks.CHEST)
        slotEvent(CONTAINER[0], Items.DIAMOND_SWORD) {
            onTake { tellraw(allPlayers(), text("You took the diamond sword from the chest", Color.RED)) }
            duringTake { setItemInSlot() }
            onTick { clearAllItemsNotInSlot(); killAllItemsNotInSlot() }
            setItemInSlot()
        }
        generateSlotsListeners()
    }
}
```

## See also

- [Scheduler](/docs/helpers/scheduler) - Run repeated or delayed logic that complements inventory policies.
- [Item Components](/docs/concepts/components) - Define complex items (names, lore, enchantments) you can enforce in slots.
- [Predicates](/docs/data-driven/predicates) - Validate component-based item properties in other contexts.
- [Scoreboards](/docs/concepts/scoreboards) - Background knowledge on objectives used under the hood.
