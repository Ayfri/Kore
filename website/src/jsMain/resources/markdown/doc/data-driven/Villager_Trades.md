---
root: .components.layouts.MarkdownLayout
title: "Minecraft Villager Trades: Custom Trade Sets"
nav-title: Villager Trades
description: Define custom Minecraft 26.1+ villager trades and trade sets in Kotlin, with items, prices, demand and profession-level trade tables, no JSON by hand.
keywords: minecraft villager trade, custom villager trades, datapack trade_set, datapack villager_trade, kore villager trades, minecraft merchant trades, custom trades datapack, profession trades, villager trade generator
date-created: 2026-06-15
date-modified: 2026-11-11
routeOverride: /docs/data-driven/villager-trades
---

# Villager Trades

Villager trades are data-driven JSON files that define
what individual trades a villager can offer and how they are grouped into trade sets per profession level.
This system lets data packs control everything about
villager economies - what items are bought and sold, at what quantities, for how many uses, with what
item modifier functions applied to the output, and under what conditions.

## Overview

The trade system uses two file types that work together:

- **`villager_trade`** - a single trade offer: inputs the villager wants, the output it gives, limits, and rewards.
- **`trade_set`** - a pool of `villager_trade` references that Minecraft samples from when a villager gains a level.

A villager profession's trade list is built from a stack of trade sets, one per level. Each time a
villager levels up, Minecraft draws `amount` trades at random from the appropriate trade set.

## File Structure

```
data/<namespace>/villager_trade/<name>.json
data/<namespace>/trade_set/<name>.json
```

For the full JSON specification see:

