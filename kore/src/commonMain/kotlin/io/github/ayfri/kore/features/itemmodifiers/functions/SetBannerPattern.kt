package io.github.ayfri.kore.features.itemmodifiers.functions

import io.github.ayfri.kore.arguments.colors.FormattingColor
import io.github.ayfri.kore.data.item.BannerPattern
import io.github.ayfri.kore.features.itemmodifiers.ItemModifier
import io.github.ayfri.kore.features.predicates.conditions.PredicateCondition
import io.github.ayfri.kore.generated.arguments.types.BannerPatternArgument
import kotlinx.serialization.Serializable

/**
 * Sets or appends banner patterns on a banner item. Mirrors `minecraft:set_banner_pattern`.
 *
 * Docs: https://kore.ayfri.com/docs/data-driven/item-modifiers
 * See also: https://minecraft.wiki/w/Item_modifier
 *
 * @property append Whether the [patterns] go after the existing ones instead of replacing them. Always written, the game requires it.
 */
@Serializable
data class SetBannerPattern(
	override var condition: PredicateCondition? = null,
	var patterns: List<BannerPattern>,
	var append: Boolean = false,
) : ItemFunction()

/** Add a `set_banner_pattern` step, replacing the existing patterns unless [append] is `true`. */
fun ItemModifier.setBannerPattern(append: Boolean = false, patterns: MutableList<BannerPattern>.() -> Unit = {}) =
	SetBannerPattern(patterns = buildList(patterns), append = append).also { modifiers += it }

fun MutableList<BannerPattern>.bannerPattern(
	type: BannerPatternArgument,
	color: FormattingColor,
	block: BannerPattern.() -> Unit = {},
) = apply { add(BannerPattern(type, color).apply(block)) }
