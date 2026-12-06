---
root: .components.layouts.MarkdownLayout
title: "Minecraft Advancements: Criteria, Rewards and Display"
nav-title: Advancements
description: Create Minecraft advancements in Kotlin with triggers, criteria, requirements, rewards for functions, loot and recipes, and display settings.
keywords: minecraft advancements, datapack advancements, advancement triggers, using_item trigger, inventory_changed, minecraft achievement, kore advancements, custom advancements, advancement criteria, advancement rewards
date-created: 2024-01-08
date-modified: 2026-12-06
routeOverride: /docs/data-driven/advancements
---

# Advancements

Advancements are a system in Minecraft Java Edition that guides players through the game by setting goals and challenges to complete. They serve as in-game achievements that track player progress across various activities.

Here is a complete pack, the [advancement example](/playground#example=advancement) of the playground, with the JSON files Kore generates for it:

{{{ .components.doc.AdvancementExample }}}

## Overview

Advancements have several key characteristics:

- **World-specific**: Progress is saved per world, not globally
- **Game mode independent**: Can be completed in any game mode (Survival, Creative, Adventure, Spectator)
- **Non-linear**: Can be completed in any order, regardless of parent-child relationships
- **Notification system**: Completed advancements trigger toast notifications and chat messages
- **Customizable**: Data packs can add custom advancements with unique criteria and rewards

## File Structure

Advancements are stored as JSON files in data packs at:

```
data/<namespace>/advancement/<path>.json
```

For complete JSON specification, see the [Minecraft Wiki - Advancement Definition](https://minecraft.wiki/w/Advancement_definition).

## Creating Advancements

Use the `advancement` builder function to create advancements in Kore:

```kotlin
dataPack("my_datapack") {
	advancement("my_first_advancement") {
		parent = Advancements.Story.ROOT
		display(Items.DIAMOND, "My First Advancement", "Complete this challenge!")

		criteria {
			inventoryChanged("get_diamond") {
				item { items(Items.DIAMOND) }
			}
		}
	}
}
```

This generates `data/my_datapack/advancement/my_first_advancement.json`.

Generation throws when a root advancement (no `parent`) has a display without a `background`, or when an advancement with a `parent` sets a `background`. An advancement without a display has neither rule.

## Display Properties

The display configuration controls how the advancement appears in the advancement screen and notifications.

### Basic Display

```kotlin
advancement("example") {
	parent = Advancements.Story.ROOT
	display(Items.DIAMOND_SWORD, "Title", "Description") {
		frame = AdvancementFrameType.TASK
	}
}
```

### Display with Chat Components

For styled text with colors and formatting:

```kotlin
advancement("styled_advancement") {
	parent = Advancements.Story.ROOT
	display(
		icon = Items.GOLDEN_APPLE,
		title = textComponent("Golden Achievement") { color = Color.GOLD },
		description = textComponent("Eat a golden apple") { color = Color.GRAY }
	) {
		frame = AdvancementFrameType.GOAL
	}
}
```

### Display Properties Reference

| Property         | Type                   | Default  | Description                                                                          |
|------------------|------------------------|----------|--------------------------------------------------------------------------------------|
| `icon`           | `AdvancementIcon`      | Required | Item displayed as the advancement icon                                               |
| `title`          | `ChatComponents`       | Required | Title shown in the advancement screen                                                |
| `description`    | `ChatComponents`       | Required | Description text below the title                                                     |
| `frame`          | `AdvancementFrameType` | `TASK`   | Frame style: `TASK`, `GOAL`, or `CHALLENGE`                                          |
| `background`     | `ModelArgument?`       | `null`   | Background texture, required on root advancements (no parent), forbidden on children |
| `showToast`      | `Boolean?`             | `true`   | Show toast notification on completion                                                |
| `announceToChat` | `Boolean?`             | `true`   | Announce completion in chat                                                          |
| `hidden`         | `Boolean?`             | `false`  | Hide until completed (and hide children)                                             |

### Frame Types

Each frame type produces different visual feedback:

| Frame                                                                                   | Notification Header   | Header Color | Sound         |
|-----------------------------------------------------------------------------------------|-----------------------|--------------|---------------|
| ![Task frame](mc:gui/sprites/advancements/task_frame_obtained) `TASK`                   | "Advancement Made!"   | Yellow       | Standard      |
| ![Goal frame](mc:gui/sprites/advancements/goal_frame_obtained) `GOAL`                   | "Goal Reached!"       | Yellow       | Standard      |
| ![Challenge frame](mc:gui/sprites/advancements/challenge_frame_obtained) `CHALLENGE`    | "Challenge Complete!" | Pink         | Special music |

{{{ .components.mc.AdvancementToastsMockup }}}

> **Note:** Root advancements (without a parent) don't trigger notifications or chat messages.

### Icon with Components

Customize the icon with item components like enchantments:

```kotlin
advancement("enchanted_icon") {
	parent = Advancements.Story.ROOT
	display(Items.DIAMOND_SWORD, "Master Swordsman", "Wield a legendary blade") {
		icon(Items.DIAMOND_SWORD, count = 1) {
			enchantments {
				enchantment(Enchantments.SHARPNESS, 5)
				enchantment(Enchantments.UNBREAKING, 3)
			}
			customName(textComponent("Legendary Sword", Color.GOLD))
		}
		frame = AdvancementFrameType.CHALLENGE
	}
}
```

### Hidden Advancements

Hidden advancements remain invisible (along with their children) until completed:

```kotlin
advancement("secret_discovery") {
	parent = Advancements.Story.ROOT
	display(Items.ENDER_EYE, "???", "A mysterious discovery") {
		hidden = true
		frame = AdvancementFrameType.CHALLENGE
	}
	// ...criteria
}
```

## Parent Advancements

Set a parent to position the advancement in an existing tree:

```kotlin
advancement("child_advancement") {
	// Reference vanilla advancement
	parent = Advancements.Story.ROOT

	display(Items.IRON_PICKAXE, "Mining Progress", "Continue your journey")
	// ...
}
```

Or reference a custom advancement:

```kotlin
advancement("child_advancement") {
	parent = AdvancementArgument("my_root", "my_namespace")
	// ...
}
```

### Creating a New Tab

To create a new advancement tab, create a root advancement (no parent) with display and a background:

```kotlin
advancement("my_custom_tab") {
	display(Items.COMPASS, "Custom Adventures", "Begin your journey") {
		frame = AdvancementFrameType.TASK
		background = Textures.Gui.Advancements.Backgrounds.STONE
	}

	criteria {
		tick("auto_grant") // Grants immediately
	}
}
```

## Criteria

Criteria define the conditions that must be met to complete the advancement. Each criterion has a **trigger** that activates when specific game events occur.

### Basic Criteria

```kotlin
advancement("eat_apple") {
	criteria {
		consumeItem("eat_golden_apple") {
			item {
				items = listOf(Items.GOLDEN_APPLE)
			}
		}
	}
}
```

### Multiple Criteria

Add multiple criteria to an advancement:

```kotlin
advancement("multi_criteria") {
	criteria {
		inventoryChanged("get_diamond") { item { items(Items.DIAMOND) } }
		inventoryChanged("get_emerald") { item { items(Items.EMERALD) } }
		enterBlock("enter_water") {
			block = Blocks.WATER
		}
	}
}
```

### Criteria with Predicate Conditions

Every trigger checks one predicate on the player (`player` in the JSON), and the entity and location fields of a trigger (`entity`, `victims`, `location`...) each check one too. A predicate is written as one inline condition, several ones being merged into an `all_of`, or as the ID of a predicate file:

```kotlin
advancement("conditional_criteria") {
	criteria {
		consumeItem("eat_apple_lucky") {
			item {
				items = listOf(Items.GOLDEN_APPLE)
			}
			// Two conditions, written as an all_of
			condition {
				randomChance(0.5f)  // 50% chance
				timeCheck(WorldClocks.OVERWORLD, 6000..18000)  // Daytime only
			}
		}

		consumeItem("eat_apple_with_file") {
			condition(PredicateArgument("is_lucky", "my_pack"))  // "player": "my_pack:is_lucky"
		}
	}
}
```

`conditionEntity { }` checks the player against an entity predicate, as an `entity_properties` condition on `this`. A predicate tag isn't possible in these fields because the game only accepts a tag as the whole `terms` of an `all_of` or an `any_of`.

For a complete guide on predicates, see the [Predicates](/docs/data-driven/predicates) documentation.

## Triggers

Triggers are the events that activate criteria. Kore supports every vanilla trigger, listed with what fires each one on
the [Triggers](/docs/data-driven/advancements/triggers) page.

### Trigger Examples

```kotlin
advancement("trigger_examples") {
	criteria {
		// Dimension travel
		changedDimension("enter_nether") {
			from = Dimensions.OVERWORLD
			to = Dimensions.THE_NETHER
		}

		// Block interaction
		enterBlock("step_on_pressure_plate") {
			block = Blocks.STONE_PRESSURE_PLATE
		}

		// Entity interaction
		playerKilledEntity("kill_zombie") {
			entity {
				conditionEntity {
					entityType(EntityTypes.ZOMBIE)
				}
			}
		}

		// Effect-based
		effectsChanged("get_speed") {
			effect(Effects.SPEED) {
				amplifier = rangeOrInt(1..3)
				duration = rangeOrInt(100..200)
			}
		}

		// Never triggers - for manual grant via commands
		impossible("manual_only")
	}
}
```

## Requirements

Requirements define how criteria combine to complete the advancement. By default, **all criteria must be completed** (AND logic).

### Simple Requirements

Require specific criteria by name:

```kotlin
advancement("single_requirement") {
	criteria {
		inventoryChanged("get_diamond") { item { items(Items.DIAMOND) } }
		inventoryChanged("get_emerald") { item { items(Items.EMERALD) } }
	}

	// Only diamond is required (emerald is optional)
	requirements("get_diamond")
}
```

### AND Logic (All Required)

Require multiple criteria (all must be met):

```kotlin
advancement("and_requirements") {
	criteria {
		inventoryChanged("get_diamond") { item { items(Items.DIAMOND) } }
		inventoryChanged("get_emerald") { item { items(Items.EMERALD) } }
	}

	// Both required
	requirements("get_diamond", "get_emerald")
}
```

### OR Logic (Any Required)

Use nested lists for OR groups:

```kotlin
advancement("or_requirements") {
	criteria {
		inventoryChanged("get_diamond") { item { items(Items.DIAMOND) } }
		inventoryChanged("get_emerald") { item { items(Items.EMERALD) } }
		inventoryChanged("get_gold") { item { items(Items.GOLD_INGOT) } }
	}

	// Need diamond OR emerald, AND gold
	requirements(
		listOf("get_diamond", "get_emerald"),  // Either diamond or emerald
		listOf("get_gold")  // AND gold
	)
}
```

## Rewards

Define rewards granted when the advancement is completed:

```kotlin
advancement("rewarding_advancement") {
	// ...display and criteria

	rewards {
		experience = 100
		loots(LootTables.Chests.IGLOO_CHEST)
		recipes(Recipes.DIAMOND_SWORD)
	}
}
```

### Reward Properties

| Property     | Type                                     | Description                                                  |
|--------------|------------------------------------------|--------------------------------------------------------------|
| `experience` | `Int?`                                   | Experience points awarded                                    |
| `function`   | `FunctionArgument?`                      | Function to execute on completion                            |
| `loot`       | `InlinableList<LootTableOrTagArgument>?` | Loot tables or `#tag` to roll, one is written without a list |
| `recipes`    | `List<RecipeArgument>?`                  | Recipes to unlock                                            |

`loots(...)` takes loot table IDs. Tags aren't possible for loot tables here nor for recipes because the game reads plain IDs in `rewards`.

### Function Rewards

Execute commands when the advancement is completed:

```kotlin
// Anonymous generated function
rewards {
	function {
		say("Congratulations!")
	}
}

// Named function
rewards {
	function("celebration") {
		say("You did it!")
		playSound(SoundEvents.Ui.Toast.CHALLENGE_COMPLETE, PlaySoundMixer.MASTER, self())
	}
}

// Reference existing function
rewards {
	function = myExistingFunction
}
```

### Multiple Rewards

```kotlin
advancement("full_rewards") {
	rewards {
		experience = 500
		function("reward_function") {
			give(self(), Items.DIAMOND, 10)
			effect(self()) { give(Effects.REGENERATION, duration = 200, amplifier = 2) }
		}
		loots(
			LootTables.Chests.END_CITY_TREASURE,
			LootTables.Chests.STRONGHOLD_CORRIDOR
		)
		recipes(
			Recipes.DIAMOND_PICKAXE,
			Recipes.DIAMOND_SWORD
		)
	}
}
```

## Telemetry

Control whether completing this advancement sends telemetry data:

```kotlin
advancement("tracked_advancement") {
	sendsTelemetryEvent = true  // Default is false
}
```

## Managing Advancements with Commands

Use the `/advancement` command to grant, revoke, or test advancements.

### Using the Advancement Command Block

```kotlin
function("manage_advancements") {
	advancement {
		// Grant/revoke everything
		grantEverything(self())
		revokeEverything(self())

		// Specific advancement
		grant(self(), Advancements.Adventure.KILL_A_MOB)
		revoke(self(), Advancements.Adventure.KILL_A_MOB)

		// With route and criterion
		grant(self(), AdvancementRoute.ONLY, Advancements.Story.ROOT, "criterion_name")
	}
}
```

### Target-Specific Block

```kotlin
function("player_advancements") {
	advancement(self()) {
		grantEverything()
		grant(Advancements.Story.IRON_TOOLS)
		revoke(AdvancementRoute.FROM, Advancements.Nether.ROOT)
	}
}
```

### Advancement Routes

| Route     | Description                                |
|-----------|--------------------------------------------|
| `ONLY`    | Only the specified advancement             |
| `FROM`    | Advancement and all its children           |
| `THROUGH` | Advancement, all parents, and all children |
| `UNTIL`   | Advancement and all its parents            |

## See Also

- [Advancement Triggers](/docs/data-driven/advancements/triggers) - Complete trigger reference
- [Predicates](/docs/data-driven/predicates) - Conditions for advancement criteria
- [Loot Tables](/docs/data-driven/loot-tables) - Loot rewards
- [Functions](/docs/commands/functions) - Function rewards
- [Tags](/docs/data-driven/tags) - Use tags in conditions

## External Resources

- [Minecraft Wiki: Advancement](https://minecraft.wiki/w/Advancement) - Game mechanics overview
- [Minecraft Wiki: Advancement Definition](https://minecraft.wiki/w/Advancement_definition) - JSON format specification
