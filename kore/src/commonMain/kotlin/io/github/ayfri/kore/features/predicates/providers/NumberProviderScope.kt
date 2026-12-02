package io.github.ayfri.kore.features.predicates.providers

import kotlin.experimental.ExperimentalTypeInference
import kotlin.jvm.JvmName

/**
 * Builder scope for [context int providers][ContextIntProvider] and [context float providers][ContextFloatProvider], the
 * number pickers shared by the loot tables, the item modifiers, the predicates, the villager trades, the trade sets and
 * the `compute` command.
 *
 * Every provider builder (e.g. [constant], [uniform]) is an extension on this interface, so they only resolve inside a
 * block that actually accepts a context provider, such as `lootTable("...") { }` or `predicate("...") { }`, or inside
 * [numberProvider] to build one on its own. A builder
 * taking an `Int` or an int provider (`constant(1)`) builds an int provider, one taking a `Float` or a float provider
 * (`constant(1f)`) builds a float provider. A builder whose parameters are the same for both families has one name per
 * family: [intStorage] and [floatStorage], [intEnvironmentAttribute] and [floatEnvironmentAttribute], [intWeightedList]
 * and [floatWeightedList], [intNumberDispatcher] and [floatNumberDispatcher].
 *
 * A range given where one number is expected is a uniform draw (`rolls(1..3)`, `setCount(1..3)` write a `uniform`
 * provider), while a range given where a range is expected is the bounds it clamps or matches (`limitCount(1..32)`,
 * `intValueCheck(x, 0..10)`, `timeCheck`) and draws nothing.
 *
 * Minecraft Wiki: https://minecraft.wiki/w/Number_provider
 */
interface NumberProviderScope

/** The receiver of [numberProvider] and of the builders taking a provider lambda that have no scope of their own. */
internal object DefaultNumberProviderScope : NumberProviderScope

/**
 * Builds a context int provider outside of a block that gives the scope, to name it once and reuse it in several places.
 *
 * ```
 * val kills = numberProvider { min(score("kills", EntityTarget.TARGET_ENTITY), constant(10)) }
 * compute(self()) { kills * 2 }
 * ```
 */
@OptIn(ExperimentalTypeInference::class)
@OverloadResolutionByLambdaReturnType
fun numberProvider(block: NumberProviderScope.() -> ContextIntProvider) = DefaultNumberProviderScope.block()

/** Builds a context float provider outside of a block that gives the scope, see the int [numberProvider]. */
@OptIn(ExperimentalTypeInference::class)
@OverloadResolutionByLambdaReturnType
@JvmName("floatNumberProvider")
fun numberProvider(block: NumberProviderScope.() -> ContextFloatProvider) = DefaultNumberProviderScope.block()
