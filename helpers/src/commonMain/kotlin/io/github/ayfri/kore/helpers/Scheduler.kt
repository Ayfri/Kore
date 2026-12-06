package io.github.ayfri.kore.helpers

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.arguments.numbers.TimeNumber
import io.github.ayfri.kore.arguments.types.resources.FunctionArgument
import io.github.ayfri.kore.commands.Command
import io.github.ayfri.kore.commands.function
import io.github.ayfri.kore.commands.schedule
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.functions.generatedFunction
import io.github.ayfri.kore.functions.generatedFunctionName
import io.github.ayfri.kore.functions.hashedGeneratedFunction
import io.github.ayfri.kore.functions.load

/**
 * Utilities to schedule and manage delayed or repeating tasks inside a DataPack.
 *
 * The scheduler system lets you schedule a single run after an optional `delay`,
 * or a repeating task using `period`. When a repeating schedule is required the
 * manager generates a wrapper function which re-schedules itself.
 *
 * Documentation: https://kore.ayfri.com/docs/helpers/scheduler
 *
 * @param function - The function to execute (can be an existing function reference or a generated function)
 * @param delay - Optional initial delay before first execution
 * @param period - Optional repeat period; when non-null the scheduler will repeat the execution at this interval
 */
data class Scheduler(
	/** The function to execute (can be an existing function reference or a generated function) */
	val function: FunctionArgument,
	/** Optional initial delay before first execution */
	var delay: TimeNumber? = null,
	/** Optional repeat period; when non-null the scheduler will repeat the execution at this interval */
	var period: TimeNumber? = null
) {
	/** The wrapper of a repeating task, which schedules itself again then calls [function]. */
	internal var generatedFunction: FunctionArgument? = null

	/**
	 * Generates the wrapper of a repeating task. Its `schedule ... replace` comes before the call to [function], so a task
	 * clearing its own schedule stays cleared, and a `return` in the task can't skip it.
	 */
	internal fun generateWrapper(dataPack: DataPack) {
		generatedFunction = period?.let { period ->
			dataPack.generatedFunction(generatedFunctionName("scheduler", listOf(function.asId(), period.asString()))) {
				schedule(this).replace(period)
				function(function)
			}
		}
	}

	/** Starts the task: calls it, or its wrapper when it repeats, after [delay] when set. */
	context(fn: Function)
	fun execute() {
		if (generatedFunction == null) generateWrapper(fn.datapack)
		val target = generatedFunction ?: function
		when (val delay = delay) {
			null -> fn.function(target)
			else -> fn.schedule(target).replace(delay)
		}
	}
}

/** Wraps a [Scheduler] to cancel it at runtime. */
data class UnScheduler(private val scheduler: Scheduler) {
	/** Emits `schedule clear` on the task, or its wrapper when it repeats. A task with neither delay nor period ran on load, there is nothing to clear. */
	context(fn: Function)
	fun execute() {
		val target = scheduler.generatedFunction ?: scheduler.function.takeIf { scheduler.delay != null } ?: return
		fn.schedule(target).clear()
	}
}

/**
 * Manages a collection of `Scheduler` instances for a given `DataPack`.
 *
 * Use the `schedulerManager` extension on `DataPack` to create and configure
 * schedulers. The manager will emit a `scheduler_setup` load function that
 * registers the configured schedules when the datapack is loaded.
 *
 * The manager supports adding schedulers by block (generating a function), by name/namespace or by `FunctionArgument`,
 * removing them before [run] writes the setup function, and cancelling them at runtime with [unSchedule].
 */
data class SchedulerManager(private val dp: DataPack) {
	/** When true the generated load function will include debug markers. */
	var debug = false

	/** The schedulers [run] starts on load. */
	val schedulers = mutableListOf<Scheduler>()

	private fun add(scheduler: Scheduler) = scheduler.also {
		it.generateWrapper(dp)
		schedulers += it
	}

	/**
	 * Add a scheduler backed by a newly generated function built from [block].
	 * The generated function is stored and scheduled according to [delay] and [period]. Returns the created [Scheduler].
	 */
	fun addScheduler(delay: TimeNumber? = null, period: TimeNumber? = null, block: Function.() -> Command) =
		add(Scheduler(dp.hashedGeneratedFunction("scheduler_task") { block() }, delay, period))

	/**
	 * Add a scheduler that references an existing function by name/namespace.
	 */
	fun addScheduler(
		function: String,
		namespace: String = dp.name,
		delay: TimeNumber? = null,
		period: TimeNumber? = null
	) = add(Scheduler(FunctionArgument(function, namespace), delay, period))

	/**
	 * Add a scheduler that references an existing [FunctionArgument].
	 */
	fun addScheduler(function: FunctionArgument, delay: TimeNumber? = null, period: TimeNumber? = null) =
		add(Scheduler(function, delay, period))

	/** Removes every scheduler, so [run] starts none. Only works before [run], which a `schedulerManager { }` block calls last. */
	fun clear() = schedulers.clear()

	/** Removes the schedulers calling [function], so [run] doesn't start them. Only works before [run]. */
	fun removeScheduler(function: FunctionArgument) = schedulers.removeAll { it.function.asId() == function.asId() }

	/** Removes the schedulers calling the function [function] of [namespace], so [run] doesn't start them. Only works before [run]. */
	fun removeScheduler(function: String, namespace: String = dp.name) = removeScheduler(FunctionArgument(function, namespace))

	/**
	 * Cancels the pending run of the scheduler calling [function], if any, with `schedule ... clear` in the current function.
	 */
	context(fn: Function)
	fun unSchedule(function: FunctionArgument) =
		schedulers.find { it.function.asId() == function.asId() }?.let { UnScheduler(it).execute() }

	/** Cancels the pending run of the scheduler calling the function [function] of [namespace], if any. */
	context(fn: Function)
	fun unSchedule(function: String, namespace: String = dp.name) = unSchedule(FunctionArgument(function, namespace))

	/** Cancels the pending run of every scheduler with a delay or a period, with `schedule ... clear` in the current function. */
	context(fn: Function)
	fun unScheduleAll() = schedulers.forEach { UnScheduler(it).execute() }

	/** Writes the `scheduler_setup` load function, starting every scheduler of [schedulers]. */
	fun run() = dp.load("scheduler_setup") {
		if (debug) startDebug()
		schedulers.forEach { it.execute() }
	}
}

/** Returns a scheduler manager bound to this datapack. */
fun DataPack.schedulerManager() = SchedulerManager(this)

/**
 * Create and configure a `SchedulerManager` for this `DataPack` and immediately emit its setup function into the datapack load tag.
 * Documentation: https://kore.ayfri.com/docs/helpers/scheduler
 *
 * Example:
 * ```kotlin
 * datapack {
 *     schedulerManager {
 *         addScheduler(period = 3.seconds) {
 *             say("Hello")
 *         }
 *     }
 * }
 * ```
 */
fun DataPack.schedulerManager(block: SchedulerManager.() -> Unit) = SchedulerManager(this).apply(block).run()
