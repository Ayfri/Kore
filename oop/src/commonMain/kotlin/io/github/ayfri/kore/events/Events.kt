package io.github.ayfri.kore.events

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.DataPackStateKey
import io.github.ayfri.kore.OopConstants
import io.github.ayfri.kore.arguments.CONTENTS
import io.github.ayfri.kore.arguments.components.ComponentsScope
import io.github.ayfri.kore.arguments.components.buildPartial
import io.github.ayfri.kore.arguments.components.item.ConsumeAnimation
import io.github.ayfri.kore.arguments.components.item.consumable
import io.github.ayfri.kore.arguments.components.predicate
import io.github.ayfri.kore.arguments.types.ResourceLocationArgument
import io.github.ayfri.kore.arguments.types.literals.allEntities
import io.github.ayfri.kore.arguments.types.literals.self
import io.github.ayfri.kore.arguments.types.resources.FunctionArgument
import io.github.ayfri.kore.arguments.types.resources.ItemArgument
import io.github.ayfri.kore.arguments.types.resources.tagged.FunctionTagArgument
import io.github.ayfri.kore.commands.advancements
import io.github.ayfri.kore.commands.execute.execute
import io.github.ayfri.kore.commands.function as functionCommand
import io.github.ayfri.kore.commands.kill
import io.github.ayfri.kore.commands.returnUnless
import io.github.ayfri.kore.entities.Entity
import io.github.ayfri.kore.entities.Player
import io.github.ayfri.kore.features.advancements.AdvancementCriteria
import io.github.ayfri.kore.features.advancements.advancement
import io.github.ayfri.kore.features.advancements.criteria
import io.github.ayfri.kore.features.advancements.rewards
import io.github.ayfri.kore.features.advancements.triggers.*
import io.github.ayfri.kore.features.itemmodifiers.ItemModifier
import io.github.ayfri.kore.features.itemmodifiers.functions.SetCustomData
import io.github.ayfri.kore.features.loottables.entries.Item
import io.github.ayfri.kore.features.loottables.lootTable
import io.github.ayfri.kore.features.loottables.pool
import io.github.ayfri.kore.features.predicates.sub.itemStackPredicate
import io.github.ayfri.kore.features.tags.functionTag
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.functions.function as dpFunction
import io.github.ayfri.kore.functions.generatedFunction
import io.github.ayfri.kore.functions.generatedFunctionName
import io.github.ayfri.kore.functions.tick
import io.github.ayfri.kore.generated.EntityTypes
import io.github.ayfri.kore.generated.Items
import io.github.ayfri.kore.generated.SoundEvents
import io.github.ayfri.kore.generated.arguments.types.AdvancementArgument
import io.github.ayfri.kore.generated.arguments.types.RecipeArgument
import io.github.ayfri.kore.utils.nbt
import io.github.ayfri.kore.arguments.components.itemPredicate
import io.github.ayfri.kore.commands.data
import io.github.ayfri.kore.commands.tag
import io.github.ayfri.kore.features.itemmodifiers.functions.CopyCustomData
import io.github.ayfri.kore.features.itemmodifiers.functions.CopyCustomDataOperationType
import io.github.ayfri.kore.features.itemmodifiers.functions.CopyNbtContext
import io.github.ayfri.kore.features.itemmodifiers.functions.CopyNbtOperation
import io.github.ayfri.kore.features.itemmodifiers.functions.Source
import io.github.ayfri.kore.features.loottables.entries.LootTable as NestedLootTable
import io.github.ayfri.kore.generated.ItemComponentTypes
import io.github.ayfri.kore.generated.LootTables
import io.github.ayfri.kore.generated.arguments.types.LootTableArgument
import io.github.ayfri.kore.utils.nbtListOf
import net.benwoodworth.knbt.NbtByte

/** About 11 days of holding right click, far below the game's `Int` tick limit. */
private const val RIGHT_CLICK_SECONDS = 1_000_000f

private val deathHandleFunctions =DataPackStateKey<MutableMap<String, Function>>("oop.deathDispatch")
private val trackedDeaths = DataPackStateKey<MutableSet<String>>("oop.trackedDeaths")
private val registeredHandlers = DataPackStateKey<MutableMap<String, FunctionArgument>>("oop.handlers")

