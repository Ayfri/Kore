package io.github.ayfri.kore.website.components.updates

import androidx.compose.runtime.Composable
import com.varabyte.kobweb.compose.css.*
import io.github.ayfri.kore.website.CodeThemeStyle
import io.github.ayfri.kore.website.LandingVars
import io.github.ayfri.kore.website.GlobalStyle
import io.github.ayfri.kore.website.components.layouts.DocNode
import io.github.ayfri.kore.website.components.layouts.DocView
import io.github.ayfri.kore.website.utils.*
import org.jetbrains.compose.web.css.*
import org.jetbrains.compose.web.css.keywords.auto
import org.jetbrains.compose.web.dom.Div

/** A release changelog, written at build time by `DocPageJson` like a doc page. */
@Composable
internal fun MarkdownRenderer(nodes: List<DocNode>, id: String) {
	Div({
		id(id)
		classes(MarkdownRendererStyle.container)
	}) {
		nodes.forEach { DocView(it) }
	}

	// Scoped to this changelog: the page-wide `loadPrism` pass would redo the whole document once per release.
	highlightCodeIn(id, nodes)
}

object MarkdownRendererStyle : StyleSheet() {
	val container by style {
		color(GlobalStyle.textColor)
		fontSize(0.95.cssRem)
		lineHeight(1.65)
		maxWidth(100.percent)
		overflowX(Overflow.Auto)

		// Nested selectors are prefixed as one string, so a bare comma list would leak every part after the first site-wide.
		":is(h1, h2, h3, h4, h5, h6)" style {
			fontWeight(600)
			marginBottom(0.5.cssRem)
			marginTop(1.4.cssRem)
		}

		"h1" style {
			fontSize(1.35.cssRem)
		}

		"h2" style {
			fontSize(1.15.cssRem)
		}

		"h3" style {
			fontSize(1.02.cssRem)
		}

		":is(h4, h5, h6)" style {
			color(LandingVars.Muted.value())
			fontSize(0.95.cssRem)
		}

		"p" style {
			marginY(0.7.cssRem)
		}

		"> :first-child" style {
			marginTop(0.6.cssRem)
		}

		"a" style {
			color(GlobalStyle.linkColor)
			textDecorationLine(TextDecorationLine.None)
			transition(0.2.s, "color", "text-decoration")

			hover(self) style {
				color(GlobalStyle.linkColorHover)
				textDecorationLine(TextDecorationLine.Underline)
			}
		}

		"pre" style {
			backgroundColor(GlobalStyle.secondaryBackgroundColor)
			borderRadius(GlobalStyle.roundingButton)
			marginY(1.cssRem)
			padding(1.cssRem)
			overflowX(Overflow.Auto)
			border(1.px, LineStyle.Solid, GlobalStyle.tertiaryBackgroundColor.alpha(0.3))
			fontSize(0.78.cssRem)
		}

		/** Sized on inline code only: a block's `code` must inherit the `pre` size, which the hover band and line numbers are measured on. */
		"code" style {
			fontFamily(*CodeThemeStyle.fonts)
		}

		":not(pre) > code" style {
			backgroundColor(GlobalStyle.secondaryBackgroundColor)
			borderRadius(GlobalStyle.roundingButton)
			color(GlobalStyle.linkColorHover)
			fontSize(0.85.cssRem)
			padding(0.2.cssRem, 0.4.cssRem)
		}

		":is(ul, ol)" style {
			marginY(0.7.cssRem)
			paddingLeft(1.4.cssRem)
		}

		"li" style {
			marginY(0.35.cssRem)
		}

		"li::marker" style {
			color(LandingVars.Accent.value())
		}

		"blockquote" style {
			borderLeft(4.px, LineStyle.Solid, GlobalStyle.altTextColor)
			marginLeft(0.px)
			paddingLeft(1.cssRem)
			color(GlobalStyle.altTextColor)
			backgroundColor(GlobalStyle.secondaryBackgroundColor.alpha(0.3))
			borderRadius(0.px, GlobalStyle.roundingButton, GlobalStyle.roundingButton, 0.px)
			padding(0.8.cssRem)
			paddingLeft(1.cssRem)
		}

		"hr" style {
			border(0.px)
			borderTop(1.px, LineStyle.Solid, GlobalStyle.borderColor)
			marginY(1.5.cssRem)
		}

		"img" style {
			borderRadius(GlobalStyle.roundingButton)
			boxShadow(0.px, 2.px, 6.px, 0.px, rgba(0, 0, 0, 0.2))
			height(auto)
			maxWidth(100.percent)
		}

		"table" style {
			borderCollapse(BorderCollapse.Collapse)
			width(100.percent)
			marginY(1.cssRem)
			borderRadius(GlobalStyle.roundingButton)
			overflow(Overflow.Hidden)
		}

		":is(th, td)" style {
			border(1.px, LineStyle.Solid, GlobalStyle.borderColor)
			padding(0.6.cssRem)
			textAlign(TextAlign.Left)
		}

		"th" style {
			backgroundColor(GlobalStyle.secondaryBackgroundColor)
			fontWeight(600)
		}

		"tr:nth-child(even)" style {
			backgroundColor(GlobalStyle.secondaryBackgroundColor.alpha(0.3))
		}

		mdMax(self) {
			fontSize(0.92.cssRem)
		}
	}
}
