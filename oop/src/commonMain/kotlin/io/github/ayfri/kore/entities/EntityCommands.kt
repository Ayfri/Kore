package io.github.ayfri.kore.entities

import io.github.ayfri.kore.arguments.chatcomponents.ChatComponents
import io.github.ayfri.kore.arguments.chatcomponents.textComponent
import io.github.ayfri.kore.arguments.enums.Gamemode
import io.github.ayfri.kore.arguments.enums.SwingAnimationType
import io.github.ayfri.kore.arguments.maths.Vec3
import io.github.ayfri.kore.arguments.numbers.TimeNumber
import io.github.ayfri.kore.arguments.numbers.Xp
import io.github.ayfri.kore.arguments.types.EntityArgument
import io.github.ayfri.kore.arguments.types.literals.self
import io.github.ayfri.kore.arguments.types.resources.ItemArgument
import io.github.ayfri.kore.commands.*
import io.github.ayfri.kore.commands.execute.execute
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.generated.arguments.types.DamageTypeArgument
import io.github.ayfri.kore.generated.arguments.types.SoundEventArgument

context(fn: Function)
fun Entity.addTag(tag: String) = fn.tag(asArgument()) { add(tag) }

context(fn: Function)
fun Entity.clearItems(item: ItemArgument? = null, maxCount: Int? = null) = fn.clear(asArgument(), item, maxCount)

/** Runs [command] on this entity, for a command taking a single target: each of several entities runs it on itself. */
context(fn: Function)
private fun Entity.runOnEach(command: Function.(target: EntityArgument) -> Command) =
	if (limitToOne) fn.command(asArgument())
	else fn.execute {
		asTarget(asArgument())
		run { command(self()) }
	}

/** Damages the entity. `/damage` takes a single target, so each of several entities runs it on itself. */
context(fn: Function)
fun Entity.damage(amount: Float, damageType: DamageTypeArgument? = null) = runOnEach { damage(it, amount, damageType) }

/** Makes the entity leave its vehicle. `/ride` takes a single target, so each of several entities runs it on itself. */
context(fn: Function)
fun Entity.dismount() = runOnEach { rideDismount(it) }

context(fn: Function)
fun Entity.giveXp(amount: Xp) = fn.experience(asArgument()) { add(amount) }

context(fn: Function)
fun Entity.kill() = fn.kill(asArgument())

/** Makes the entity ride [vehicle], which must be a single entity. Each of several entities rides it from itself. */
context(fn: Function)
fun Entity.mount(vehicle: Entity): Command {
	vehicle.requireSingle("mount")
	return runOnEach { rideMount(it, vehicle.asArgument()) }
}

context(fn: Function)
fun Entity.playSound(
	sound: SoundEventArgument,
	source: PlaySoundMixer? = null,
	pos: Vec3? = null,
	volume: Double? = null,
	pitch: Double? = null
) =
	fn.playSound(sound, source, asArgument(), pos, volume, pitch)

context(fn: Function)
fun Entity.removeTag(tag: String) = fn.tag(asArgument()) { remove(tag) }

context(fn: Function)
fun Entity.sendMessage(message: ChatComponents) = fn.tellraw(asArgument(), message)

context(fn: Function)
fun Entity.sendMessage(message: String) = fn.tellraw(asArgument(), message)

context(fn: Function)
fun Entity.setGamemode(gamemode: Gamemode) = fn.gamemode(gamemode, asArgument())

context(fn: Function)
fun Entity.setXp(amount: Xp) = fn.experience(asArgument()) { set(amount) }

context(fn: Function)
fun Entity.showActionBar(message: ChatComponents) = fn.title(asArgument(), TitleLocation.ACTIONBAR, message)

context(fn: Function)
fun Entity.showActionBar(message: String) = showActionBar(textComponent(message))

context(fn: Function)
fun Entity.showTitle(title: ChatComponents, subtitle: ChatComponents? = null) {
	fn.title(asArgument(), TitleLocation.TITLE, title)
	if (subtitle != null) fn.title(asArgument(), TitleLocation.SUBTITLE, subtitle)
}

context(fn: Function)
fun Entity.showTitle(title: String, subtitle: String? = null) {
	showTitle(textComponent(title), subtitle?.let { textComponent(it) })
}

context(fn: Function)
fun Entity.swing(hand: SwingHand) = fn.swing(asArgument(), hand)

context(fn: Function)
fun Entity.swing(hand: SwingHand, animation: SwingAnimationType, duration: TimeNumber? = null) =
	fn.swing(asArgument(), hand, animation, duration)
