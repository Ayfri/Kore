package io.github.ayfri.kore.validation.utils

/*
 * The reader of the `run_command` click events written inside the arguments of a command, and the predicates the resource scanner
 * shares with it. It goes away once the typed click events of the models validate themselves.
 */

/** The arguments that hold text components, which hold click events. */
internal val clickParsers = setOf(
	"minecraft:block_state",
	"minecraft:component",
	"minecraft:dialog",
	"minecraft:item_stack",
	"minecraft:nbt_compound_tag",
	"minecraft:nbt_tag",
	"minecraft:style",
)

/** What a player or the server stores in these is data of their own, not references of the pack. */
private val userDataKeys = setOf("components", "custom_data", "tag")

/** Whether an object with these `action` and `type` fields is a `run_command` click event or dialog action. */
internal fun isRunCommand(action: String?, type: String?) = action == "run_command" || type?.removePrefix("minecraft:") == "run_command"

/** Whether the subtree under [key] is user data, which isn't read. */
internal fun isUserData(key: String) = key.removePrefix("minecraft:") in userDataKeys

/** Whether the compound sits in user data or in the `data` of an entity, like a marker. */
internal val SnbtCompound.isUserData get() = path.any { it == "data" || isUserData(it) }

/**
 * The commands of the `run_command` click events and dialog actions written inline in [text], an argument of the [parser] in SNBT or
 * JSON, without their leading `/`. What only looks like one in the `data` of an entity, like a marker, or in an item component such
 * as `custom_data` is data and isn't read.
 * ```
 * clickCommands("minecraft:component", """{text:"x",click_event:{action:run_command,command:"/function v:a"}}""") // ["function v:a"]
 * clickCommands("minecraft:nbt_compound_tag", """{data:{event:{action:run_command,command:"/function v:a"}}}""") // []
 * ```
 */
internal fun clickCommands(parser: String, text: String): List<String> {
	if (parser !in clickParsers || "run_command" !in text) return emptyList()

	return snbtCompounds(text).filter { !it.isUserData && isRunCommand(it.values["action"], it.values["type"]) }
		.mapNotNull { it.values["command"]?.removePrefix("/") }
}