/** Registers [block] in the [tagName] function tag, named after [handlerPrefix] and a hash of its body, so the same body registers once. */
internal fun DataPack.addHandler(
	tagName: String,
	ns: String,
	handlerPrefix: String,
	block: Function.() -> Unit,
): FunctionArgument {
	val body = Function(handlerPrefix, ns, datapack = this).apply(block).lines
	val name = generatedFunctionName(handlerPrefix, body)
	return state(registeredHandlers) { mutableMapOf() }.getOrPut("$ns:$name") {
		dpFunction(name, ns) { lines += body }.also { fn -> functionTag(tagName, namespace = ns) { add(fn.asId()) } }
	}
}

/**
 * Registers [block] as a handler of the advancement [advName], which every player can earn, so the handler starts with
 * `execute unless entity @s[<this player's selector>] run return 0`. Each handler of the tag runs in its own frame, so
 * this `return` skips no other handler.
 */
context(dp: DataPack)
private fun Player.registerAdvancementEvent(
	tagName: String,
	handlerPrefix: String,
	advName: String,
	dispatchName: String,
	block: Function.(Player) -> Unit,
	criteriaSetup: AdvancementCriteria.() -> Unit,
) {
	val player = this
	dp.addHandler(tagName, dp.name, handlerPrefix) {
		returnUnless(0) {
			entity(self {
				copyFrom(selector)
				limit = null
				sort = null
			})
		}
		block(player)
	}

	if (dp.hasAdvancement(advName)) return
	val advancement = AdvancementArgument(advName, dp.name)
	val dispatchFn = dp.generatedFunction(dispatchName) {
		advancements.revoke(self(), advancement)
		functionCommand(FunctionTagArgument(tagName, dp.name))
	}
	dp.advancement(advName) {
		criteria(criteriaSetup)
		rewards { function = dispatchFn }
	}
}

context(dp: DataPack)
private fun Player.advancementEvent(event: String, block: Function.(Player) -> Unit, criteriaSetup: AdvancementCriteria.() -> Unit) =
	registerAdvancementEvent(
		OopConstants.eventTagName(event),
		OopConstants.eventHandlerPrefix(event),
		OopConstants.advancementName(event),
		OopConstants.dispatchFunctionName(event),
		block,
		criteriaSetup,
	)

context(dp: DataPack)
private fun Player.advancementEventForItem(
	event: String,
	itemName: String,
	block: Function.(Player) -> Unit,
	criteriaSetup: AdvancementCriteria.() -> Unit,
) = registerAdvancementEvent(
	OopConstants.eventTagNameForItem(event, itemName),
	OopConstants.eventHandlerPrefixForItem(event, itemName),
	OopConstants.advancementNameForItem(event, itemName),
	OopConstants.dispatchFunctionNameForItem(event, itemName),
	block,
	criteriaSetup,
)

/** The function each death trigger item runs: one line per tracked selector calling its handlers, then `kill @s`. */
private fun DataPack.deathHandleFunction(ns: String) = state(deathHandleFunctions) { mutableMapOf() }.getOrPut(ns) {
	val handle = generatedFunction(OopConstants.deathHandleFunction, ns) { kill(self()) } as Function
	tick(OopConstants.deathDispatcherFunction, ns) {
		execute {
			asTarget(allEntities { type = EntityTypes.ITEM })
			ifCondition {
				items(self(), CONTENTS, Items.STRUCTURE_VOID.predicate {
					buildPartial(ItemComponentTypes.CUSTOM_DATA) { put(OopConstants.deathTriggerKey, NbtByte(1)) }
				})
			}
			at(self())
			run(handle)
		}
	}
	handle
}

/** Drops the type's vanilla loot plus a structure void carrying the trigger key and the dying entity's `Tags`. */
private fun DataPack.deathLootTable(type: String) = OopConstants.deathTriggerLootTable(type).also { name ->
	if (lootTables.any { it.fileName == name }) return@also
	lootTable(name) {
		if (LootTables.Entities.entries.any { it.name.equals(type, ignoreCase = true) }) pool {
			entries = listOf(NestedLootTable(value = listOf(LootTableArgument("entities/$type"))))
		}
		pool {
			entries = listOf(
				Item(
					name = Items.STRUCTURE_VOID,
					modifier = ItemModifier(
						modifiers = listOf(
							SetCustomData(tag = nbt { put(OopConstants.deathTriggerKey, NbtByte(1)) }),
							CopyCustomData(
								source = CopyNbtContext(Source.THIS),
								ops = listOf(CopyNbtOperation(CopyCustomDataOperationType.REPLACE, "Tags", "tags")),
							),
						)
					)
				)
			)
		}
	}
}

