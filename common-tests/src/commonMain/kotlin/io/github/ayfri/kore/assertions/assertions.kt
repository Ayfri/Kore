package io.github.ayfri.kore.assertions

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.Generator
import io.github.ayfri.kore.arguments.Argument
import io.github.ayfri.kore.arguments.chatcomponents.ChatComponents
import io.github.ayfri.kore.commands.Command
import io.github.ayfri.kore.validation.Severity
import io.github.ayfri.kore.validation.Validation
import io.github.ayfri.kore.validation.checks.CommandSyntaxCheck
import io.github.ayfri.kore.validation.checks.UnknownCommandCheck
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldMatch
import kotlinx.io.files.Path
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy

private val jsonStringifier = Json {
	prettyPrint = true
	prettyPrintIndent = "\t"
	namingStrategy = JsonNamingStrategy.SnakeCase
}

/** Matches unquoted number literals, so JVM/JS number-formatting quirks can be compared by value instead of text. */
private val numberTokenRegex = Regex("""(?<!["\w.])-?\d+(?:\.\d+)?(?:[eE][+-]?\d+)?[dfsbL]?(?!["\w])""")

private fun numbersRepresentSameValue(a: String, b: String): Boolean {
	val suffixChars = "dfsbL"
	val aSuffix = a.lastOrNull()?.takeIf { it in suffixChars }
	val bSuffix = b.lastOrNull()?.takeIf { it in suffixChars }
	if (aSuffix != bSuffix) return false

	val aNumber = (if (aSuffix != null) a.dropLast(1) else a).toDoubleOrNull() ?: return a == b
	val bNumber = (if (bSuffix != null) b.dropLast(1) else b).toDoubleOrNull() ?: return a == b

	if (aNumber == bNumber) return true

	// tolerates JS widening a Float to Double (e.g. 0.1f -> 0.10000000149011612)
	val scale = maxOf(1.0, kotlin.math.abs(aNumber), kotlin.math.abs(bNumber))
	return kotlin.math.abs(aNumber - bNumber) <= scale * 1e-6
}

private infix fun String.equalsAcrossPlatforms(other: String): Boolean {
	val ownMatches = numberTokenRegex.findAll(this).iterator()
	val otherMatches = numberTokenRegex.findAll(other).iterator()
	var ownPos = 0
	var otherPos = 0

	while (ownMatches.hasNext() && otherMatches.hasNext()) {
		val ownMatch = ownMatches.next()
		val otherMatch = otherMatches.next()

		if (substring(ownPos, ownMatch.range.first) != other.substring(otherPos, otherMatch.range.first)) return false
		if (!numbersRepresentSameValue(ownMatch.value, otherMatch.value)) return false

		ownPos = ownMatch.range.last + 1
		otherPos = otherMatch.range.last + 1
	}

	if (ownMatches.hasNext() || otherMatches.hasNext()) return false
	return substring(ownPos) == other.substring(otherPos)
}

private infix fun String.shouldBeAcrossPlatforms(expected: String) {
	if (!(this equalsAcrossPlatforms expected)) this shouldBe expected
}

/** Asserts the command is [string] and that the game can read it, the command tree of the validation being the judge. */
infix fun Command.assertsIs(string: String) = also {
	val command = toString()
	command shouldBeAcrossPlatforms string

	val problems = Validation.validatePack(mapOf("data/t/function/c.mcfunction" to command)) {
		checks.clear()
		checks += CommandSyntaxCheck
		checks += UnknownCommandCheck
		this[UnknownCommandCheck] = Severity.ERROR
	}
	check(problems.isEmpty()) { "The game can't read `$command`: ${problems.joinToString { it.message }}. Use assertsIsInvalid if that is on purpose." }
	recordCommand(command)
}

/** Asserts the command is [string] without checking that the game can read it, for a value that is invalid on purpose. */
infix fun Command.assertsIsInvalid(string: String) = also { toString() shouldBeAcrossPlatforms string }

infix fun Command.assertsMatches(regex: Regex) = also { toString() shouldMatch regex }

infix fun String.assertsIs(string: String) = also { this shouldBeAcrossPlatforms string }

infix fun String.assertsIsJson(string: String) = also { this shouldBeAcrossPlatforms string }

infix fun String.assertsIsNbt(string: String) = also { this shouldBeAcrossPlatforms string }

infix fun ChatComponents.assertsIsJson(string: String) =
	also { toJsonString(jsonStringifier) shouldBeAcrossPlatforms string }

infix fun <T> T.assertsIs(expected: T) = also { toString() shouldBeAcrossPlatforms expected.toString() }

infix fun Argument.assertsIs(string: String) {
	asString() shouldBeAcrossPlatforms string
}

context(dp: DataPack)
infix fun Generator.assertsIs(expected: String) {
	val json = generateJson(dp)
	json shouldBeAcrossPlatforms expected
	recordResource(getPathFromDataDir(Path("data"), namespace ?: dp.name).toString().replace('\\', '/'), json)
}

fun assertsThrows(message: String, function: () -> Any) {
	val errorMessage = try {
		function()
		"No exception was thrown."
	} catch (e: Exception) {
		if (e.message == message) return
		e.message ?: "Exception thrown without message"
	}

	errorMessage shouldBe message
}
