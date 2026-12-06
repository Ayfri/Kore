package io.github.ayfri.kore

data object OopConstants {
	var advancementPrefix = "kore_oop"
	var namespace = "kore"

	var blockUseEvent = "on_block_use"
	var bredAnimalsEvent = "on_bred_animals"
	var brewedPotionEvent = "on_brewed_potion"
	var changeDimensionEvent = "on_change_dimension"
	var constantsObjective = "kore_constants"
	var consumeItemEvent = "on_consume_item"
	var dayStartEvent = "on_day_start"
	var deathEvent = "on_death"
	var deathDispatcherFunction = "kore_oop_death_dispatcher"
	var deathHandleFunction = "kore_oop_death_handle"
	var deathTriggerKey = "kore_oop_death"
	var effectsChangedEvent = "on_effects_changed"
	var enchantItemEvent = "on_enchant_item"
	var entityHurtPlayerEvent = "on_entity_hurt_player"
	var fallFromHeightEvent = "on_fall_from_height"
	var filledBucketEvent = "on_filled_bucket"
	var fishingRodHookedEvent = "on_fishing_rod_hooked"
	var hurtEntityEvent = "on_hurt_entity"
	var interactWithEntityEvent = "on_interact_with_entity"
	var intervalEvent = "on_interval"
	var inventoryChangeEvent = "on_inventory_change"
	var itemUsedOnBlockEvent = "on_item_used_on_block"
	var killEvent = "on_kill"
	var killedByArrowEvent = "on_killed_by_arrow"
	var lootTablePrefix = "kore_oop"
	var nightStartEvent = "on_night_start"
	var placeBlockEvent = "on_place_block"
	var rainStartEvent = "on_rain_start"
	var rainStopEvent = "on_rain_stop"
	var recipeCraftedEvent = "on_recipe_crafted"
	var rightClickEvent = "on_right_click"
	var shotCrossbowEvent = "on_shot_crossbow"
	var sleptInBedEvent = "on_slept_in_bed"
	var startRidingEvent = "on_start_riding"
	var stateHolder = "#game_state"
	var stateInitFunction = "kore_state_init"
	var stateObjective = "kore_state"
	var stateWhenHandlersTag = "state_when_handlers"
	var stringArgsRoot = "args"
	var stringCountMacroName = "kore_string_count"
	var stringFindMacroName = "kore_string_find"
	var stringFindStepMacroName = "kore_string_find_step"
	var stringHeapRoot = "heap"
	var stringJoinStepMacroName = "kore_string_join_step"
	var stringLengthHolder = "#kore_string_len"
	var stringLengthObjective = "kore_string_len"
	var stringListsRoot = "lists"
	var stringLowerMacroName = "kore_string_lower"
	var stringLowerStepMacroName = "kore_string_lower_step"
	var stringLowerTableMacroName = "kore_string_lower_table"
	var stringParseMacroName = "kore_string_parse"
	var stringRepeatMacroName = "kore_string_repeat"
	var stringRepeatStepMacroName = "kore_string_repeat_step"
	var stringReplaceMacroName = "kore_string_replace"
	var stringReplaceStepMacroName = "kore_string_replace_step"
	var stringReverseMacroName = "kore_string_reverse"
	var stringSplitStepMacroName = "kore_string_split_step"
	var stringStorageName = "memory"
	var stringStorageNamespace = "kore_string_lib"
	var stringSubstringMacroName = "kore_string_substring"
	var stringTablesRoot = "tables"
	var stringTmpRoot = "tmp"
	var stringToListMacroName = "kore_string_to_list"
	var stringToListStepMacroName = "kore_string_to_list_step"
	var stringToStringMacroName = "kore_string_to_string"
	var stringTrimEndMacroName = "kore_string_trim_end"
	var stringTrimEndStepMacroName = "kore_string_trim_end_step"
	var stringTrimStartMacroName = "kore_string_trim_start"
	var stringTrimStartStepMacroName = "kore_string_trim_start_step"

	/** SNBT escape sequences, not Kotlin ones: they are pasted verbatim inside the generated commands. */
	var stringTrimWhitespace = listOf(" ", "\\t", "\\n", "\\r")
	var stringUpperMacroName = "kore_string_upper"
	var stringUpperStepMacroName = "kore_string_upper_step"
	var stringUpperTableMacroName = "kore_string_upper_table"
	var tameAnimalEvent = "on_tame_animal"
	var targetHitEvent = "on_target_hit"
	var thunderStartEvent = "on_thunder_start"
	var thunderStopEvent = "on_thunder_stop"
	var tickEvent = "on_tick"
	var timeOfDayEvent = "on_time_of_day"
	var usedEnderEyeEvent = "on_used_ender_eye"
	var usedTotemEvent = "on_used_totem"
	var worldLoadEvent = "on_world_load"
	var worldStateInitFunction = "kore_world_init"
	var worldStateObjective = "kore_world"
	var worldTickEvent = "on_world_tick"

	fun advancementName(event: String) = "$advancementPrefix/$event"
	fun advancementNameForItem(event: String, itemName: String) = "$advancementPrefix/${event}_$itemName"
	@Deprecated(
		"Cooldowns are timers. Removed in the Kore releases for Minecraft 26.4 and later, 2.29 is the last version with it.",
		ReplaceWith("timerInitFunctionName(name)"),
	)
	fun cooldownInitFunctionName(name: String) = timerInitFunctionName(name)
	@Deprecated(
		"Cooldowns are timers. Removed in the Kore releases for Minecraft 26.4 and later, 2.29 is the last version with it.",
		ReplaceWith("timerReadyHandlerPrefix(name)"),
	)
	fun cooldownReadyHandlerPrefix(name: String) = timerReadyHandlerPrefix(name)
	@Deprecated(
		"Cooldowns are timers. Removed in the Kore releases for Minecraft 26.4 and later, 2.29 is the last version with it.",
		ReplaceWith("timerTickFunctionName(name)"),
	)
	fun cooldownTickFunctionName(name: String) = timerTickFunctionName(name)
	fun deathTrackerFunctionName(key: String) = "${key}_tracker"
	fun deathTriggerLootTable(entityTypeName: String) = "$lootTablePrefix/death_trigger_$entityTypeName"
	fun dispatchFunctionName(event: String) = "dispatch_$event"
	fun dispatchFunctionNameForItem(event: String, itemName: String) = "dispatch_${event}_$itemName"
	fun eventHandlerPrefix(event: String) = "${event}_handler"
	fun eventHandlerPrefixForItem(event: String, itemName: String) = "${event}_${itemName}_handler"

	fun eventTagName(event: String) = event
	fun eventTagNameForItem(event: String, itemName: String) = "${event}_$itemName"
	fun spawnerSpawnFunctionName(name: String) = "spawner_${name}_spawn"
	fun stateHandlerPrefix(stateName: String) = "state_${stateName}_handler"
	fun timerBarTickFunctionName(name: String) = "timer_${name}_bar_tick"
	fun timerCompleteFunctionPrefix(name: String) = "timer_${name}_complete"
	fun timerCompleteTagName(name: String) = "timer_${name}_on_complete"
	fun timerInitFunctionName(name: String) = "timer_${name}_init"
	fun timerReadyHandlerPrefix(name: String) = "timer_${name}_ready"
	fun timerTickFunctionName(name: String) = "timer_${name}_tick"
	fun worldEventTag(event: String, dimensionId: String?) =
		if (dimensionId == null) event else "${event}_${dimensionId.replace(Regex("[^a-z0-9_]"), "_")}"

	fun worldStateScore(tagName: String, suffix: String) = "#$tagName.$suffix"
}
