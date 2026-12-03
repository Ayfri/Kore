package generators

import GENERATED_PACKAGE
import com.squareup.kotlinpoet.*
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import generateFile
import getFromCacheOrDownloadJson
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import logGenerated
import url

private const val OBJECT_NAME = "GeneratedCommandTree"

/** A string constant of a class file holds 65535 bytes at most, and the encoding is ASCII. */
private const val PART_SIZE = 60_000

/** The characters separating the records and their fields. A name may contain others, like the `<=` literal. */
private const val FIELD_SEPARATORS = "|;"
private const val PROPERTY_SEPARATORS = "|;&="

private class CommandTreeNode(val name: String, val json: JsonObject) {
	val children = mutableListOf<Int>()
}

suspend fun downloadCommandTree() {
	val url = url("minecraft-generated/reports/commands.json")
	generateCommandTree(getFromCacheOrDownloadJson("commands.json", url).jsonObject, url)
}

private fun checkEncodable(text: String, separators: String) = text.also { value ->
	if (value.any { it in separators }) error("`$value` of the command tree contains a separator of its encoding")
}

/**
 * Writes the Brigadier tree of the game as `GeneratedCommandTree`, which `validation/utils/CommandTree.kt` decodes.
 * Nodes are numbered in preorder, the root being 0, and each one is a record `kind;name;parser;props;children;redirect`:
 * ```
 * R;;-;-;1,5;-                    // the root
 * Ax;pitch;2;min=0.0&max=2.0;6;-  // an argument a command may end on (`x`), its parser being an index of PARSERS
 * L;run;-;-;-;0                   // `execute run`, which goes back to the root
 * ```
 */
fun generateCommandTree(root: JsonObject, sourceUrl: String) {
	val nodes = mutableListOf<CommandTreeNode>()
	val indices = mutableMapOf<List<String>, Int>()

	fun visit(path: List<String>, json: JsonObject): Int {
		val index = nodes.size
		val node = CommandTreeNode(path.lastOrNull().orEmpty(), json)
		nodes += node
		indices[path] = index
		json["children"]?.jsonObject?.forEach { (name, child) -> node.children += visit(path + name, child.jsonObject) }
		return index
	}

	visit(emptyList(), root)

	val parsers = nodes.mapNotNull { it.json["parser"]?.jsonPrimitive?.content }.distinct().sorted()
	val encoded = nodes.joinToString("|") { node ->
		val kind = node.json.getValue("type").jsonPrimitive.content.first().uppercase()
		val isExecutable = node.json["executable"]?.jsonPrimitive?.boolean == true
		val parser = node.json["parser"]?.jsonPrimitive?.content?.let(parsers::indexOf)
		val props = node.json["properties"]?.jsonObject?.entries?.joinToString("&") { (key, value) ->
			"${checkEncodable(key, PROPERTY_SEPARATORS)}=${checkEncodable(value.jsonPrimitive.content, PROPERTY_SEPARATORS)}"
		}

		var redirect = node.json["redirect"]?.jsonArray?.let { path -> indices.getValue(path.map { it.jsonPrimitive.content }) }
		if (redirect != null && node.children.isNotEmpty()) error("The command node `${node.name}` has both children and a redirect")
		/* The report never writes a redirect to the root: such a node is a dead end in it. */
		if (redirect == null && node.children.isEmpty() && !isExecutable) {
			if (node.name != "run") error("The command node `${node.name}` leads nowhere, only `run` is known to go back to the root")
			redirect = 0
		}

		listOf(
			if (isExecutable) "${kind}x" else kind,
			checkEncodable(node.name, FIELD_SEPARATORS),
			parser ?: "-",
			props ?: "-",
			node.children.joinToString(",").ifEmpty { "-" },
			redirect ?: "-",
		).joinToString(";")
	}

	val parts = encoded.chunked(PART_SIZE)
	val tree = TypeSpec.objectBuilder(OBJECT_NAME).apply {
		addModifiers(KModifier.INTERNAL)

		parts.forEachIndexed { index, part ->
			addProperty(PropertySpec.builder("PART_$index", String::class, KModifier.PRIVATE, KModifier.CONST).initializer("%S", part).build())
		}

		addProperty(
			PropertySpec.builder("PARSERS", List::class.asClassName().parameterizedBy(String::class.asClassName()))
				.initializer("listOf(\n⇥%L,⇤\n)", parsers.map { CodeBlock.of("%S", it) }.joinToCode(",\n"))
				.build()
		)
		addProperty(
			PropertySpec.builder("PARTS", Array::class.asClassName().parameterizedBy(String::class.asClassName()))
				.initializer("arrayOf(%L)", parts.indices.joinToString { "PART_$it" })
				.build()
		)
	}

	val file = generateFile(OBJECT_NAME, sourceUrl, tree)
	logGenerated("object", "$GENERATED_PACKAGE.$OBJECT_NAME", "${nodes.size} command nodes, ${encoded.length} characters", file)
}
