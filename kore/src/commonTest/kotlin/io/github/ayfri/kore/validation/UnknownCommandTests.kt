package io.github.ayfri.kore.validation

import io.github.ayfri.kore.generated.MINECRAFT_VERSION
import io.github.ayfri.kore.validation.checks.UnknownCommandCheck
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe

private const val MAIN = "data/v/function/main.mcfunction"

private fun diagnostics(content: String, block: Validation.() -> Unit = {}) =
	Validation.validatePack(mapOf(MAIN to content), block).filter { it.check == UnknownCommandCheck }

private fun unknown(content: String, severity: Severity = Severity.ERROR) =
	diagnostics(content) { this[UnknownCommandCheck] = severity }.map { "${it.location.line} ${it.message}" }

private fun message(column: Int, word: String, hint: String = "") = "column $column: unknown command `$word` in Minecraft $MINECRAFT_VERSION$hint"

class UnknownCommandTests : FunSpec({
	test("the rule is off by default, whatever the pack holds") {
		diagnostics("tellrw @a \"x\"\nexecute run mymod:reload").shouldBeEmpty()
		Validation.validatePack(mapOf(MAIN to "tellrw @a \"x\"")).shouldBeEmpty()
	}

	test("a command word the game doesn't have is reported at the root and after run, with the closest command") {
		unknown("tellrw @a \"x\"\nexecute as @a run tellrw\ntpa Steve\nmymod_cmd foo\nexecute run mymod:reload all\nreturn run mymod:x") shouldBe listOf(
			"1 " + message(1, "tellrw", ", did you mean `tellraw`?"),
			"2 " + message(19,"tellrw", ", did you mean `tellraw`?"),
			"3 " + message(1, "tpa", ", did you mean `tp`?"),
			"4 " + message(1, "mymod_cmd"),
			"5 " + message(13, "mymod:reload"),
			"6 " + message(12, "mymod:x"),
		)
	}

	test("a mode turns the rule on as an error or a warning, off keeps it silent") {
		diagnostics("mymod_cmd foo") { this[UnknownCommandCheck] = Severity.ERROR }.map { it.severity } shouldBe listOf(Severity.ERROR)
		diagnostics("mymod_cmd foo") { this[UnknownCommandCheck] = Severity.WARNING }.map { it.severity } shouldBe listOf(Severity.WARNING)
		diagnostics("mymod_cmd foo") { this[UnknownCommandCheck] = Severity.OFF }.shouldBeEmpty()
		diagnostics("mymod_cmd foo") {
			this[UnknownCommandCheck] = Severity.WARNING
			this -= UnknownCommandCheck
		}.shouldBeEmpty()
	}

	test("a leading slash, a missing command, a known command and a macro line are not unknown commands") {
		unknown("/say hi\n// note\nexecute run\nexecute run  say hi\nkill @s extra\n\$mymod_cmd \$(x)\n# mymod_cmd").shouldBeEmpty()
	}

	test("an ignore comment or a suppression silences it") {
		unknown("# kore:ignore unknown-command\nmymod_cmd foo\nmymod_cmd bar") shouldBe listOf("3 " + message(1, "mymod_cmd"))
		unknown("# kore:ignore-file unknown-command\nmymod_cmd foo\nmymod_cmd bar").shouldBeEmpty()
	}

	test("a pack for other versions is never reported") {
		val files = mapOf(MAIN to "mymod_cmd foo", "pack.mcmeta" to """{"pack":{"description":"x","pack_format":48}}""")
		Validation.validatePack(files) { this[UnknownCommandCheck] = Severity.ERROR }.filter { it.check == UnknownCommandCheck }.shouldBeEmpty()
	}

	test("the command-syntax rule reports a leading slash even when unknown-command is on") {
		Validation.validatePack(mapOf(MAIN to "/say hi")) { this[UnknownCommandCheck] = Severity.ERROR }.map { it.check.id } shouldBe listOf("command-syntax")
	}
})
