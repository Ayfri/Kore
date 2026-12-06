package io.github.ayfri.kore.items

import io.github.ayfri.kore.arguments.chatcomponents.ChatComponents
import io.github.ayfri.kore.arguments.colors.Color
import io.github.ayfri.kore.arguments.components.Components
import io.github.ayfri.kore.arguments.components.item.CustomNameComponent
import io.github.ayfri.kore.arguments.maths.Vec3
import io.github.ayfri.kore.arguments.maths.vec3
import io.github.ayfri.kore.commands.summon
import io.github.ayfri.kore.data.item.ItemStack
import io.github.ayfri.kore.entities.summon.ItemEntitySummonData
import io.github.ayfri.kore.entities.summon.customName
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.generated.EntityTypes
import io.github.ayfri.kore.generated.ItemComponentTypes
import io.github.ayfri.kore.utils.nbt
import io.github.ayfri.kore.utils.set
import net.benwoodworth.knbt.NbtCompoundBuilder

/**
 * Builds the `{id, count?, components?}` compound Minecraft expects wherever an item stack lives in NBT: the `Item`
 * tag of an item entity, a container's `Items` entries, or a `data modify ... set value` target.
 *
 * @param components Components written into the compound, defaulting to the stack's own ones. Empty components are
 * omitted entirely, matching how vanilla serializes a stack with no component patch.
 */
fun ItemStack.toNbt(components: Components? = this.components) = nbt {
	this["id"] = id
	this@toNbt.count?.let { this["count"] = it.toInt() }
	if (components != null && components.components.isNotEmpty()) {
		this["components"] = components.asNbt()
	}
}

/**
 * Summons this stack as a `minecraft:item` entity at [position], `~ ~ ~` by default. The `Item` compound uses the post-1.20.5 shape (`id`, optional
 * `count`, optional `components` as NBT compound). Entity-only tags are written on the root compound, not inside
 * `Item`.
 *
 * Configure spawn behavior in [configure] on [ItemEntitySummonData] (for example `tags = listOf("shop")`).
 *
 * @param extraEntityNbt Applied last so callers can set any other entity tags (for example `UUID`, `Air`, modded data).
 */
context(fn: Function)
fun ItemStack.summon(
	position: Vec3 = vec3(),
	extraEntityNbt: (NbtCompoundBuilder.() -> Unit)? = null,
	configure: ItemEntitySummonData.() -> Unit = {},
) = fn.summon(EntityTypes.ITEM, position) {
	val opts = ItemEntitySummonData().apply(configure)
	if (opts.showcase) {
		if (opts.pickupDelay == null) opts.pickupDelay = 32767.toShort()
		if (opts.age == null) opts.age = (-32768).toShort()
		if (opts.invulnerable == null) opts.invulnerable = true
		if (opts.noGravity == null) opts.noGravity = true
	}

	val effectiveComponents = components ?: Components()
	if (opts.showcase && opts.customName == null) {
		opts.customName =
			(effectiveComponents[ItemComponentTypes.CUSTOM_NAME.name.lowercase()] as? CustomNameComponent)?.component
	}
	if (opts.customName != null && opts.customNameVisible == null) opts.customNameVisible = true

	opts.toNbt().forEach { (key, value) -> this[key] = value }
	this["Item"] = toNbt(effectiveComponents)

	extraEntityNbt?.invoke(this)
}

context(fn: Function)
fun ItemStack.summon(
	customName: ChatComponents,
	visible: Boolean = true,
	extraEntityNbt: (NbtCompoundBuilder.() -> Unit)? = null
) =
	summon(vec3(), extraEntityNbt) {
		this.customName = customName
		customNameVisible = visible
	}

context(fn: Function)
fun ItemStack.summon(
	text: String,
	color: Color,
	visible: Boolean = true,
	extraEntityNbt: (NbtCompoundBuilder.() -> Unit)? = null
) =
	summon(vec3(), extraEntityNbt) {
		customName(text, color)
		customNameVisible = visible
	}
