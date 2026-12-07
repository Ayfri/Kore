package io.github.ayfri.kore.validation

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.arguments.types.literals.allPlayers
import io.github.ayfri.kore.arguments.types.resources.FunctionArgument
import io.github.ayfri.kore.commands.execute.execute
import io.github.ayfri.kore.commands.function
import io.github.ayfri.kore.commands.say
import io.github.ayfri.kore.configuration
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.exportAsStrings
import io.github.ayfri.kore.features.advancements.AdvancementReward
import io.github.ayfri.kore.features.advancements.advancement
import io.github.ayfri.kore.features.predicates.predicate
import io.github.ayfri.kore.features.tags.functionTag
import io.github.ayfri.kore.functions.function
import io.github.ayfri.kore.functions.generatedFunction
import io.github.ayfri.kore.functions.load
import io.github.ayfri.kore.functions.macro
import io.github.ayfri.kore.functions.tick
import io.github.ayfri.kore.generated.arguments.types.AdvancementArgument
import io.github.ayfri.kore.generated.arguments.types.LootTableArgument
import io.github.ayfri.kore.generated.arguments.types.RecipeArgument
import io.github.ayfri.kore.optimization.optimization
import io.github.ayfri.kore.utils.KoreLogger
import io.github.ayfri.kore.validation.checks.InvalidPathCheck
import io.github.ayfri.kore.validation.checks.MacroCheck
import io.github.ayfri.kore.validation.checks.UndefinedReferenceCheck
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

private fun DataPack.diagnostics() = validate().map(Diagnostic::toString)

private fun logged(block: () -> Unit): List<Pair<KoreLogger.Level, String>> {
	val previous = KoreLogger.handler
	val logs = mutableListOf<Pair<KoreLogger.Level, String>>()
	KoreLogger.handler = { level, message -> logs += level to message }
	try {
		block()
	} finally {
		KoreLogger.handler = previous
	}

	return logs
}

private object CrashingCheck : PackCheck {
	override val defaultSeverity = Severity.WARNING
	override val id = "crashing"

	override fun check(index: PackIndex): List<Diagnostic> = error("boom")
}

private object MixedCheck : PackCheck {
	override val defaultSeverity = Severity.WARNING
	override val id = "mixed"

	override fun check(index: PackIndex) = index.functions.flatMap {
		val location = DiagnosticLocation(it.id, ResourceKinds.FUNCTION)
		listOf(Diagnostic(this, location, "default"), Diagnostic(this, location, "remark", Severity.INFO))
	}
}

private object RemarkCheck : PackCheck {
	override val defaultSeverity = Severity.INFO
	override val id = "remark"

	override fun check(index: PackIndex) = index.functions.filter { it.id.endsWith(":x") }
		.map { Diagnostic(this, DiagnosticLocation(it.id, ResourceKinds.FUNCTION), "is a remark") }
}

private const val MACRO_WITHOUT_VARIABLE = "starts with `\$` but uses no `\$(variable)`, the game drops the whole function"
private const val REMARK = "[remark] function v:x: is a remark"