private fun DataPack.registerDeathEvent(entity: Entity, ns: String, block: Function.() -> Unit) {
	require(!entity.isPlayer) { "onDeath doesn't work on players, they have no death loot table." }
	val type = requireNotNull((entity.type as? ResourceLocationArgument)?.name?.lowercase()) {
		"onDeath needs an entity with a type, the death trigger is dropped through the loot table of that type."
	}

	val key = generatedFunctionName(OopConstants.deathTriggerKey, listOf(entity.asSelector(limitToOne = false).asString()))
	addHandler(key, ns, OopConstants.eventHandlerPrefix(OopConstants.deathEvent), block)
	if (!state(trackedDeaths) { mutableSetOf() }.add("$ns:$key")) return

	val lootTableId = "$name:${deathLootTable(type)}"
	tick(OopConstants.deathTrackerFunctionName(key), ns) {
		execute {
			asTarget(entity.asSelector(limitToOne = false) { tag = !key })
			run {
				tag(self()) { add(key) }
				data(self()) { modify("DeathLootTable", lootTableId) }
			}
		}
	}

	val handle = deathHandleFunction(ns)
	val call = Function("", ns, datapack = this).apply {
		execute {
			ifCondition { items(self(), CONTENTS, itemPredicate { buildPartial(ItemComponentTypes.CUSTOM_DATA) { put("tags", nbtListOf(key)) } }) }
			run { functionCommand(FunctionTagArgument(key, ns)) }
		}
	}.lines
	handle.lines.addAll(handle.lines.size - 1, call)
}

private fun DataPack.hasAdvancement(fileName: String) = advancements.any { it.fileName == fileName }

context(dp: DataPack)
fun Player.onBlockUse(block: Function.(Player) -> Unit) = advancementEvent(OopConstants.blockUseEvent, block) {
	anyBlockUse("any_block_use")
}

context(dp: DataPack)
fun Player.onBredAnimals(block: Function.(Player) -> Unit) = advancementEvent(OopConstants.bredAnimalsEvent, block) {
	bredAnimals("bred_animals")
}

context(dp: DataPack)
fun Player.onBrewedPotion(block: Function.(Player) -> Unit) = advancementEvent(OopConstants.brewedPotionEvent, block) {
	brewedPotion("brewed_potion")
}

context(dp: DataPack)
fun Player.onChangeDimension(block: Function.(Player) -> Unit) = advancementEvent(OopConstants.changeDimensionEvent, block) {
	changedDimension("changed_dimension")
}

context(dp: DataPack)
fun Player.onConsumeItem(block: Function.(Player) -> Unit) = advancementEvent(OopConstants.consumeItemEvent, block) {
	consumeItem("consume_item")
}

context(dp: DataPack)
fun Player.onConsumeItem(item: ItemArgument, block: Function.(Player) -> Unit) =
	advancementEventForItem(OopConstants.consumeItemEvent, item.name.lowercase(), block) {
		consumeItem("consume_item", item)
	}

context(dp: DataPack)
fun Player.onEffectsChanged(block: Function.(Player) -> Unit) = advancementEvent(OopConstants.effectsChangedEvent, block) {
	effectsChanged("effects_changed")
}

context(dp: DataPack)
fun Player.onEnchantItem(block: Function.(Player) -> Unit) = advancementEvent(OopConstants.enchantItemEvent, block) {
	enchantedItem("enchanted_item")
}

context(dp: DataPack)
fun Player.onEntityHurtPlayer(block: Function.(Player) -> Unit) = advancementEvent(OopConstants.entityHurtPlayerEvent, block) {
	entityHurtPlayer("entity_hurt_player")
}

context(dp: DataPack)
fun Player.onFallFromHeight(block: Function.(Player) -> Unit) = advancementEvent(OopConstants.fallFromHeightEvent, block) {
	fallFromHeight("fall_from_height")
}

context(dp: DataPack)
fun Player.onFilledBucket(block: Function.(Player) -> Unit) = advancementEvent(OopConstants.filledBucketEvent, block) {
	filledBucket("filled_bucket")
}

context(dp: DataPack)
fun Player.onFishingRodHooked(block: Function.(Player) -> Unit) = advancementEvent(OopConstants.fishingRodHookedEvent, block) {
	fishingRodHooked("fishing_rod_hooked")
}

context(dp: DataPack)
fun Player.onHurtEntity(block: Function.(Player) -> Unit) = advancementEvent(OopConstants.hurtEntityEvent, block) {
	playerHurtEntity("player_hurt_entity")
}