- [Minecraft Wiki: Villager trade definition](https://minecraft.wiki/w/Villager_trade_definition)
- [Minecraft Wiki: Trade set](https://minecraft.wiki/w/Trade_set)

---

## Villager Trade

### Creating a Trade

Use `villagerTrade` on your `DataPack`. Call `wants` and `gives` inside the block to set the required
items - both accept an `ItemArgument`, an optional `count`, and an optional component builder.

```kotlin
datapack.villagerTrade("wheat_for_emerald") {
    wants(Items.WHEAT, count = 20)
    gives(Items.EMERALD)
    maxUses(12)
    xp(1)
}
```

Here is a complete pack, the [villager trades example](/playground#example=villager-trades) of the playground, with two trades and a trade set, and the JSON files Kore generates for it:

{{{ .components.doc.VillagerTradesExample }}}

### Item Slots

`wants`, `gives`, and `additionalWants` all follow the same shape: an item id, an optional stack size,
and an optional block to set data components on the item. `gives` is an item stack with a fixed `count`:

```kotlin
datapack.villagerTrade("enchanted_sword") {
    wants(Items.EMERALD, count = 30)
    gives(Items.DIAMOND_SWORD) {
        enchantments {
            add(Enchantments.SHARPNESS, 5)
        }
    }
    maxUses(3)
    xp(30)
}
```

Two-input trades use `additionalWants` for the second slot:

```kotlin
datapack.villagerTrade("book_trade") {
    wants(Items.EMERALD, count = 5)
    additionalWants(Items.BOOK)
    gives(Items.ENCHANTED_BOOK)
    maxUses(1)
    xp(15)
}
```

### Trade Costs

`wants` and `additionalWants` are trade costs (`TradeCost`), written as `{ "id": ..., "count": ..., "components": ... }`:

| Field        | Type                  | Description                                                                              |
|--------------|-----------------------|------------------------------------------------------------------------------------------|
| `components` | `Components?`         | Components the traded item must match exactly, any item of that type matches when unset. |
| `count`      | `ContextIntProvider?` | Number of items requested, `1` when unset. Rolled each time the trade is offered.        |
| `id`         | `ItemArgument`        | Item requested.                                                                          |

`count` takes a fixed number, a range or an inline [int provider](/docs/data-driven/loot-tables#context-providers):

```kotlin
datapack.villagerTrade("wheat_for_emerald") {
    wants(Items.WHEAT, count = 20)  // "wants": {"count": 20, "id": "minecraft:wheat"}
    gives(Items.EMERALD)
}

datapack.villagerTrade("variable_price") {
    wants(Items.WHEAT, 16..24)  // "count": {"type": "minecraft:uniform", "max": 24, "min": 16}
    additionalWants(Items.PAPER, uniform(1, 3))  // "count": {"type": "minecraft:uniform", "max": 3, "min": 1}
    gives(Items.EMERALD)
}
```

The component block restricts the cost to items carrying exactly those component values, here an undamaged sword:

```kotlin
datapack.villagerTrade("sword_for_emeralds") {
    wants(Items.DIAMOND_SWORD) {
        damage(0)  // "components": {"damage": 0}
    }
    gives(Items.EMERALD, count = 8)
}
```

{{{ .components.mc.VillagerTradesMockup }}}

### VillagerTrade Fields

All fields are optional except `wants` and `gives`, which must be set before the data pack is generated.

| Field                          | Type                                       | Description                                                                       |
|--------------------------------|--------------------------------------------|-----------------------------------------------------------------------------------|
| `additionalWants`              | `TradeCost?`                               | Second item the villager requests alongside `wants`.                              |
| `doubleTradePriceEnchantments` | `InlinableList<EnchantmentOrTagArgument>?` | Enchantments on the player's item that double the trade cost.                     |
| `givenItemModifier`            | `InlinableItemModifier?`                   | Item modifier applied to the output item before delivery.                         |
| `gives`                        | `ItemStack?`                               | Item the villager offers in return. **Required.**                                 |
| `maxUses`                      | `ContextIntProvider?`                      | Maximum uses before the trade locks. Unlocks when the villager restocks.          |
| `merchantPredicate`            | `PredicateCondition?`                      | Condition checked against the merchant entity; trade only appears when it passes. |
| `reputationDiscount`           | `ContextFloatProvider?`                    | Price multiplier applied based on the player's village reputation.                |
| `wants`                        | `TradeCost`                                | Primary item the villager requests. **Required.**                                 |
| `xp`                           | `ContextIntProvider?`                      | XP points awarded to the villager when the trade completes.                       |

`maxUses` and `xp` take [int providers](/docs/data-driven/loot-tables#context-providers) (`maxUses(12)`, `xp(uniform(1, 5))`), or a range drawn uniformly (`maxUses(8..12)`, `xp(1..5)`),
`reputationDiscount` a float provider (`reputationDiscount(0.05f)`) or a float range (`reputationDiscount(0.05f..0.1f)`).

A provider file or an item modifier file can't be referenced by ID in a villager trade: the game loads trades before those
registries exist, so a trade with a `reference(...)` is refused. Kore doesn't offer `reference(...)` for providers inside
a trade and throws when a trade holds a reference when it is generated. Write the provider or the modifier inline.

```kotlin
villagerTrade("wheat_for_emerald") {
    wants(Items.WHEAT, count = 20)
    gives(Items.EMERALD)
    maxUses(8..12)
    reputationDiscount(0.05f)
}
```

### Applying Item Modifiers to the Output

Use `givenItemModifier` to run an item modifier on the item the villager gives.
This is how you add random enchantments, custom lore, or any other post-processing:

```kotlin
datapack.villagerTrade("random_enchanted_book") {
    wants(Items.EMERALD, count = 10)
    additionalWants(Items.BOOK)
    gives(Items.ENCHANTED_BOOK)
    givenItemModifier {
        enchantRandomly()
    }
    maxUses(1)
    xp(15)
}
```

One function is written as an object, several functions as a list. An item modifier file can't be applied by its ID here
(see the note on references above), the functions are written inline.

See [Item Modifiers](/docs/data-driven/item-modifiers) for all available functions.

### Gating a Trade with a Predicate

`merchantPredicate` is a condition evaluated against the villager entity. The trade only appears in
the merchant's offer list when the condition passes - useful for biome-locked or NBT-gated trades.

```kotlin
datapack.villagerTrade("desert_trade") {
    wants(Items.SAND, count = 8)
    gives(Items.GLASS)
    merchantPredicate = LocationCheck(predicate = LocationPredicate(biomes = listOf(Biomes.DESERT)))
    maxUses(16)
    xp(2)
}
```

See [Predicates](/docs/data-driven/predicates) for all available condition types.

### Double-Price Enchantments

`doubleTradePriceEnchantments` lists enchantments that, when present on the player's traded-in item,
cause the villager to charge twice as much. Vanilla uses this for the `Curse of Binding` and similar effects.

```kotlin
doubleTradePriceEnchantments = listOf(Enchantments.BINDING_CURSE)
```

---

## Trade Set

### Creating a Trade Set

A `TradeSet` groups references to `villager_trade` files and controls how many are rolled per level.
Everything is set inside the block: `trades` takes the references returned by `villagerTrade` (or trade
tags), and `amount` takes the number of trades rolled out of the pool.

```kotlin
datapack {
    val wheatTrade = villagerTrade("wheat_for_emerald") {
        wants(Items.WHEAT, count = 20)
        gives(Items.EMERALD)
        xp(1)
    }

    val potatoTrade = villagerTrade("potato_for_emerald") {
        wants(Items.POTATO, count = 26)
        gives(Items.EMERALD)
        xp(1)
    }

    tradeSet("novice_farmer") {
        trades(wheatTrade, potatoTrade)
        amount(2)
    }
}
```

A file name holding slashes lands in subfolders, the way vanilla groups its sets per profession and
level, so `tradeSet("farmer/level_1")` writes `data/<namespace>/trade_set/farmer/level_1.json`.

### Sampling with Tags

A pool is either one trade tag or a list of trades, `trade` appending a single trade to what is already there:

```kotlin
tradeSet("apprentice_farmer") {
    trades(Tags.VillagerTrade.Farmer.LEVEL_2)  // "trades": "#minecraft:farmer/level_2"
    amount(1, 3)
    allowDuplicates = false
}

tradeSet("custom_farmer") {
    trades(myCustomTrade, VillagerTrades.Fletcher.`1`.EMERALD_ARROW)
    trade(otherTrade)
}
```

A tag can't sit in a list of several trades: the game refuses it, and Kore throws when the pack is generated if a
`trades` field is filled that way. A pool holding a single entry serializes as a plain string rather than an array,
matching vanilla.

### Reproducible Rolls

`randomSequence` seeds the rolls from a named random sequence, so the same set always produces the
same trades for a given world seed:

```kotlin
tradeSet("farmer/level_1") {
    trades(Tags.VillagerTrade.Farmer.LEVEL_1)
    amount(2)
    randomSequence("trade_set/farmer/level_1", "mypack")
}
```

### TradeSet Fields

| Field             | Type                                        | Description                                                                    |
|-------------------|---------------------------------------------|--------------------------------------------------------------------------------|
| `allowDuplicates` | `Boolean?`                                  | Whether the same trade can be rolled more than once. Defaults to `false`.      |
| `amount`          | `ContextIntProvider`                        | How many trades are rolled out of the set. Defaults to `1`.                    |
| `randomSequence`  | `RandomSequenceArgument?`                   | Named random sequence the rolls are seeded from, non-deterministic when unset. |
| `trades`          | `InlinableList<VillagerTradeOrTagArgument>` | Trade references, or one trade tag, rolled from.                               |

### TradeSet Builders

| Builder                       | Description                                                   |
|-------------------------------|---------------------------------------------------------------|
| `amount(value)`               | Rolls exactly `value` trades.                                 |
| `amount(min, max)`            | Rolls between `min` and `max` trades, both included, like `amount(min..max)`. |
| `amount(range)`               | The same from a range, `amount(1..3)`. Equal ends roll exactly that many, and an inverted range such as `3..1` throws. |
| `amount(provider)`            | Any int provider (`binomial(4, 0.5f)`), or a `reference(id)` to a provider file. |
| `randomSequence(name, ns)`    | Seeds the rolls from a named random sequence.                 |
| `trade(trade)`                | Appends one trade to the pool.                                |
| `trades(vararg / list)`       | Sets the pool to these trades, replacing the entries already there. |
| `trades(tag)`                 | Sets the pool to one trade tag.                               |

---

## Full Example: Custom Farmer Profession Level 1

```kotlin
datapack {
    val hayTrade = villagerTrade("hay_for_emerald") {
        wants(Items.HAY_BLOCK, count = 1)
        gives(Items.EMERALD)
        maxUses(16)
        xp(2)
    }

    val wheatTrade = villagerTrade("wheat_for_emerald") {
        wants(Items.WHEAT, count = 20)
        gives(Items.EMERALD)
        maxUses(16)
        xp(1)
    }

    val breadTrade = villagerTrade("emerald_for_bread") {
        wants(Items.EMERALD)
        gives(Items.BREAD, count = 6)
        maxUses(16)
        xp(1)
    }

    tradeSet("custom_farmer_novice") {
        trades(hayTrade, wheatTrade, breadTrade)
        amount(2)
        allowDuplicates = false
    }
}
```

---

## See Also

- [Item Modifiers](/docs/data-driven/item-modifiers) - Apply functions to the item a villager gives
- [Predicates](/docs/data-driven/predicates) - Gate trade availability via `merchantPredicate`
- [Enchantments](/docs/data-driven/enchantments) - `doubleTradePriceEnchantments` and enchanting trade outputs
- [Tags](/docs/data-driven/tags) - Group trades into reusable `villager_trade` tags for trade sets
- [Loot Tables](/docs/data-driven/loot-tables) - Related data-driven item generation system

### External Resources

- [Minecraft Wiki: Villager trade definition](https://minecraft.wiki/w/Villager_trade_definition)
- [Minecraft Wiki: Trade set](https://minecraft.wiki/w/Trade_set)
- [Minecraft Wiki: Trading](https://minecraft.wiki/w/Trading) - How the vanilla trading system works
- [Minecraft Wiki: Villager](https://minecraft.wiki/w/Villager) - Villager behavior, professions, and leveling
