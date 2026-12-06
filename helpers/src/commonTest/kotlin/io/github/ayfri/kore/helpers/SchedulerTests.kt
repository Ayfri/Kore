package io.github.ayfri.kore.helpers

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.arguments.numbers.seconds
import io.github.ayfri.kore.assertions.assertsIs
import io.github.ayfri.kore.commands.say
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.functions.Function
import io.kotest.core.spec.style.FunSpec

private fun Function.isSchedulerWrapper() = name.startsWith("scheduler_") && name != "scheduler_setup" && !name.startsWith("scheduler_task_")

fun DataPack.schedulerTest() {
	schedulerManager {
		debug = true

		addScheduler(1.2.seconds) {
			debug("Hello World deferred 1.2 second")
		}

		addScheduler(3.seconds, 1.2.seconds) {
			debug("Hello World deferred 3 seconds, repeating every 1.2 seconds")
		}

		addScheduler(8.seconds) {
			unScheduleAll()
			debug("Hello World deferred 8 seconds, cleared all schedulers")
		}
	}
}

class SchedulerTests : FunSpec({
	test("scheduler") {
		dataPack("helpers_tests") {
			schedulerTest()

			val tasks = generatedFunctions.filter { it.name.startsWith("scheduler_task_") }
			val wrapper = generatedFunctions.single { it.isSchedulerWrapper() }
			tasks.first { "cleared all schedulers" in it.toString() }.lines.take(2) assertsIs listOf(
				"schedule clear ${tasks.first { "deferred 1.2 second" in it.toString() }.asId()}",
				"schedule clear ${wrapper.asId()}",
			)
		}
	}

	test("repeating scheduler reschedules its wrapper before calling its task") {
		dataPack("scheduler_repeat") {
			schedulerManager {
				addScheduler(3.seconds, 1.seconds) { say("tick") }
			}

			val task = generatedFunctions.single { it.name.startsWith("scheduler_task_") }
			val wrapper = generatedFunctions.single { it.isSchedulerWrapper() }
			task.lines assertsIs listOf("say tick")
			wrapper.lines assertsIs listOf("schedule function ${wrapper.asId()} 1s replace", "function ${task.asId()}")
			generatedFunctions.single { it.name == "scheduler_setup" }.lines assertsIs listOf("schedule function ${wrapper.asId()} 3s replace")
		}
	}

	test("one-shot scheduler generates no wrapper") {
		dataPack("scheduler_once") {
			schedulerManager {
				addScheduler(3.seconds) { say("once") }
			}

			generatedFunctions.none { it.isSchedulerWrapper() } assertsIs true
		}
	}

	test("a task without delay is called from the setup function, not copied into it") {
		dataPack("scheduler_now") {
			schedulerManager {
				addScheduler { say("now") }
			}

			val task = generatedFunctions.single { it.name.startsWith("scheduler_task_") }
			generatedFunctions.single { it.name == "scheduler_setup" }.lines assertsIs listOf("function ${task.asId()}")
		}
	}

	test("removed schedulers are not started") {
		dataPack("scheduler_removed") {
			schedulerManager {
				addScheduler("kept", delay = 2.seconds)
				addScheduler("removed", delay = 2.seconds, period = 1.seconds)
				removeScheduler("removed")
			}

			generatedFunctions.single { it.name == "scheduler_setup" }.lines assertsIs listOf("schedule function scheduler_removed:kept 2s replace")
		}
	}
})
