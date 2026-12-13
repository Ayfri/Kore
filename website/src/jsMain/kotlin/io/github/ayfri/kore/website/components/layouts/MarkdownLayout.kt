package io.github.ayfri.kore.website.components.layouts

import androidx.compose.runtime.*
import com.varabyte.kobweb.compose.css.*
import com.varabyte.kobweb.compose.css.functions.blur
import com.varabyte.kobweb.core.rememberPageContext
import com.varabyte.kobweb.silk.components.icons.lucide.LucideCopy
import com.varabyte.kobweb.silk.components.icons.lucide.LucidePanelLeftOpen
import com.varabyte.kobweb.silk.components.icons.lucide.LucideShare2
import com.varabyte.kobwebx.markdown.markdown
import io.github.ayfri.kore.website.CodeThemeStyle
import io.github.ayfri.kore.website.GlobalStyle
import io.github.ayfri.kore.website.components.common.*
import io.github.ayfri.kore.website.components.doc.*
import io.github.ayfri.kore.website.externals.ClipboardItem
import io.github.ayfri.kore.website.externals.writeItems
import io.github.ayfri.kore.website.components.mc.DocMockupsStyle
import io.github.ayfri.kore.website.components.mc.McPlayerModelStyle
import io.github.ayfri.kore.website.components.mc.McUiStyle
import io.github.ayfri.kore.website.utils.*
import kotlin.time.Duration.Companion.seconds
import kotlinx.browser.window
import kotlinx.coroutines.await
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.js.Promise
import kotlin.js.json
import org.jetbrains.compose.web.ExperimentalComposeWebApi
import org.jetbrains.compose.web.css.*
import org.jetbrains.compose.web.css.AlignItems
import org.jetbrains.compose.web.css.JustifyContent
import org.jetbrains.compose.web.dom.Article
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Text
import org.w3c.dom.events.Event
import org.w3c.files.Blob
import org.w3c.files.BlobPropertyBag

/** Width under which the doc sidebar is a drawer, so the dimming overlay has to be rendered. */
private const val MOBILE_BREAKPOINT_PX = 768

