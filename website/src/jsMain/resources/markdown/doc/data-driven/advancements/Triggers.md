---
root: .components.layouts.MarkdownLayout
title: Minecraft Advancement Triggers and Predicate Fields
nav-title: Advancement Triggers
description: Reference of every Minecraft advancement trigger in Kotlin, with the predicate fields shared by player, entity and location conditions.
keywords: minecraft, datapack, kore, guide, advancements, triggers
date-created: 2024-08-01
date-modified: 2026-12-06
routeOverride: /docs/data-driven/advancements/triggers
---

# Advancement Triggers

## Predicate fields

The `player` of every trigger and the entity and location fields of a trigger (`parent`, `victim`, `bystander`, `location`...) each hold one predicate, checked with the entity as `this`, as an inline condition or the ID of a predicate file. Several conditions are written as an `all_of`, and a predicate tag isn't possible because the game only accepts a tag as the whole `terms` of an `all_of` or an `any_of`.

```kotlin
bredAnimals("breed_cows") {
	condition(PredicateArgument("is_lucky", "my_pack"))  // "player": "my_pack:is_lucky"

	parent {
		conditionEntity { entityType(EntityTypes.COW) }  // entity_properties on this
	}

	child {
		condition {  // two conditions, an all_of
			randomChance(0.5f)
			killedByPlayer()
		}
	}
}
```

In a location field, `location { }` is written as a `location_check`, and `predicate { }` or `predicate(PredicateArgument(...))` set any condition.

## Available Triggers

Every trigger below, with what fires it. Each section lists its fields and one example.