class ValidationTests : FunSpec({
	test("macro lines need a variable and a variable needs a macro line") {
		dataPack("v") {
			function("main") {
				addLine("\$say hi")
				addLine("say \$(x)")
				comment("\$(x)")
				addLine("say ${macro("n")}")
				addLine("\$say \$(y)")
			}
		}.diagnostics() shouldBe listOf(
			"[macro] function v:main, line 1: $MACRO_WITHOUT_VARIABLE",
			"[macro] function v:main, line 2: uses `\$(x)` but doesn't start with `\$`, the variable is written as plain text",
		)
	}

	test("a macro line is reported on its position in the function, indented or not") {
		dataPack("v") {
			function("a") {
				addLine("say ok")
				addBlankLine()
				addLine("  \$say hi")
			}
			function("b") { addLine("\$say hi") }
		}.diagnostics() shouldBe listOf(
			"[macro] function v:a, line 3: $MACRO_WITHOUT_VARIABLE",
			"[macro] function v:b, line 1: $MACRO_WITHOUT_VARIABLE",
		)
	}

	test("a namespace or a path with a character the game rejects is an error") {
		dataPack("v") {
			function("Bad Name") {}
			function("f", namespace = "Bad NS") {}
			function("f", directory = "sub\\dir") {}
			predicate("Bad Pred")
			functionTag("hooks", namespace = "Lib")
		}.diagnostics() shouldBe listOf(
			"[invalid-path] function v:Bad Name: path `Bad Name` has characters outside `a-z 0-9 _ . - /`, the game skips the file",
			"[invalid-path] function Bad NS:f: namespace `Bad NS` has characters outside `a-z 0-9 _ . -`, the game skips the file",
			"[invalid-path] predicate v:Bad Pred: path `Bad Pred` has characters outside `a-z 0-9 _ . - /`, the game skips the file",
			"[invalid-path] tags/function Lib:hooks: namespace `Lib` has characters outside `a-z 0-9 _ . -`, the game skips the file",
		)
	}

	test("every problem is a warning by default, so the pack is still written") {
		val pack = dataPack("v") {
			function("Bad Name") {}
			function("main") { addLine("\$say hi") }
		}

		pack.validate().map { it.severity } shouldBe listOf(Severity.WARNING, Severity.WARNING)
		logged { pack.runValidation() }.map { it.first } shouldBe listOf(KoreLogger.Level.WARN, KoreLogger.Level.WARN)
	}

	test("in the error mode, errors are logged then thrown, a disabled validation throws nothing") {
		val pack = dataPack("v") {
			function("Bad Name") {}
			function("main") { addLine("\$say hi") }
			configuration { validation { mode = Severity.ERROR } }
		}

		lateinit var exception: PackValidationException
		val logs = logged { exception = shouldThrow<PackValidationException> { pack.runValidation() } }
		logs.map { it.first } shouldBe listOf(KoreLogger.Level.ERROR, KoreLogger.Level.ERROR)
		logs[0].second shouldContain "[invalid-path] function v:Bad Name"
		logs[1].second shouldContain "[macro] function v:main, line 1"
		exception.packName shouldBe "v"
		exception.diagnostics shouldBe pack.validate()
		exception.message!! shouldContain "failed validation with 2 error(s), logged above"

		pack.configuration.validation.enabled = false
		pack.runValidation()
		pack.validate().size shouldBe 2
	}

	test("a check is removed, its severity changed, a custom one added") {
		val custom = object : PackCheck {
			override val defaultSeverity = Severity.ERROR
			override val id = "custom"
			override fun check(index: PackIndex) = index.functions.map {
				Diagnostic(this, DiagnosticLocation(it.id, ResourceKinds.FUNCTION), "is not allowed")
			}
		}

		val pack = dataPack("v") {
			function("Bad Name") {}
			configuration {
				validation {
					mode = Severity.ERROR
					this -= InvalidPathCheck
				}
			}
		}
		pack.runValidation()
		pack.diagnostics().shouldBeEmpty()

		pack.configuration.validation += custom
		pack.diagnostics() shouldBe listOf("[custom] function v:Bad Name: is not allowed")
		shouldThrow<PackValidationException> { pack.runValidation() }.diagnostics.map { it.check } shouldBe listOf(custom)

		pack.configuration.validation[custom] = Severity.WARNING
		logged { pack.runValidation() } shouldBe listOf(KoreLogger.Level.WARN to "[custom] function v:Bad Name: is not allowed")
	}

	test("a check at OFF doesn't run, and the mode of an opt-in check is the severity of the diagnostics it gives no severity") {
		val optIn = object : PackCheck {
			var runs = 0
			override val defaultSeverity = Severity.OFF
			override val id = "opt-in"
			override fun check(index: PackIndex): List<Diagnostic> {
				runs++
				val location = DiagnosticLocation("v:main", ResourceKinds.FUNCTION)
				return listOf(Diagnostic(this, location, "default"), Diagnostic(this, location, "remark", Severity.INFO))
			}
		}
		val files = mapOf("data/v/function/main.mcfunction" to "say hi")
		fun run(block: Validation.() -> Unit) = Validation.validatePack(files) {
			this += optIn
			block()
		}.filter { it.check == optIn }.map { it.severity }

		run {} shouldBe emptyList()
		optIn.runs shouldBe 0
		run { this[optIn] = Severity.ERROR } shouldBe listOf(Severity.ERROR, Severity.INFO)
		run { this[optIn] = Severity.WARNING } shouldBe listOf(Severity.WARNING, Severity.INFO)
		run { this[optIn] = Severity.OFF } shouldBe emptyList()
		optIn.runs shouldBe 2

		Validation.validatePack(mapOf("data/v/function/main.mcfunction" to "\$say hi")) { this[MacroCheck] = Severity.OFF }.shouldBeEmpty()
	}

	test("the lines after an unconditional return are reported once, on the first of them") {
		dataPack("v") {
			function("early_return") {
				say("before")
				addLine("return 1")
				comment("note")
				say("after")
				say("last")
			}
			function("one_line") {
				addLine("return")
				say("after")
			}
			function("conditional_return") {
				addLine("execute if score @s obj matches 1 run return 1")
				say("after")
			}
			function("continued_return") {
				addLine("execute if score @s obj matches 1 run \\")
				addLine("return 1")
				say("after")
			}
		}.diagnostics().filter { it.startsWith("[unreachable-code]") } shouldBe listOf(
			"[unreachable-code] function v:early_return, line 4: never runs, nor the 1 line(s) after it, as it comes after `return 1`",
			"[unreachable-code] function v:one_line, line 2: never runs, as it comes after `return`",
		)
	}

	test("a check is never registered twice") {
		val validation = Validation()
		val count = validation.checks.size
		validation += MacroCheck
		validation += RemarkCheck
		validation += RemarkCheck
		validation.checks.size shouldBe count + 1
	}

	test("only an error fails the build, the other severities are logged") {
		val pack = dataPack("v") {
			function("x") {}
			function("main") { addLine("\$say hi") }
			configuration {
				validation {
					mode = Severity.ERROR
					this += RemarkCheck
					this[MacroCheck] = Severity.WARNING
					this[RemarkCheck] = Severity.INFO
				}
			}
		}

		logged { pack.runValidation() } shouldBe listOf(
			KoreLogger.Level.WARN to "[macro] function v:main, line 1: $MACRO_WITHOUT_VARIABLE",
			KoreLogger.Level.INFO to REMARK,
		)
	}

	test("a line is reported at its number in the written file, the header of a generated function included") {
		dataPack("v") {
			configuration { generateCommentOfGeneratedFunctionCall = true }
			function("main") { addLine("function v:generated_scopes/g") }
			generatedFunction("g") { addLine("\$say hi") }
		}.diagnostics() shouldBe listOf("[macro] function v:generated_scopes/g, line 2: $MACRO_WITHOUT_VARIABLE")
	}

	test("the line above a diagnostic can ignore it by check id, and only that line") {
		dataPack("v") {
			function("main") {
				comment("kore:ignore macro")
				addLine("\$say a")
				addLine("\$say b")
				comment("kore:ignore undefined-reference, macro")
				addLine("\$say c")
				comment("kore:ignore undefined-reference")
				addLine("\$say d")
			}
		}.diagnostics() shouldBe listOf(
			"[macro] function v:main, line 3: $MACRO_WITHOUT_VARIABLE",
			"[macro] function v:main, line 7: $MACRO_WITHOUT_VARIABLE",
		)
	}

	test("the first line of a function can ignore checks for the whole function and no other") {
		dataPack("v") {
			function("legacy") {
				comment("kore:ignore-file macro")
				addLine("\$say a")
				addLine("say \$(x)")
			}
			function("main") { addLine("\$say b") }
		}.diagnostics() shouldBe listOf("[macro] function v:main, line 1: $MACRO_WITHOUT_VARIABLE")
	}

	test("ignore-file works after leading comments, and not after a command") {
		dataPack("v") {
			function("documented") {
				comment("Written by hand")
				comment("kore:ignore-file macro")
				addLine("\$say a")
			}
			function("late") {
				addLine("say a")
				comment("kore:ignore-file macro")
				addLine("\$say b")
			}
		}.diagnostics() shouldBe listOf("[macro] function v:late, line 3: $MACRO_WITHOUT_VARIABLE")
	}

	test("ignore-file works after blank lines and indented comments") {
		dataPack("v") {
			function("spaced") {
				addBlankLine()
				addLine("  # kore:ignore-file macro")
				addLine("\$say a")
			}
		}.diagnostics().shouldBeEmpty()
	}

	test("suppress on several resources writing one path adds up") {
		dataPack("v") {
			function("same") {
				suppress(MacroCheck)
				addLine("\$say a")
				addLine("function v:missing")
			}
			function("same") {
				suppress(UndefinedReferenceCheck)
				addLine("\$say a")
				addLine("function v:missing")
			}
		}.diagnostics().shouldBeEmpty()
	}

	test("ignore-file works after the start marker of a debug function") {
		dataPack("v") {
			function("traced") {
				startDebug()
				comment("kore:ignore-file macro")
				addLine("\$say a")
			}
		}.diagnostics().shouldBeEmpty()
	}

	test("suppress on generated functions merged into one adds up") {
		dataPack("v") {
			generatedFunction("g") {
				suppress(MacroCheck)
				addLine("\$say a")
				addLine("function v:missing")
			}
			generatedFunction("g") {
				suppress(UndefinedReferenceCheck)
				addLine("\$say a")
				addLine("function v:missing")
			}
		}.diagnostics().shouldBeEmpty()
	}

	test("a check that throws is one warning that no severity override promotes, and the other checks still run") {
		val pack = dataPack("v") {
			function("main") { addLine("\$say hi") }
			configuration {
				validation {
					this += CrashingCheck
					this[CrashingCheck] = Severity.ERROR
				}
			}
		}

		pack.diagnostics() shouldBe listOf(
			"[macro] function v:main, line 1: $MACRO_WITHOUT_VARIABLE",
			"[crashing] file pack.mcmeta: check crashed: boom",
		)
		pack.validate().last().severity shouldBe Severity.WARNING
	}

	test("a severity override only replaces the diagnostics that carry the default severity of the check") {
		val pack = dataPack("v") {
			function("main") {}
			configuration {
				validation {
					this += MixedCheck
					this[MixedCheck] = Severity.ERROR
				}
			}
		}

		pack.validate().map { it.severity to it.message } shouldBe listOf(Severity.ERROR to "default", Severity.INFO to "remark")
	}

	test("suppress silences a check for the file of one resource only, in a function and a generated function with a header") {
		dataPack("v") {
			configuration { generateCommentOfGeneratedFunctionCall = true }
			function("main") {
				suppress(MacroCheck)
				addLine("\$say a")
				addLine("function v:generated_scopes/g")
				addLine("function v:generated_scopes/h")
			}
			function("other") { addLine("\$say b") }
			generatedFunction("g") {
				suppress(MacroCheck)
				addLine("\$say c")
			}
			generatedFunction("h") { addLine("\$say d") }
			advancement("orphan") {
				suppress(UndefinedReferenceCheck)
				parent = AdvancementArgument("typo", "v")
			}
			advancement("other_orphan") { parent = AdvancementArgument("typo", "v") }
		}.diagnostics() shouldBe listOf(
			"[macro] function v:other, line 1: $MACRO_WITHOUT_VARIABLE",
			"[macro] function v:generated_scopes/h, line 2: $MACRO_WITHOUT_VARIABLE",
			"[undefined-reference] advancement v:other_orphan: uses the advancement `v:typo`, which the pack never defines",
		)
	}

	test("a call to a function the pack never defines is an error, and validating twice gives the same result") {
		val pack = dataPack("v") { function("main") { function("missing") } }

		pack.diagnostics() shouldBe listOf("[undefined-reference] function v:main, line 1: calls `v:missing`, which the pack never defines")
		pack.validate() shouldBe pack.validate()
	}

	test("other namespaces, minecraft and macro ids are not checked, in click events either") {
		dataPack("v") {
			function("main") {
				function("other:x")
				function("minecraft:x")
				addLine("\$function v:\$(f)")
				addLine("""tellraw @a {"text":"x","click_event":{"action":"run_command","command":"/function other:nope"}}""")
			}
		}.diagnostics().shouldBeEmpty()
	}

	test("a namespace with only tags is not owned, so its functions are not checked") {
		dataPack("v") {
			functionTag("hooks", namespace = "lib")
			function("main") { function("lib:api") }
		}.diagnostics().shouldBeEmpty()
	}

	test("externalNamespaces removes a namespace from the ones owned") {
		dataPack("v") {
			function("main") { function("missing") }
			configuration { validation { externalNamespaces += "v" } }
		}.diagnostics().shouldBeEmpty()
	}

	test("calls are found through execute run, return run, schedule, if function and a function tag, in line order") {
		dataPack("v") {
			function("main") {
				addLine("execute as @a run function v:a")
				addLine("schedule function v:c 1t")
				addLine("execute if function v:d run say hi")
				addLine("function #v:e")
				addLine("return run function v:b")
			}
		}.diagnostics() shouldBe listOf(
			"[undefined-reference] function v:main, line 1: calls `v:a`, which the pack never defines",
			"[undefined-reference] function v:main, line 2: calls `v:c`, which the pack never defines",
			"[undefined-reference] function v:main, line 3: calls `v:d`, which the pack never defines",
			"[undefined-reference] function v:main, line 4: uses the function tag `#v:e`, which the pack never defines",
			"[undefined-reference] function v:main, line 5: calls `v:b`, which the pack never defines",
		)
	}

	test("a function defined later or generated is defined") {
		dataPack("v") {
			function("main") {
				function("later")
				addLine("function v:generated_scopes/g")
			}
			function("later") {}
			generatedFunction("g") { addLine("say hi") }
		}.diagnostics().shouldBeEmpty()
	}

	test("a predicate, a loot table or an item modifier the pack never defines is an error") {
		fun pack(withPredicate: Boolean) = dataPack("v") {
			if (withPredicate) predicate("p")
			function("main") {
				addLine("execute if predicate v:p run say hi")
				addLine("loot give @s loot v:t")
				addLine("item modify entity @s weapon.mainhand v:m")
			}
		}

		pack(withPredicate = false).diagnostics() shouldBe listOf(
			"[undefined-reference] function v:main, line 1: uses the predicate `v:p`, which the pack never defines",
			"[undefined-reference] function v:main, line 2: uses the loot table `v:t`, which the pack never defines",
			"[undefined-reference] function v:main, line 3: uses the item modifier `v:m`, which the pack never defines",
		)
		pack(withPredicate = true).diagnostics().size shouldBe 2
	}

	test("a macro function called with a literal compound lacking a variable is an error") {
		dataPack("v") {
			function("f") { addLine("\$say \$(a) \$(b)") }
			function("main") {
				addLine("function v:f {a:1}")
				addLine("function v:f {a:1,b:\"x y\"}")
				addLine("function v:f with storage v:s")
				addLine("function v:f {\"a\":1,b:2}")
				addLine("function v:f {}")
				addLine("\$function v:f {a:1,\$(k):2}")
			}
		}.diagnostics() shouldBe listOf(
			"[macro] function v:main, line 1: calls `v:f` without `b`, the call does nothing",
			"[macro] function v:main, line 5: calls `v:f` without `a`, `b`, the call does nothing",
		)
	}

	test("a macro function called without arguments is an error, a plain function isn't") {
		dataPack("v") {
			function("f") { addLine("\$say \$(a)") }
			function("plain") { say("hi") }
			function("main") {
				addLine("function v:f")
				addLine("execute if function v:f run say hi")
				addLine("schedule function v:f 1t")
				addLine("function v:f with storage v:s")
				addLine("function v:plain")
				addLine("""tellraw @a {"text":"x","click_event":{"action":"run_command","command":"/function v:f"}}""")
			}
		}.diagnostics() shouldBe listOf(
			"[macro] function v:main, line 1: calls the macro function `v:f` without arguments, the call fails",
			"[macro] function v:main, line 2: calls the macro function `v:f` without arguments, the call fails",
			"[macro] function v:main, line 3: calls the macro function `v:f` without arguments, the call fails",
			"[macro] function v:main, line 6: calls the macro function `v:f` without arguments, the call fails",
		)
	}

	test("a macro function in the load or tick tag is an error, a plain one isn't") {
		dataPack("v") {
			load("boot") { addLine("\$say \$(a)") }
			load("fine") { say("hi") }
			tick("loop") { addLine("\$say \$(b)") }
		}.diagnostics() shouldBe listOf(
			"[macro] tags/function minecraft:load: `#minecraft:load` runs the macro function `v:generated_scopes/boot` without arguments, the call fails",
			"[macro] tags/function minecraft:tick: `#minecraft:tick` runs the macro function `v:generated_scopes/loop` without arguments, the call fails",
		)
	}

	test("a function tag called without arguments reports the macro functions it lists, nested tags and cycles included") {
		dataPack("v") {
			function("f") { addLine("\$say \$(a)") }
			function("g") { addLine("\$say \$(b)") }
			function("plain") { say("hi") }
			functionTag("inner") { add("g", "v") }
			functionTag("outer") {
				add("f", "v")
				add("plain", "v")
				add("outer", "v", tag = true)
				add("inner", "v", tag = true)
			}
			function("main") {
				addLine("function #v:outer")
				addLine("execute if function #v:outer run say hi")
				addLine("function #v:outer with storage v:s")
				addLine("function #v:outer {a:1}")
				addLine("function #v:inner with storage v:s")
			}
		}.diagnostics() shouldBe listOf(
			"[macro] function v:main, line 1: calls the macro function `v:f` of `#v:outer` without arguments, the call fails",
			"[macro] function v:main, line 1: calls the macro function `v:g` of `#v:outer` without arguments, the call fails",
			"[macro] function v:main, line 2: calls the macro function `v:f` of `#v:outer` without arguments, the call fails",
			"[macro] function v:main, line 2: calls the macro function `v:g` of `#v:outer` without arguments, the call fails",
		)
	}

	test("a function tag with a required function or tag entry that doesn't exist is an error, an optional one isn't") {
		dataPack("v") {
			function("ok") {}
			load { addLine("say hi") }
			tick { addLine("say hi") }
			functionTag("missing_entry") { add("nope", "v") }
			functionTag("optional") { add("nope", "v", required = false) }
			functionTag("inner") { add("nope2", "v") }
			functionTag("outer") { add("inner", "v", tag = true) }
			functionTag("ghost") { add("ghost_tag", "v", tag = true) }
			functionTag("good") { add("ok", "v") }
		}.diagnostics() shouldBe listOf(
			"[undefined-reference] tags/function v:missing_entry: calls `v:nope`, which the pack never defines",
			"[undefined-reference] tags/function v:inner: calls `v:nope2`, which the pack never defines",
			"[undefined-reference] tags/function v:ghost: uses the function tag `#v:ghost_tag`, which the pack never defines",
		)
	}

	test("an advancement pointing to a parent, function, loot table or recipe the pack never defines is an error") {
		dataPack("v") {
			advancement("root")
			advancement("child") { parent = AdvancementArgument("root", "v") }
			advancement("orphan") { parent = AdvancementArgument("typo", "v") }
			advancement("rewarded") {
				rewards = AdvancementReward(
					function = FunctionArgument("nofn", "v"),
					loot = listOf(LootTableArgument("l", "v"), LootTableArgument("chests/igloo_chest")),
					recipes = listOf(RecipeArgument("r", "v"), RecipeArgument("stick")),
				)
			}
		}.diagnostics() shouldBe listOf(
			"[undefined-reference] advancement v:orphan: uses the advancement `v:typo`, which the pack never defines",
			"[undefined-reference] advancement v:rewarded: calls `v:nofn`, which the pack never defines",
			"[undefined-reference] advancement v:rewarded: uses the loot table `v:l`, which the pack never defines",
			"[undefined-reference] advancement v:rewarded: uses the recipe `v:r`, which the pack never defines",
		)
	}

	test("exporting a pack throws with every error, before anything is written") {
		val pack = dataPack("v") {
			function("main") {
				function("one")
				function("two")
				addLine("\$say hi")
			}
			configuration { validation { mode = Severity.ERROR } }
		}

		shouldThrow<PackValidationException> { pack.exportAsStrings() }.diagnostics.map { it.message } shouldBe listOf(
			MACRO_WITHOUT_VARIABLE,
			"calls `v:one`, which the pack never defines",
			"calls `v:two`, which the pack never defines",
		)
	}

	test("exporting logs the diagnostics that aren't errors and writes the pack") {
		val pack = dataPack("v") {
			function("main") { function("one") }
			function("x") {}
			configuration {
				validation {
					mode = Severity.ERROR
					this += RemarkCheck
					this[RemarkCheck] = Severity.INFO
					this[UndefinedReferenceCheck] = Severity.WARNING
				}
			}
		}

		val logs = logged { pack.exportAsStrings().keys.contains("data/v/function/main.mcfunction") shouldBe true }
		logs shouldBe listOf(
			KoreLogger.Level.WARN to "[undefined-reference] function v:main, line 1: calls `v:one`, which the pack never defines",
			KoreLogger.Level.INFO to REMARK,
		)

		pack.configuration.validation.enabled = false
		pack.exportAsStrings().keys.contains("data/v/function/main.mcfunction") shouldBe true
	}

	test("a second configuration block keeps what the first one set") {
		val pack = dataPack("v") {
			configuration {
				validation { this -= InvalidPathCheck }
				optimization()
			}
			configuration {
				validation { externalNamespaces += "lib" }
				optimization { verbose = false }
			}
		}

		pack.configuration.validation.checks.contains(InvalidPathCheck) shouldBe false
		pack.configuration.validation.externalNamespaces shouldBe setOf("lib")
		pack.configuration.optimization.enabled shouldBe true
		pack.configuration.optimization.verbose shouldBe false
	}

	test("each pack gets its own validation settings") {
		dataPack("a") { configuration.validation.enabled = false }

		dataPack("b") {}.configuration.validation.enabled shouldBe true
	}

	test("a command continued with a backslash is checked as one line and reported on its first one") {
		dataPack("v") {
			function("main") {
				addLine("\$execute as @a \\\n    run tp @s \$(x) ~ ~")
				addLine("execute as @a run \\\n    function v:missing")
				comment("kore:ignore undefined-reference")
				addLine("function \\\n    v:ignored")
				comment("a comment goes on \\")
				addLine("function v:commented_out")
			}
		}.diagnostics() shouldBe listOf("[undefined-reference] function v:main, line 3: calls `v:missing`, which the pack never defines")
	}

	test("the variables of a macro function are read from its continued lines") {
		dataPack("v") {
			function("f") { addLine("\$say \\\n    \$(a)") }
			function("main") { addLine("function v:f {}") }
		}.diagnostics() shouldBe listOf("[macro] function v:main, line 1: calls `v:f` without `a`, the call does nothing")
	}

	test("a variable outside a macro line only warns, even in the error mode, so the pack is still written") {
		val pack = dataPack("v") {
			function("main") { addLine("data modify storage v:s template set value \"\$(x)\"") }
			configuration { validation { mode = Severity.ERROR } }
		}

		pack.validate().single().severity shouldBe Severity.WARNING
		logged { pack.exportAsStrings() }.map { it.first } shouldBe listOf(KoreLogger.Level.WARN)
	}

	test("a function generated from a multi-command run block is defined after the optimization passes") {
		val pack = dataPack("v") {
			function("main") {
				execute {
					asTarget(allPlayers())
					run {
						say("one")
						say("two")
					}
				}
			}
			configuration { optimization() }
		}

		pack.exportAsStrings().keys.count { it.startsWith("data/v/function/generated_scopes/") } shouldBe 1
		pack.diagnostics().shouldBeEmpty()
	}

	test("scheduling a function tag of the pack that is never defined is an error") {
		dataPack("v") {
			function("main") { addLine("schedule function #v:ghost 1t") }
		}.diagnostics() shouldBe listOf("[undefined-reference] function v:main, line 1: uses the function tag `#v:ghost`, which the pack never defines")
	}

	test("an id inside a quoted string of a scanned command is not checked") {
		dataPack("v") {
			function("f") {}
			function("main") {
				addLine("execute if data storage v:s {command:\"run function v:nope\"} run say hi")
				addLine("function v:f {command:\"function v:nope\"}")
				addLine("return run data modify storage v:s command set value 'execute if predicate v:nope run function v:nope'")
			}
		}.diagnostics().shouldBeEmpty()
	}

	test("a line with an unpaired apostrophe is left alone") {
		dataPack("v") {
			function("main") {
				addLine("say don't")
				addLine("execute as @a run say don't function v:nope")
			}
		}.diagnostics().shouldBeEmpty()
	}
})
