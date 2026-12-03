package io.github.ayfri.kore.commands

import io.github.ayfri.kore.arguments.Argument
import io.github.ayfri.kore.arguments.types.TestSelectorArgument
import io.github.ayfri.kore.arguments.types.literals.bool
import io.github.ayfri.kore.arguments.types.literals.int
import io.github.ayfri.kore.arguments.types.literals.literal
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.generated.arguments.types.TestInstanceArgument

private const val DEFAULT_SIZE = 5

/** The arguments of the `test run...` commands, one omitted before a given one being written with the default of the game. */
private fun runOptions(numberOfTimes: Int?, untilFailed: Boolean?, rotationSteps: Int? = null, testsPerRow: Int? = null): Array<Argument?> {
	val rotation = rotationSteps ?: 0.takeIf { testsPerRow != null }
	val haltOnFailure = untilFailed ?: false.takeIf { rotation != null }
	val times = numberOfTimes ?: 1.takeIf { haltOnFailure != null }

	return arrayOf(int(times), bool(haltOnFailure), int(rotation), int(testsPerRow))
}

/**
 * DSL scope for the `/test` command.
 *
 * `/test` manages and runs GameTests. Kore exposes the common commands for clearing, creating,
 * locating, running, and verifying tests.
 *
 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/test)
 */
class Test(val fn: Function) {

	/**
	 * Clears every test structure within [radius]. The default radius is 200 blocks.
	 *
	 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/test)
	 */
	fun clearAll(radius: Int? = null) =
		fn.addLine(command("test", literal("clearall"), int(radius)))

	/**
	 * Clears the test structures pointed at by the crosshair.
	 *
	 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/test)
	 */
	fun clearThat() =
		fn.addLine(command("test", literal("clearthat")))

	/**
	 * Clears all test structures within the default large radius.
	 *
	 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/test)
	 */
	fun clearThese() =
		fn.addLine(command("test", literal("clearthese")))

	/**
	 * Creates a test structure for [test]. Width defaults to 5, and height and depth default to
	 * width. The game reads the width alone or all three sides, so giving [height] or [depth] writes the three.
	 *
	 * ```
	 * create(TestInstances.ALWAYS_PASS, 10, 5) // test create minecraft:always_pass 10 5 10
	 * ```
	 *
	 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/test)
	 */
	fun create(
		test: TestInstanceArgument,
		width: Int? = null,
		height: Int? = null,
		depth: Int? = null,
	): Command {
		val side = width ?: (height ?: depth)?.let { DEFAULT_SIZE }
		val isBox = height != null || depth != null
		return fn.addLine(
			command("test", literal("create"), test, int(side), int(height ?: side.takeIf { isBox }), int(depth ?: side.takeIf { isBox }))
		)
	}

	/**
	 * Locates the loaded chunks that contain [selector].
	 *
	 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/test)
	 */
	fun locate(selector: TestSelectorArgument) =
		fn.addLine(command("test", literal("locate"), selector))

	/**
	 * Prints the local position helper for the block under the crosshair.
	 *
	 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/test)
	 */
	fun pos(variable: String? = null) =
		fn.addLine(command("test", literal("pos"), literal(variable)))

	/**
	 * Resets the closest test structure.
	 *
	 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/test)
	 */
	fun resetClosest() =
		fn.addLine(command("test", literal("resetclosest")))

	/**
	 * Resets the test structure pointed at by the crosshair.
	 *
	 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/test)
	 */
	fun resetThat() =
		fn.addLine(command("test", literal("resetthat")))

	/**
	 * Resets all test structures within the default radius.
	 *
	 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/test)
	 */
	fun resetThese() =
		fn.addLine(command("test", literal("resetthese")))

	/**
	 * Runs [selector] with the given repetition and layout options.
	 *
	 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/test)
	 */
	fun run(
		selector: TestSelectorArgument,
		numberOfTimes: Int? = null,
		untilFailed: Boolean? = null,
		rotationSteps: Int? = null,
		testsPerRow: Int? = null,
	) = fn.addLine(command("test", literal("run"), selector, *runOptions(numberOfTimes, untilFailed, rotationSteps, testsPerRow)))

	/**
	 * Runs the closest test, optionally repeating it.
	 *
	 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/test)
	 */
	fun runClosest(numberOfTimes: Int? = null, untilFailed: Boolean? = null) =
		fn.addLine(command("test", literal("runclosest"), *runOptions(numberOfTimes, untilFailed)))

	/**
	 * Runs the test under the crosshair, optionally repeating it and changing the layout.
	 *
	 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/test)
	 */
	fun runFailed(
		numberOfTimes: Int? = null,
		untilFailed: Boolean? = null,
		rotationSteps: Int? = null,
		testsPerRow: Int? = null,
	) = fn.addLine(command("test", literal("runfailed"), *runOptions(numberOfTimes, untilFailed, rotationSteps, testsPerRow)))

	/**
	 * Runs [selector] multiple times in the same batch.
	 *
	 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/test)
	 */
	fun runMultiple(selector: TestSelectorArgument, amount: Int? = null) =
		fn.addLine(command("test", literal("runmultiple"), selector, int(amount)))

	/**
	 * Runs the test under the crosshair multiple times.
	 *
	 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/test)
	 */
	fun runThat(numberOfTimes: Int? = null, untilFailed: Boolean? = null) =
		fn.addLine(command("test", literal("runthat"), *runOptions(numberOfTimes, untilFailed)))

	/**
	 * Runs all tests within the default radius multiple times.
	 *
	 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/test)
	 */
	fun runThese(numberOfTimes: Int? = null, untilFailed: Boolean? = null) =
		fn.addLine(command("test", literal("runthese"), *runOptions(numberOfTimes, untilFailed)))

	/**
	 * Stops all active tests.
	 *
	 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/test)
	 */
	fun stop() =
		fn.addLine(command("test", literal("stop")))

	/**
	 * Verifies every test matching [selector], use wildcards (`*`, `?`) to verify several at once.
	 *
	 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/test)
	 */
	fun verify(selector: TestSelectorArgument) =
		fn.addLine(command("test", literal("verify"), selector))

	/**
	 * Verifies the given [test].
	 *
	 * @see [Minecraft wiki](https://minecraft.wiki/w/Commands/test)
	 */
	fun verify(test: TestInstanceArgument) =
		fn.addLine(command("test", literal("verify"), test))
}

/** Opens the [Test] DSL. */
fun Function.test(block: Test.() -> Command) = Test(this).block()

/** Returns the reusable [Test] DSL. */
fun Function.test() = Test(this)