context(dp: DataPack)
fun Player.onInteractWithEntity(block: Function.(Player) -> Unit) = advancementEvent(OopConstants.interactWithEntityEvent, block) {
	playerInteractedWithEntity("player_interacted_with_entity")
}

context(dp: DataPack)
fun Player.onInventoryChange(block: Function.(Player) -> Unit) = advancementEvent(OopConstants.inventoryChangeEvent, block) {
	inventoryChanged("inventory_changed")
}

context(dp: DataPack)
fun Player.onItemUsedOnBlock(block: Function.(Player) -> Unit) = advancementEvent(OopConstants.itemUsedOnBlockEvent, block) {
	itemUsedOnBlock("item_used_on_block")
}

context(dp: DataPack)
fun Player.onKill(block: Function.(Player) -> Unit) = advancementEvent(OopConstants.killEvent, block) {
	playerKilledEntity("kill")
}

context(dp: DataPack)
fun Player.onKilledByArrow(block: Function.(Player) -> Unit) = advancementEvent(OopConstants.killedByArrowEvent, block) {
	killedByArrow("killed_by_arrow")
}

context(dp: DataPack)
fun Player.onPlaceBlock(block: Function.(Player) -> Unit) = advancementEvent(OopConstants.placeBlockEvent, block) {
	placedBlock("placed_block")
}

context(dp: DataPack)
fun Player.onRecipeCrafted(recipe: RecipeArgument, block: Function.(Player) -> Unit) =
	advancementEventForItem(OopConstants.recipeCraftedEvent, recipe.name.lowercase(), block) {
		recipeCrafted("recipe_crafted", recipe)
	}

/**
 * Makes an item usable for [onRightClick]: a `consumable` that never finishes, with no animation, sound or particles.
 * Like eating, it slows the player down while they hold right click.
 */
fun ComponentsScope.rightClickable() =
	consumable(RIGHT_CLICK_SECONDS, ConsumeAnimation.NONE, SoundEvents.INTENTIONALLY_EMPTY, hasConsumeParticles = false)

/**
 * Runs [block] every tick while this player holds right click with [item]. The game only reports items used over time
 * (food, bow, shield...), so give the item [rightClickable] first: `Items.STICK { rightClickable() }`.
 */
context(dp: DataPack)
fun Player.onRightClick(item: ItemArgument, block: Function.(Player) -> Unit) =
	advancementEventForItem(OopConstants.rightClickEvent, item.name.lowercase(), block) {
		usingItem("use_item") { this.item = itemStackPredicate(item) }
	}

context(dp: DataPack)
fun Player.onShotCrossbow(block: Function.(Player) -> Unit) = advancementEvent(OopConstants.shotCrossbowEvent, block) {
	shotCrossbow("shot_crossbow")
}

context(dp: DataPack)
fun Player.onSleptInBed(block: Function.(Player) -> Unit) = advancementEvent(OopConstants.sleptInBedEvent, block) {
	sleptInBed("slept_in_bed")
}

context(dp: DataPack)
fun Player.onStartRiding(block: Function.(Player) -> Unit) = advancementEvent(OopConstants.startRidingEvent, block) {
	startedRiding("started_riding")
}

context(dp: DataPack)
fun Player.onTameAnimal(block: Function.(Player) -> Unit) = advancementEvent(OopConstants.tameAnimalEvent, block) {
	tameAnimal("tame_animal")
}

context(dp: DataPack)
fun Player.onTargetHit(block: Function.(Player) -> Unit) = advancementEvent(OopConstants.targetHitEvent, block) {
	targetHit("target_hit")
}

context(dp: DataPack)
fun Player.onTick(block: Function.(Player) -> Unit) = advancementEvent(OopConstants.tickEvent, block) {
	tick("tick")
}

context(dp: DataPack)
fun Player.onUsedEnderEye(block: Function.(Player) -> Unit) = advancementEvent(OopConstants.usedEnderEyeEvent, block) {
	usedEnderEye("used_ender_eye")
}

context(dp: DataPack)
fun Player.onUsedTotem(block: Function.(Player) -> Unit) = advancementEvent(OopConstants.usedTotemEvent, block) {
	usedTotem("used_totem")
}

context(dp: DataPack)
fun Entity.onDeath(block: Function.(Entity) -> Unit) {
	val self = this
	dp.registerDeathEvent(this, dp.name) { block(self) }
}