/** Kobweb's generated page calls this with an empty body, the page content comes from [DocContent]. */
@Composable
fun MarkdownLayout(@Suppress("UNUSED_PARAMETER") content: @Composable () -> Unit) {
	Style(CalloutStyle)
	Style(DocControlsStyle)
	Style(DocMockupsStyle)
	Style(ExampleEmbedStyle)
	Style(MarkdownLayoutStyle)
	Style(McPlayerModelStyle)
	Style(McSpriteStyle)
	Style(McUiStyle)

	val context = rememberPageContext()
	val markdownData = context.markdown!!.frontMatter

	// Structured data wants the raw ISO dates, the page footer wants them readable.
	val publishDate = markdownData["date-created"]?.get(0)
	val modifiedDate = markdownData["date-modified"]?.get(0)

	var onMobile by remember { mutableStateOf(window.innerWidth < MOBILE_BREAKPOINT_PX) }
	var revealed by remember { mutableStateOf(false) }

	window.onEvents("resize" to { _: Event -> onMobile = window.innerWidth < MOBILE_BREAKPOINT_PX })

	val copyScope = rememberCoroutineScope()
	val markdownResourcePath = context.markdown!!.path
	val navTitle = markdownData["nav-title"]?.get(0)

	var copyToast by remember { mutableStateOf<String?>(null) }
	var copyToastRevision by remember { mutableIntStateOf(0) }

	LaunchedEffect(copyToastRevision) {
		if (copyToastRevision == 0) return@LaunchedEffect
		delay(2.seconds)
		copyToast = null
	}

	/** [write] runs in the click itself, the coroutine only awaits it: Safari refuses a clipboard write started after the click returned. */
	fun copy(toast: String, write: () -> Promise<Unit>) {
		val written = write()
		copyScope.launch {
			runCatching {
				written.await()
				copyToast = toast
				copyToastRevision++
			}.onFailure { console.error(it) }
		}
	}

	// Set SEO metadata
	LaunchedEffect(Unit) {
		setHrefLang(context.route.path)
		setDates(publishDate, modifiedDate)
		setJsonLd(
			title = markdownData["title"]?.get(0) ?: "Untitled",
			description = markdownData["description"]?.get(0) ?: "",
			publishDate = publishDate,
			modifiedDate = modifiedDate,
			keywords = markdownData["keywords"]?.get(0) ?: "",
			path = context.route.path,
			crumbs = listOfNotNull(
				docLocation(context.route.path)?.section?.let { it.title to "$baseUrl${it.firstPage.path}" },
				navTitle?.let { it to "$baseUrl${context.route.path}" },
			)
		)
	}

	PageLayout(markdownData["title"]?.get(0) ?: navTitle ?: "Untitled", markdownPath = context.route.path) {
		Button({
			classes(MarkdownLayoutStyle.revealButton)
			onClick { revealed = !revealed }
		}) {
			LucidePanelLeftOpen()
		}

		DocSidebar(revealed, onClose = { revealed = false })

		Div({
			classes(MarkdownLayoutStyle.content)
		}) {
			// Kept in the composition body so it runs after `PageLayout` applied the generic site description.
			markdownData["description"]?.get(0)?.let(::setDescription)
			setImage(context.route.path.removePrefix("/"), "$navTitle | Kore documentation")

			if (onMobile) {
				Div({
					classes(MarkdownLayoutStyle.overlay)
					if (revealed) classes("reveal")
				}) {}
			}

			Article({
				classes(MarkdownLayoutStyle.contentWrapper)
			}) {
				Div({
					classes(MarkdownLayoutStyle.mainContent)
				}) {
					Div({
						classes(MarkdownLayoutStyle.breadcrumbRow)
					}) {
						Breadcrumbs(context.route.path)

						Div({
							classes(MarkdownLayoutStyle.pageActions)
						}) {
							copyToast?.let { toast ->
								Div({
									attr("aria-live", "polite")
									attr("role", "status")
									classes(MarkdownLayoutStyle.copyToast)
								}) {
									Text(toast)
								}
							}

							Button({
								attr("aria-label", "Copy page as Markdown")
								attr("title", "Copy page as Markdown")
								classes(MarkdownLayoutStyle.pageAction)
								onClick {
									copy("Markdown copied") {
										/** The `.md` copy of the page, handed over still loading: Safari drops the click's clipboard access once a fetch is awaited. */
										val markdown = window.fetch("${context.route.path}.md").then { response ->
											check(response.ok && response.headers.get("content-type")?.startsWith("text/html") != true) {
												"No Markdown copy at ${context.route.path}.md (HTTP ${response.status})"
											}
											response.text()
										}.then { Blob(arrayOf(it), BlobPropertyBag("text/plain")) }
										window.navigator.clipboard.writeItems(ClipboardItem(json("text/plain" to markdown)))
									}
								}
							}) {
								LucideCopy()
							}

							Button({
								attr("aria-label", "Share: copy the link to this page")
								attr("title", "Share: copy the link to this page")
								classes(MarkdownLayoutStyle.pageAction)
								onClick { copy("Link copied") { window.navigator.clipboard.writeText(window.location.href) } }
							}) {
								LucideShare2()
							}
						}
					}

					DocContent(context.route.path)

					PageNavigation(
						currentPath = context.route.path,
						publishDate = publishDate?.let(::formatDate),
						modifiedDate = modifiedDate?.let(::formatDate),
						editUrl = "https://github.com/Ayfri/Kore/edit/master/website/src/jsMain/resources/markdown/$markdownResourcePath"
					)
				}

				TableOfContents()
			}
		}

		GoToTopButton()
	}
}

/** The class of the inline code long enough to wrap, see `LONG_CODE_LENGTH`. */
const val LONG_CODE_CLASS = "long-code"

object MarkdownLayoutStyle : StyleSheet() {
	init {
		id("root") style {
			display(DisplayStyle.Flex)
			flexDirection(FlexDirection.Column)
			minHeight(100.vh)
		}

		"html" style {
			scrollBehavior(ScrollBehavior.Smooth)
		}

		"main" style {
			display(DisplayStyle.Flex)
			flexDirection(FlexDirection.Row)
			flexGrow(1.0)
		}

		"h1" style {
			fontSize(2.25.cssRem)
			marginY(1.25.cssRem)
			textAlign(TextAlign.Center)
		}

		child(type("h1"), type("a")) style {
			display(DisplayStyle.None)
		}

		"h2" style {
			fontSize(1.5.cssRem)
			marginBottom(0.5.cssRem)
			marginTop(1.4.cssRem)
		}

		"h3" style {
			fontSize(1.2.cssRem)
			marginBottom(0.4.cssRem)
			marginTop(1.cssRem)
		}

		"blockquote" style {
			margin(0.px)
			paddingLeft(0.5.cssRem)
			borderLeft(3.px, LineStyle.Solid, rgba(1, 1, 1, 0.1))
		}

		"code" + not(attrContains("class", "language")) style {
			backgroundColor(GlobalStyle.secondaryBackgroundColor)
			borderRadius(GlobalStyle.roundingButton)
			fontFamily(*CodeThemeStyle.fonts)
			fontSize(0.85.cssRem)
			paddingX(0.2.cssRem)
			paddingY(0.1.cssRem)
			whiteSpace(WhiteSpace.NoWrap)
		}

		/** Same specificity as the rule above, declared after it so a long snippet wraps again. */
		"code.$LONG_CODE_CLASS" style {
			overflowWrap(OverflowWrap.Anywhere)
			whiteSpace(WhiteSpace.Normal)
		}

		"pre" style {
			maxWidth(100.percent)
			overflowX(Overflow.Auto)
		}

		smMax {
			"h1" {
				fontSize(1.9.cssRem)
				lineHeight(LineHeight.Normal)
				marginY(1.cssRem)
			}

			"h2" {
				fontSize(1.35.cssRem)
				marginY(0.75.cssRem)
				wordBreak(WordBreak.BreakAll)
			}

			"h3" {
				fontSize(1.1.cssRem)
				marginY(0.5.cssRem)
			}
		}
	}