| Trigger | Fires when |
|---|---|
| [`allayDropItemOnBlock`](#allaydropitemonblock) | an allay drops an item on a block. |
| [`anyBlockUse`](#anyblockuse) | a player uses any block. |
| [`avoidVibration`](#avoidvibration) | a player avoids a vibration by sneaking. |
| [`beeNestDestroyed`](#beenestdestroyed) | a bee nest is destroyed. |
| [`bredAnimals`](#bredanimals) | animals are bred. |
| [`brewedPotion`](#brewedpotion) | a potion is brewed (player takes item from brewing stand). |
| [`changedDimension`](#changeddimension) | a player changes dimension. |
| [`channeledLightning`](#channeledlightning) | lightning is channeled. |
| [`constructBeacon`](#constructbeacon) | a beacon is constructed. |
| [`consumeItem`](#consumeitem) | an item is consumed. |
| [`crafterRecipeCrafted`](#crafterrecipecrafted) | a crafter crafts a recipe. |
| [`curedZombieVillager`](#curedzombievillager) | a zombie villager is cured. |
| [`defaultBlockUse`](#defaultblockuse) | a block is used with default interaction. |
| [`effectsChanged`](#effectschanged) | a player's effects change. |
| [`enchantedItem`](#enchanteditem) | an item is enchanted. |
| [`enterBlock`](#enterblock) | a player enters a specific block. |
| [`entityHurtPlayer`](#entityhurtplayer) | an entity hurts a player. |
| [`entityKilledPlayer`](#entitykilledplayer) | an entity kills a player. |
| [`fallAfterExplosion`](#fallafterexplosion) | a player lands after being launched by an explosion. |
| [`fallFromHeight`](#fallfromheight) | a player lands after falling from a height. |
| [`filledBucket`](#filledbucket) | a bucket is filled. |
| [`fishingRodHooked`](#fishingrodhooked) | a fishing rod hooks something. |
| [`heroOfTheVillage`](#heroofthevillage) | a player becomes Hero of the Village. |
| [`impossible`](#impossible) | never: grant it with `/advancement` to run its reward function. |
| [`inventoryChanged`](#inventorychanged) | the player's inventory changes. |
| [`itemDurabilityChanged`](#itemdurabilitychanged) | an item's durability changes. |
| [`itemUsedOnBlock`](#itemusedonblock) | an item is used on a block. |
| [`killedByArrow`](#killedbyarrow) | a player kills entities with arrows shot from a bow or crossbow. |
| [`killMobNearSculkCatalyst`](#killmobnearsculkcatalyst) | a mob is killed near a sculk catalyst. |
| [`levitation`](#levitation) | a player is under Levitation. |
| [`lightningStrike`](#lightningstrike) | lightning strikes near a player. |
| [`location`](#location) | every second, checking the player's location. |
| [`netherTravel`](#nethertravel) | a player enters or exits the Nether. |
| [`placedBlock`](#placedblock) | a block is placed. |
| [`playerGeneratesContainerLoot`](#playergeneratescontainerloot) | a player opens a container that generates its loot. |
| [`playerHurtEntity`](#playerhurtentity) | a player hurts an entity. |
| [`playerInteractedWithEntity`](#playerinteractedwithentity) | a player interacts with an entity. |
| [`playerKilledEntity`](#playerkilledentity) | a player kills an entity. |
| [`playerShearedEquipment`](#playershearedequipment) | a player shears equipment off a mob, such as wolf armor. |
| [`recipeCrafted`](#recipecrafted) | a recipe is crafted. |
| [`recipeUnlocked`](#recipeunlocked) | a recipe is unlocked. |
| [`rideEntityInLava`](#rideentityinlava) | a player rides an entity in lava. |
| [`shotCrossbow`](#shotcrossbow) | a player shoots a crossbow. |
| [`sleptInBed`](#sleptinbed) | a player sleeps in a bed. |
| [`slideDownBlock`](#slidedownblock) | a player slides down a block. |
| [`spearMobs`](#spearmobs) | a player spears mobs. |
| [`startedRiding`](#startedriding) | a player starts riding an entity. |
| [`summonedEntity`](#summonedentity) | an entity is summoned. |
| [`tameAnimal`](#tameanimal) | an animal is tamed. |
| [`targetHit`](#targethit) | a target block is hit. |
| [`thrownItemPickedUpByEntity`](#thrownitempickedupbyentity) | a thrown item is picked up by an entity. |
| [`thrownItemPickedUpByPlayer`](#thrownitempickedupbyplayer) | a thrown item is picked up by a player. |
| [`tick`](#tick) | every tick, 20 times per second. |
| [`usedEnderEye`](#usedendereye) | an ender eye is used. |
| [`usedTotem`](#usedtotem) | a totem is used. |
| [`usingItem`](#usingitem) | every tick while a player uses an item. |
| [`villagerTrade`](#villagertrade) | a villager trades. |
| [`voluntaryExile`](#voluntaryexile) | a player causes a raid in a village. |

### `allayDropItemOnBlock`

Triggers when an allay drops an item on a block.

Fields:
- `location`: The location where the item is dropped, as a `location_check` for `location { }` or any predicate with `predicate { }`.

```kotlin
allayDropItemOnBlock("allay_drop") {
	location {
		block {
			blocks(Blocks.GRASS_BLOCK, Blocks.DIRT)
		}
	}
}
```

### `anyBlockUse`

Triggers when a player uses any block.

Fields:
- `location`: One predicate checked against the used block.

```kotlin
anyBlockUse("use_block_while_sneaking") {
	condition {
		entityProperties {
			flags {
				isSneaking = true
			}
		}
	}
}

anyBlockUse("use_crafting_table") {
	location {
		predicate {
			locationCheck {
				block {
					blocks(Blocks.CRAFTING_TABLE)
				}
			}
		}
	}
}
```

### `avoidVibration`

Triggers when a player avoids a vibration by sneaking.

```kotlin
avoidVibration("avoid_sculk") {
	condition {
		locationCheck {
			block(Blocks.SCULK)
		}
	}
}
```

### `beeNestDestroyed`

Triggers when a bee nest is destroyed.

Fields:
- `blocks`: The blocks that were destroyed, block IDs or block tags, set with `blocks(...)`.
- `item`: The item involved in the destruction.
- `numBeesInside`: The number of bees that were inside the nest.
- `state`: The state properties of the block, set with `state(key, value)` or `states { }`.

```kotlin
beeNestDestroyed("destroy_nest") {
	blocks(Blocks.BEE_NEST, Blocks.BEEHIVE)  // "blocks": ["minecraft:bee_nest", "minecraft:beehive"]
	numBeesInside = rangeOrInt(1)
	state("honey_level", "5")
	item {
		items(Items.HONEYCOMB)
	}
}
```

### `bredAnimals`

Triggers when animals are bred.

Fields:
- `child`: The child animal resulting from the breeding.
- `parent`: One of the parent animals.
- `partner`: The other parent animal.

```kotlin
bredAnimals("breed_animals") {
	child {
		condition {
			entityProperties {
				entityType(EntityTypes.COW)
			}
		}
	}
	parent {
		condition {
			entityProperties {
				entityType(EntityTypes.COW)
			}
		}
	}
	partner {
		condition {
			entityProperties {
				entityType(EntityTypes.COW)
			}
		}
	}
}
```

### `brewedPotion`

Triggers when a potion is brewed (player takes item from brewing stand).

Fields:
- `potion`: A `potion_contents` predicate on the brewed potion, with `potions` (potion IDs, a list or a `#tag`) and `effects`. `potion(...)` takes the potions, `potion { }` the whole predicate.

```kotlin
brewedPotion("brewed_swiftness") {
	potion(Potions.SWIFTNESS)  // "potion": { "potions": "minecraft:swiftness" }
}

brewedPotion("brewed_speed") {
	potion {
		potions(Potions.SWIFTNESS, Potions.LONG_SWIFTNESS)
		effects {
			contains(mapOf(Effects.SPEED to mobEffectPredicate { amplifier = rangeOrInt(1) }))
		}
	}
}
```

### `changedDimension`

Triggers when a player changes dimension.

Fields:
- `from`: The original dimension.
- `to`: The new dimension.

```kotlin
changedDimension("enter_nether") {
	from = Dimensions.OVERWORLD
	to = Dimensions.THE_NETHER
}
```

### `channeledLightning`

Triggers when lightning is channeled.

Fields:
- `victims`: A list of predicates, each one checked against the entities struck by the lightning. An entry is an inline condition or the ID of a predicate file, and a single victim is still written as a list.

```kotlin
channeledLightning("lightning_rod") {
	victim {
		conditionEntity {
			entityType(EntityTypes.CREEPER)
		}
	}
	victim(PredicateArgument("is_villager", "my_pack"))  // "my_pack:is_villager"
}
```

### `constructBeacon`

Triggers when a beacon is constructed.

Fields:
- `level`: The level of the beacon.

```kotlin
constructBeacon("make_beacon") {
	level = rangeOrInt(4)
}
```

### `consumeItem`

Triggers when an item is consumed.

Fields:
- `item`: The item that was consumed.

```kotlin
consumeItem("eat_apple") {
	item {
		items = listOf(Items.GOLDEN_APPLE)
	}
}
```

### `crafterRecipeCrafted`

Triggers when a crafter crafts a recipe.

Fields:
- `recipes`: The crafted recipes, one or several recipe IDs, passed after the criterion name. Recipe tags aren't possible because the game doesn't load tags for recipes.
- `ingredients`: The ingredients used in the recipe.

```kotlin
crafterRecipeCrafted("crafter_crafted_crafter", Recipes.CRAFTER) {  // "recipes": "minecraft:crafter"
	ingredient {
		items(Items.DIAMOND)
	}
}
```

### `curedZombieVillager`

Triggers when a zombie villager is cured.

Fields:
- `villager`: The villager involved in the curing.
- `zombie`: The zombie involved in the curing.

```kotlin
curedZombieVillager("cure_zombie") {
	villager {
		condition {
			entityProperties {
				entityType(EntityTypes.VILLAGER)
			}
		}
	}
	zombie {
		condition {
			entityProperties {
				entityType(EntityTypes.ZOMBIE)
			}
		}
	}
}
```

### `defaultBlockUse`

Triggers when a block is used with default interaction.

Fields:
- `location`: One predicate checked against the used block, set with `location { predicate { ... } }` like
  [`anyBlockUse`](#anyblockuse).

```kotlin
defaultBlockUse("use_default_in_nether") {
	condition {
		entityProperties {
			location {
				dimension = Dimensions.THE_NETHER
			}
		}
	}
}
```

### `effectsChanged`

Triggers when a player's effects change.

Fields:
- `effects`: The effects that have changed.
- `source`: The source of the effect changes.

```kotlin
effectsChanged("get_effect") {
	effect(Effects.SPEED) {
		amplifier = rangeOrInt(1..3)
		duration = rangeOrInt(100..200)
	}
	source {
		condition {
			entityProperties {
				entityType(EntityTypes.WITCH)
			}
		}
	}
}
```

### `enchantedItem`

Triggers when an item is enchanted.

Fields:
- `item`: The item that was enchanted.
- `levels`: The levels of enchantment applied.

```kotlin
enchantedItem("enchant_item") {
	item {
		items(Items.DIAMOND_SWORD)
	}
	levels = rangeOrInt(1..3)
}
```

### `enterBlock`

Triggers when a player enters a specific block.

Fields:
- `blocks`: The blocks being entered, block IDs or block tags, set with `blocks(...)`.
- `state`: The state properties of the block, set with `state(key, value)` or `states { }`.

```kotlin
enterBlock("enter_block") {
	blocks(Blocks.REDSTONE_LAMP)
	states {
		this["lit"] = "true"
	}
}

enterBlock("enter_lava") {
	blocks(Blocks.LAVA)
	state("level", "0")  // "state": { "level": "0" }
}
```

### `entityHurtPlayer`

Triggers when an entity hurts a player.

Fields:
- `damage`: Details about the damage inflicted.

```kotlin
entityHurtPlayer("hurt_player") {
	damage {
		sourceEntity {
			entityType(EntityTypes.ZOMBIE)
		}
		taken = rangeOrDouble(5.0..10.0)
		type {
			tag(Tags.DamageType.IS_FALL)
		}
	}
}
```

`tag` takes any number of damage types or damage type tags, and `expected = false` excludes them:

```kotlin
type {
	tag(Tags.DamageType.IS_PROJECTILE)
	tag(DamageTypes.LAVA, DamageTypes.IN_FIRE, expected = false)
}
```

```json
"type": {
  "tags": [
    { "expected": true, "id": "#minecraft:is_projectile" },
    { "expected": false, "id": ["minecraft:lava", "minecraft:in_fire"] }
  ]
}
```

### `entityKilledPlayer`

Triggers when an entity kills a player.

Fields:
- `entity`: The entity that killed the player.
- `killingBlow`: Details about the killing blow.

```kotlin
entityKilledPlayer("killed_by_creeper") {
	entity {
		condition {
			entityProperties {
				entityType(EntityTypes.CREEPER)
			}
		}
	}
}
```

### `fallAfterExplosion`

Triggers after falling from an explosion.

Fields:
- `startPosition`: The starting position of the fall.
- `distance`: The distance fallen.
- `cause`: The cause of the fall.

```kotlin
fallAfterExplosion("tnt_launch") {
	startPosition {
		position {
			y = rangeOrInt(100..200)
		}
	}
	distance {
		horizontal(10f)
	}
}
```

### `fallFromHeight`

Triggers when falling from a height.

Fields:
- `startPosition`: The starting position of the fall.
- `distance`: The distance fallen.

```kotlin
fallFromHeight("high_fall") {
	distance {
		vertical(20f)
	}
}
```

### `filledBucket`

Triggers when a bucket is filled.

Fields:
- `item`: The bucket item that was filled.

```kotlin
filledBucket("fill_bucket") {
	item {
		items(Items.WATER_BUCKET)
	}
}
```

### `fishingRodHooked`

Triggers when a fishing rod hooks something.

Fields:
- `entity`: The entity hooked by the fishing rod.
- `item`: The item used as the fishing rod.
- `rod`: Details about the fishing rod.

```kotlin
fishingRodHooked("catch_fish") {
	item {
		items(Items.FISHING_ROD)
	}
	rod {
		components {
			enchantments {
				enchantment(Enchantments.LUCK_OF_THE_SEA, 3)
			}
		}
	}
}
```

### `heroOfTheVillage`

Triggers when becoming a hero of the village.

```kotlin
heroOfTheVillage("save_village") {
	condition {
		locationCheck {
			dimension = Dimensions.OVERWORLD
		}
	}
}
```

### `impossible`

Prevents the advancement from being achieved. Useful for creating advancements that should only trigger functions.

```kotlin
impossible("impossible")
```

### `inventoryChanged`

Triggers when inventory contents change.

Fields:
- `items`: The items involved in the inventory change.
- `slots`: The inventory slots affected.

```kotlin
inventoryChanged("get_diamond") {
	item {
		items(Items.DIAMOND)
	}
	slots {
		empty = rangeOrInt(1..3)
	}
}
```

### `itemDurabilityChanged`

Triggers when item durability changes.

Fields:
- `delta`: The change in durability.
- `durability`: The current durability of the item.
- `item`: The item whose durability changed.

```kotlin
itemDurabilityChanged("tool_break") {
	delta = rangeOrInt(-10..-1)
	item {
		items(Items.DIAMOND_PICKAXE)
	}
}
```

### `itemUsedOnBlock`

Triggers when an item is used on a block.

Fields:
- `location`: The location where the item was used.

```kotlin
itemUsedOnBlock("bone_meal_use") {
	location {
		predicate {
			locationCheck {
				block {
					blocks(Blocks.GRASS_BLOCK, Blocks.DIRT)
				}
			}
		}
	}
}
```

### `killedByArrow`

Triggers when a player kills entities with arrows shot from a bow or crossbow.

Fields:
- `firedFromWeapon`: The weapon used to fire the arrow.
- `uniqueEntityTypes`: The number of unique entity types involved.
- `victims`: The entities that were killed.

```kotlin
killedByArrow("killed_by_arrow") {
	firedFromWeapon {
		items = listOf(Items.BOW)
		components {
			enchantments {
				enchantment(Enchantments.POWER, 5)
			}
		}
	}

	uniqueEntityTypes = rangeOrInt(1..5)

	victim {
		condition {
			entityProperties {
				entityType(EntityTypes.PLAYER)
			}
		}
	}
}
```

### `killMobNearSculkCatalyst`

Triggers when a mob is killed near a sculk catalyst.

Fields:
- `entity`: The entity that was killed.
- `killingBlow`: Details about the killing blow.

```kotlin
killMobNearSculkCatalyst("kill_mob") {
	entity {
		condition {
			entityProperties {
				entityType(EntityTypes.ZOMBIE)
			}
		}
	}
	killingBlow {
		sourceEntity {
			entityType(EntityTypes.PLAYER)
		}
	}
}
```

### `levitation`

Triggers during levitation.

Fields:
- `distance`: The distance of levitation.
- `duration`: The duration of levitation.

```kotlin
levitation("float_up") {
	distance {
		y(10f)
	}
	duration = rangeOrInt(10..20)
}
```

### `lightningStrike`

Triggers on a lightning strike.

Fields:
- `bystander`: The bystanders affected by the lightning.
- `lightning`: Details about the lightning strike.

```kotlin
lightningStrike("struck") {
	bystander {
		type {
			condition {
				entityProperties {
					entityType(EntityTypes.CREEPER)
				}
			}
		}
	}
}
```

### `location`

Triggers every second based on location conditions.

Fields:
- `location`: The specific location conditions for the trigger.

```kotlin
location("reach_end") {
	condition {
		locationCheck {
			dimension = Dimensions.THE_END
		}
	}
}
```

### `netherTravel`

Triggers when a player enters or exits the Nether.

Fields:
- `distance`: The distance traveled during the dimension change.
- `startPosition`: The starting position before the change.

```kotlin
netherTravel("enter_nether") {
	distance {
		horizontal(100f)
	}
	startPosition {
		position {
			x = rangeOrInt(0..100)
			z = rangeOrInt(0..100)
		}
	}
}
```

### `placedBlock`

Triggers when a block is placed.

Fields:
- `location`: The location where the block was placed.

```kotlin
placedBlock("place_block") {
	location {
		location {
			biomes(Biomes.PLAINS)
		}
	}
}
```

### `playerGeneratesContainerLoot`

Triggers when container loot is generated.

Fields:
- `lootTables`: The loot tables used to generate the container loot, loot table IDs or loot table tags, passed after the criterion name.

```kotlin
playerGeneratesContainerLoot("find_treasure", LootTables.Chests.BURIED_TREASURE) {}  // "loot_tables": "minecraft:chests/buried_treasure"

playerGeneratesContainerLoot(
	"dig_pyramid",
	LootTables.Archaeology.DESERT_PYRAMID,
	LootTables.Archaeology.DESERT_WELL,
) {}  // "loot_tables": ["minecraft:archaeology/desert_pyramid", "minecraft:archaeology/desert_well"]
```

### `playerHurtEntity`

Triggers when a player hurts an entity.

Fields:
- `damage`: Details about the damage inflicted.
- `entity`: The entity that was hurt.

```kotlin
playerHurtEntity("hurt_mob") {
	damage {
		taken = rangeOrDouble(5.0..10.0)
	}
}
```

### `playerInteractedWithEntity`

Triggers when a player interacts with an entity.

Fields:
- `item`: The item used during the interaction.
- `entity`: The entity that was interacted with.

```kotlin
playerInteractedWithEntity("interact_with_golem") {
	item {
		items = listOf(Items.IRON_INGOT)
	}
	entity {
		conditionEntity {
			entityType(EntityTypes.IRON_GOLEM)
		}
	}
}
```

### `playerKilledEntity`

Triggers when a player kills an entity.

Fields:
- `entity`: The entity that was killed.
- `killingBlow`: Details about the killing blow.

```kotlin
playerKilledEntity("kill_mob") {
	entity {
		condition {
			entityProperties {
				entityType(EntityTypes.ZOMBIE)
			}
		}
	}
}
```

### `playerShearedEquipment`

Triggers after a player shears equipment off of a mob, such as wolf armor.

Fields:
- `entity`: The entity whose equipment was sheared.
- `item`: The item of equipment that was sheared off.

```kotlin
playerShearedEquipment("shear_wolf_armor") {
	entity {
		entityType(EntityTypes.WOLF)
	}
	item {
		items(Items.LEATHER)
	}
}
```

### `recipeCrafted`

Triggers when a recipe is crafted.

Fields:
- `recipes`: The crafted recipes, one or several recipe IDs, passed after the criterion name. Recipe tags aren't possible because the game doesn't load tags for recipes.
- `ingredients`: The ingredients used in the recipe.

```kotlin
recipeCrafted("craft_pickaxe", Recipes.DIAMOND_PICKAXE, Recipes.IRON_PICKAXE) {
	ingredient {
		items(Items.DIAMOND)
	}
}
```

### `recipeUnlocked`

Triggers when a recipe is unlocked.

Fields:
- `recipes`: The recipes that unlock it, one or several recipe IDs, passed after the criterion name. Recipe tags aren't possible because the game doesn't load tags for recipes.

```kotlin
recipeUnlocked("unlock_recipe", Recipes.DIAMOND)  // "recipes": "minecraft:diamond"
recipeUnlocked("unlock_boats", Recipes.OAK_BOAT, Recipes.BIRCH_BOAT)
```

### `rideEntityInLava`

Triggers when riding an entity in lava.

Fields:
- `distance`: The distance traveled while riding in lava.
- `startPosition`: The starting position before riding.

```kotlin
rideEntityInLava("lava_ride") {
	distance {
		horizontal(10f)
	}
	startPosition {
		position {
			y = rangeOrInt(100..200)
		}
	}
}
```

### `shotCrossbow`

Triggers when shooting a crossbow.

Fields:
- `item`: The crossbow item that was shot.

```kotlin
shotCrossbow("shoot_crossbow") {
	item {
		items(Items.CROSSBOW)
		enchantments {
			enchantment(Enchantments.MULTISHOT, 1)
		}
	}
}
```

### `sleptInBed`

Triggers when a player sleeps in a bed.

```kotlin
sleptInBed("sleep_in_bed")
```

### `slideDownBlock`

Triggers when sliding down a block.

Fields:
- `blocks`: The blocks being slid down, block IDs or block tags, set with `blocks(...)`.
- `state`: The state properties of the block, set with `state(key, value)` or `states { }`.

```kotlin
slideDownBlock("slide_down") {
	blocks(Blocks.HONEY_BLOCK)  // "blocks": "minecraft:honey_block"
}
```

### `spearMobs`

Triggers when a player spears mobs.

Fields:
- `count`: The number of mobs speared.

```kotlin
spearMobs("spear_mobs") {
	count = 3
}
```

### `startedRiding`

Triggers when a player starts riding an entity.

```kotlin
startedRiding("ride_horse") {
	condition {
		entityProperties {
			vehicle {
				entityType(EntityTypes.HORSE)
			}
		}
	}
}
```

### `summonedEntity`

Triggers when an entity is summoned.

Fields:
- `entity`: The entity that was summoned.

```kotlin
summonedEntity("summon_iron_golem") {
	entity {
		conditionEntity {
			entityType(EntityTypes.IRON_GOLEM)
		}
	}
}
```

### `tameAnimal`

Triggers when an animal is tamed.

Fields:
- `entity`: The animal that was tamed.

```kotlin
tameAnimal("tame_wolf") {
	entity {
		conditionEntity {
			entityType(EntityTypes.WOLF)
		}
	}
}
```

### `targetHit`

Triggers when a target block is hit.

Fields:
- `signalStrength`: The strength of the signal when the target is hit.
- `projectile`: The projectile used to hit the target.

```kotlin
targetHit("hit_target") {
	signalStrength = rangeOrInt(1..15)
	projectile {
		condition {
			entityProperties {
				entityType(EntityTypes.ARROW)
			}
		}
	}
}
```

### `thrownItemPickedUpByEntity`

Triggers when a thrown item is picked up by an entity.

Fields:
- `entity`: The entity that picked up the item.
- `item`: The item that was picked up.

```kotlin
thrownItemPickedUpByEntity("feed_animal") {
	entity {
		conditionEntity {
			entityType(EntityTypes.COW)
		}
	}
	item {
		items(Items.WHEAT)
	}
}
```

### `thrownItemPickedUpByPlayer`

Triggers when a thrown item is picked up by a player.

Fields:
- `entity`: The entity that picked up the item.
- `item`: The item that was picked up.

```kotlin
thrownItemPickedUpByPlayer("catch_trident") {
	item {
		items(Items.TRIDENT)
	}
}
```

### `tick`

Triggers every tick (20 times per second).

Fields:
- `conditions`: Conditions that must be met for the trigger to activate.

```kotlin
tick("game_tick") {
	condition {
		timeCheck(WorldClocks.OVERWORLD, 0..12000, period = 24000) // daytime only
	}
}
```

### `usedEnderEye`

Triggers when an ender eye is used.

Fields:
- `distance`: The distance traveled using the ender eye.

```kotlin
usedEnderEye("find_stronghold") {
	distance {
		horizontal(100f)
	}
}
```

### `usedTotem`

Triggers when a totem is used.

Fields:
- `item`: The totem item that was used.

```kotlin
usedTotem("save_life") {
	item {
		items(Items.TOTEM_OF_UNDYING)
	}
}
```

### `usingItem`

Triggers while using an item.

Fields:
- `item`: The item being used.

```kotlin
usingItem("shield_block") {
	item {
		items = listOf(Items.SHIELD)
	}
}
```

### `villagerTrade`

Triggers when a villager trades.

Fields:
- `item`: The item involved in the trade.
- `villager`: The villager involved in the trade.

```kotlin
villagerTrade("trade") {
	item {
		items(Items.EMERALD)
	}
	villager {
		condition {
			entityProperties {
				team = "villager"
			}
		}
	}
}
```

### `voluntaryExile`

Triggers when a player causes a raid in a village.

Fields:
- `location`: The location where the raid occurred.

```kotlin
voluntaryExile("raid_village") {
	condition {
		locationCheck {
			dimension = Dimensions.OVERWORLD
		}
	}
}
```
