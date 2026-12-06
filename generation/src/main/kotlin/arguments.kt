import com.squareup.kotlinpoet.ClassName

/** Splits `"worldgen.Structure"` into its subpackage prefix (`"worldgen."`, or `""`) and simple name (`"Structure"`). */
fun splitArgumentTypePrefix(qualifiedName: String): Pair<String, String> {
	val prefix = if ("." in qualifiedName) qualifiedName.substringBeforeLast(".") + "." else ""
	return prefix to qualifiedName.substringAfterLast(".")
}

/** Resolves the `*Argument` interface a generated enum/enum-tree should implement. A `" M"` suffix routes to a hand-written interface. */
fun argumentClassName(argument: String): ClassName {
	val argumentName = argument.substringBefore(" ")
	val subpackage = argumentName.substringBeforeLast(".", "")
	val packageName = when {
		argument.endsWith(" M") -> listOf("$CODE_PACKAGE.arguments.types.resources", subpackage.removeSuffix("types").removeSuffix("."))
		else -> listOf("$GENERATED_PACKAGE.arguments", subpackage)
	}.filter(String::isNotEmpty).joinToString(".")

	return ClassName(packageName, "${argumentName.substringAfterLast(".")}Argument")
}