	val revealButton by style {
		backdropFilter(BackdropFilter.list(BackdropFilter.of(blur(5.px))))
		backgroundColor(GlobalStyle.secondaryBackgroundColor)
		border(0.px)
		borderTopRightRadius(GlobalStyle.roundingButton)
		borderBottomRightRadius(GlobalStyle.roundingButton)
		color(GlobalStyle.textColor)
		cursor(Cursor.Pointer)
		display(DisplayStyle.None)
		padding(0.2.cssRem)
		position(Position.Fixed)
		top(4.5.cssRem)
		zIndex(10)

		smMax(self) {
			display(DisplayStyle.Block)
		}

		child(self, type("svg")) style {
			fontSize(1.6.cssRem)
		}
	}

	val breadcrumbRow by style {
		alignItems(AlignItems.Center)
		display(DisplayStyle.Flex)
		flexDirection(FlexDirection.Row)
		gap(0.5.cssRem)
		justifyContent(JustifyContent.SpaceBetween)
		marginY(1.cssRem)
		width(100.percent)

		child(self, className(BreadCrumbsStyle.breadcrumbs)) style {
			flex(1)
			marginY(0.px)
			minWidth(0.px)
		}
	}

	val pageActions by style {
		display(DisplayStyle.Flex)
		gap(0.4.cssRem)
		position(Position.Relative)
	}

	val pageAction by style {
		alignItems(AlignItems.Center)
		backgroundColor(GlobalStyle.secondaryBackgroundColor)
		border(1.px, LineStyle.Solid, rgba(255, 255, 255, 0.28))
		borderRadius(GlobalStyle.roundingButton)
		color(GlobalStyle.textColor)
		cursor(Cursor.Pointer)
		display(DisplayStyle.Flex)
		flexShrink(0)
		justifyContent(JustifyContent.Center)
		padding(0.25.cssRem)

		child(self, type("svg")) style {
			fontSize(0.95.cssRem)
		}

		self + hover style {
			backgroundColor(GlobalStyle.tertiaryBackgroundColor)
			border(1.px, LineStyle.Solid, rgba(255, 255, 255, 0.42))
		}
	}

	@OptIn(ExperimentalComposeWebApi::class)
	val copyToast by style {
		backgroundColor(GlobalStyle.tertiaryBackgroundColor)
		border(1.px, LineStyle.Solid, rgba(255, 255, 255, 0.35))
		borderRadius(GlobalStyle.roundingButton)
		bottom(100.percent)
		color(GlobalStyle.textColor)
		fontSize(0.75.cssRem)
		left(50.percent)
		marginBottom(0.35.cssRem)
		paddingX(0.5.cssRem)
		paddingY(0.2.cssRem)
		pointerEvents(PointerEvents.None)
		position(Position.Absolute)
		transform { translateX((-50).percent) }
		whiteSpace(WhiteSpace.NoWrap)
		zIndex(1)
	}

	val overlay by style {
		backgroundColor(rgba(0, 0, 0, 0.5))
		height(100.percent)
		left(0.px)
		opacity(0)
		pointerEvents(PointerEvents.None)
		position(Position.Fixed)
		top(0.px)
		transition(0.2.s, "opacity")
		width(100.percent)
		zIndex(5)

		self + className("reveal") style {
			opacity(1)
		}
	}

