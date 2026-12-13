package io.github.ayfri.kore.website.components.common

import androidx.compose.runtime.Composable
import org.jetbrains.compose.web.attributes.AttrsScope
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.B
import org.jetbrains.compose.web.dom.Code
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text
import org.w3c.dom.HTMLParagraphElement

private val inlineMarkdown = Regex("""\[([^\]]+)\]\(([^)]+)\)|`([^`]+)`|\*\*([^*]+)\*\*""")

/** A paragraph of inline Markdown, limited to what the site's own texts use: `[links](url)`, `` `code` `` and `**bold**`. */
@Composable
fun Markdown(text: String, classes: String = "", block: (AttrsScope<HTMLParagraphElement>.() -> Unit)? = null) = P({
	classes(classes)
	block?.invoke(this)
}) {
	var end = 0
	inlineMarkdown.findAll(text).forEach { match ->
		Text(text.substring(end, match.range.first))
		val (label, href, code, bold) = match.destructured
		when {
			href.isNotEmpty() -> A(href) { Text(label) }
			code.isNotEmpty() -> Code { Text(code) }
			else -> B { Text(bold) }
		}
		end = match.range.last + 1
	}
	Text(text.substring(end))
}
