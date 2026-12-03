package io.github.ayfri.kore.commands

import io.github.ayfri.kore.arguments.types.EntityArgument
import io.github.ayfri.kore.arguments.types.literals.int
import io.github.ayfri.kore.arguments.types.literals.literal
import io.github.ayfri.kore.functions.Function

private const val DEFAULT_PORT = 25565

/**
 * Transfers [players] to another server at [hostname], optionally on [port]. The game reads [players] after a port, so its default
 * one is written when only they are given.
 *
 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/transfer)
 */
fun Function.transfer(hostname: String, port: Int? = null, players: EntityArgument? = null) =
	addLine(command("transfer", literal(hostname), int(port ?: players?.let { DEFAULT_PORT }), players))