	val anchor by style {
		color(GlobalStyle.inactiveLinkColor)
		opacity(0.2)
		order(1000)
		textDecorationLine(TextDecorationLine.None)
		transition(0.2.s, "opacity", "color")

		self + hover style {
			opacity(1)
		}

		"svg" style {
			fontSize(0.65.em)
		}
	}

	val content by style {
		display(DisplayStyle.Flex)
		flexDirection(FlexDirection.Column)
		paddingX(2.vw)
		marginBottom(2.cssRem)
		maxWidth(100.vw)
		minHeight(100.percent)
		/** Flex items default to `min-width: auto`, so unwrapped code lines would widen the page instead of scrolling their block. */
		minWidth(0.px)
		overflowX(Overflow.Visible)
		width(100.percent)

		smMax(self) {
			marginTop(2.cssRem)
		}

		"ul" style {
			display(DisplayStyle.Flex)
			flexDirection(FlexDirection.Column)
			gap(0.25.cssRem)
		}

		"table" style {
			borderCollapse(BorderCollapse.Separate)
			borderRadius(GlobalStyle.roundingButton)
			border(1.px, LineStyle.Solid, GlobalStyle.tertiaryBackgroundColor)
			borderSpacing(BorderSpacing.of(0.px))
			marginY(1.cssRem)
			overflow(Overflow.Hidden)
			width(Width.FitContent)
			maxWidth(100.percent)
			display(DisplayStyle.Block)
			overflowX(Overflow.Auto)
		}

		"thead" style {
			backgroundColor(GlobalStyle.secondaryBackgroundColor)
		}

		":is(th, td)" style {
			borderBottom(1.px, LineStyle.Solid, GlobalStyle.tertiaryBackgroundColor)
			borderRight(1.px, LineStyle.Solid, GlobalStyle.tertiaryBackgroundColor)
			padding(0.5.cssRem, 0.75.cssRem)
			textAlign(TextAlign.Left)
		}

		/** A code block has no margin of its own, the 1em of the paragraphs and lists around it made the gap. */
		":is(p, ul, ol):has(+ div.code-toolbar)" style {
			marginBottom(0.6.cssRem)
		}

		"div.code-toolbar + :is(p, ul, ol)" style {
			marginTop(0.6.cssRem)
		}

		":is(h2, h3) + :is(p, ul, ol)" style {
			marginTop(0.5.cssRem)
		}

		/** Denser than the site's code blocks, which also serve the home and features pages: a doc page shows many of them. The left padding stays the line numbers' gutter. */
		"pre[class*='language-']" style {
			fontSize(0.8125.cssRem)
			lineHeight(1.5)
			paddingRight(0.8.cssRem)
			paddingY(0.55.cssRem)
		}

		":is(th, td):last-child" style {
			borderRight(0.px)
		}

		"tr:last-child td" style {
			borderBottom(0.px)
		}

		"tr:nth-child(even)" style {
			backgroundColor(rgba(255, 255, 255, 0.05))
		}
	}

	val contentWrapper by style {
		alignItems(AlignItems.FlexStart)
		display(DisplayStyle.Flex)
		flexDirection(FlexDirection.Row)
		gap(2.cssRem)

		smMax(self) {
			flexDirection(FlexDirection.Column)
		}
	}

	val mainContent by style {
		flex(1)
		minWidth(0.px)
		maxWidth(100.percent)

		"img" style {
			borderRadius(GlobalStyle.roundingButton)
			marginY(0.5.cssRem)
			maxWidth(100.percent)
		}
	}


	val heading by style {
		borderRadius(GlobalStyle.roundingButton)
		display(DisplayStyle.Flex)
		justifyContent(JustifyContent.FlexStart)
		gap(0.5.cssRem)
		padding(0.25.cssRem)
		/** The sticky site header is 4.5rem tall, the rest keeps some air above the heading an anchor scrolls to. */
		scrollMarginTop(5.5.cssRem)

		smMax(self) {
			padding(0.35.cssRem)
		}

		child(self + hover, className(anchor)) style {
			opacity(1)
		}

		/** JetBrains Mono draws taller letters than Sora at the same size, 0.9em gives both the same height in a heading. */
		child(self, type("code")) style {
			fontSize(0.9.em)
			paddingX(0.3.cssRem)
		}
	}

	val highlightAnimation by keyframes {
		from { backgroundColor(rgba(0, 120, 215, 0.2)) }
		to { backgroundColor(rgba(0, 120, 215, 0)) }
	}

	val highlight by style {
		animation(highlightAnimation) {
			delay(0.6.s)
			duration(1.s)
			timingFunction(AnimationTimingFunction.Ease)
		}
	}
}
