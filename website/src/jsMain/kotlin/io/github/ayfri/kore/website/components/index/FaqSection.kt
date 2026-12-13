package io.github.ayfri.kore.website.components.index

import androidx.compose.runtime.*
import com.varabyte.kobweb.compose.css.*
import com.varabyte.kobweb.silk.components.icons.lucide.LucideChevronRight
import io.github.ayfri.kore.website.DISCORD_LINK
import io.github.ayfri.kore.website.LandingVars
import io.github.ayfri.kore.website.components.common.Markdown
import io.github.ayfri.kore.website.utils.alpha
import io.github.ayfri.kore.website.utils.lineHeight
import io.github.ayfri.kore.website.utils.marginX
import io.github.ayfri.kore.website.utils.mdMax
import io.github.ayfri.kore.website.utils.tapHighlightColor
import io.github.ayfri.kore.website.utils.transition
import org.jetbrains.compose.web.ExperimentalComposeWebApi
import org.jetbrains.compose.web.css.*
import org.jetbrains.compose.web.css.keywords.auto
import org.jetbrains.compose.web.dom.*

private data class FaqItem(
	val question: String,
	val answer: String,
)

@Composable
fun FaqSection() {
	Style(FaqSectionStyle)

	val questions = listOf(
		FaqItem(
			"How does Kore handle variables, if/else conditions, and loops?",
			"This is the most important concept in Kore. Standard Kotlin variables (`val`/`var`) and loops (`for`/`while`) are evaluated at compile-time to generate your datapack. To handle actual in-game logic at runtime, Kore provides built-in abstractions over Minecraft's scoreboards, command macros, and data storages. You write Kotlin, but Kore correctly maps your logic to Minecraft's execution engine. See the [Runtime Logic](/docs/concepts/runtime-logic) guide for the full picture."
		),
		FaqItem(
			"Does Kore add overhead to the generated datapack?",
			"No. Kore is a **build-time** tool. It acts as a smart generator that compiles your Kotlin code down to raw, native JSON and MCFunction files. There is no 'Kore runtime' or plugin required on your server. The output is exactly what you would have written by hand, just generated faster and without typos."
		),
		FaqItem(
			"What if the DSL doesn't cover something I need?",
			"Any function body accepts a raw command line through `addLine(\"...\")`, so an unsupported or brand-new command is a one-line escape hatch rather than a blocker. The same applies to data-driven files: you keep full low-level control, and you can open an issue so the typed API catches up."
		),
		FaqItem(
			"Do I have to rewrite my existing datapack all at once?",
			"No. Kore generates a normal datapack, so you can port it slice by slice: move one system over, generate, and let the rest of your hand-written pack keep running next to it. The [migration guide](/docs/guides/from-datapacks-to-kore) walks through the vanilla-to-Kore mapping and a sensible order to follow."
		),
		FaqItem(
			"Do I need to know Kotlin or Gradle already?",
			"Not really. Kore's DSL mirrors Minecraft's own structure, so if you can read a `.mcfunction` file you can read it, and your IDE autocompletes every command, item and enum. For the build side, the [Kore Template](https://github.com/Kore-Minecraft/Kore-Template) is a working project you clone and run, with nothing to configure by hand. To get a feel for it before installing anything, the [playground](/playground) runs Kore in your browser."
		),
		FaqItem(
			"Can Claude Code or Codex write Kore for me?",
			"Yes. Install the [Kore skill](https://github.com/Kore-Minecraft/Kore-Skill) with `npx skills add Kore-Minecraft/Kore-Skill` and your agent learns the current API, the setup and runnable examples, instead of guessing from an older release. Since Kore checks every pack it generates, the agent can build it and fix its own mistakes. See [AI Agents](/docs/guides/ai-agents)."
		),
		FaqItem(
			"Does Kore keep up with recent Minecraft versions?",
			"Yes. Enums, registries and generated arguments are codegen'd straight from Minecraft's own data, so a version bump is a regeneration rather than a manual rewrite, and recent features like command macros, dialogs and timelines are supported. Every published artifact concatenates both versions: `2.8.0-26.1.2` is Kore 2.8.0 targeting Minecraft 26.1.2, so the game version a build targets is always in the version string. Every release and its notes are on the [Updates](/updates) page."
		),
		FaqItem(
			"Can I use Kore with other datapacks or mods?",
			"Yes for datapacks: by providing [bindings](/docs/advanced/bindings) for them, you can reference their functions and tags from your Kore code. Mods work the same way if you write bindings for the commands and data-driven features they add, but Kore does not ship bindings for any mod currently.",
		),
		FaqItem(
			"Can I also generate Resource Packs with Kore?",
			"Currently, Kore is focused purely on Datapack generation (logic, worldgen, recipes, advancements, tags, etc.). For assets like textures or models, you will still need to handle a separate Resource Pack, though you can structure your Kotlin project to manage both in the same workspace."
		)
	)
	var openedQuestionIndex by remember { mutableStateOf(0) }

	Section({
		classes(HomeSectionStyle.section, FaqSectionStyle.faqContainer)
	}) {
		SectionHeader("Questions people ask first") {
			Markdown("Something else on your mind? Ask on [Discord]($DISCORD_LINK) or browse the [docs](/docs/home).", FaqSectionStyle.faqHint)
		}

		Div({
			classes(FaqSectionStyle.faq)
		}) {
			questions.forEachIndexed { index, item ->
				val isOpen = openedQuestionIndex == index

				Div({
					classes(FaqSectionStyle.faqItem)
					if (isOpen) classes(FaqSectionStyle.faqItemOpened)
				}) {
					Button(attrs = {
						classes(FaqSectionStyle.questionButton)
						attr("aria-expanded", isOpen.toString())
						onClick {
							openedQuestionIndex = if (isOpen) -1 else index
						}
					}) {
						Span({
							classes(FaqSectionStyle.questionText)
						}) {
							Text(item.question)
						}

						Span({
							classes(FaqSectionStyle.questionIndicator)
							if (isOpen) classes(FaqSectionStyle.questionIndicatorOpened)
						}) {
							LucideChevronRight()
						}
					}

					Div({
						classes(FaqSectionStyle.answerWrapper)
						if (isOpen) classes(FaqSectionStyle.answerWrapperOpened)
						attr("aria-hidden", (!isOpen).toString())
					}) {
						Div({
							classes(FaqSectionStyle.answerInner)
							if (isOpen) classes(FaqSectionStyle.answerInnerOpened)
						}) {
							Markdown(item.answer, FaqSectionStyle.answer)
						}
					}
				}
			}
		}
	}
}

@OptIn(ExperimentalComposeWebApi::class)
object FaqSectionStyle : StyleSheet() {
	val faqContainer by style {
		display(DisplayStyle.Flex)
		flexDirection(FlexDirection.Column)
	}

	val faqHint by style {
		color(LandingVars.Muted.value())
		fontSize(1.1.cssRem)
		margin(0.px)
	}

	val faq by style {
		borderTop(1.px, LineStyle.Solid, LandingVars.Border.value())
		display(DisplayStyle.Flex)
		flexDirection(FlexDirection.Column)
		marginX(auto)
		maxWidth(54.cssRem)
		width(100.percent)
	}

	val faqItem by style {
		borderBottom(1.px, LineStyle.Solid, LandingVars.Border.value())
		overflow(Overflow.Hidden)
		padding(1.1.cssRem, 1.cssRem)
		transition(0.25.s, "background-color")
	}

	val faqItemOpened by style {
		backgroundColor(LandingVars.Accent.value().alpha(0.07))
	}

	val questionButton by style {
		width(100.percent)
		display(DisplayStyle.Flex)
		justifyContent(org.jetbrains.compose.web.css.JustifyContent.SpaceBetween)
		alignItems(org.jetbrains.compose.web.css.AlignItems.Center)
		gap(1.cssRem)
		backgroundColor(Color.transparent)
		border(0.px, LineStyle.Solid, Color.transparent)
		padding(0.px)
		color(LandingVars.Text.value())
		cursor(Cursor.Pointer)
		textAlign(TextAlign.Left)
		fontFamily("inherit")
		fontSize(1.05.cssRem)
		fontWeight(600)
		tapHighlightColor(Color.transparent)

		hover(self) style {
			color(LandingVars.Accent.value())
		}

		mdMax(self) {
			fontSize(1.cssRem)
		}
	}

	val questionText by style {
		flex(1)
	}

	val questionIndicator by style {
		color(LandingVars.Accent.value())
		display(DisplayStyle.Flex)
		alignItems(org.jetbrains.compose.web.css.AlignItems.Center)
		fontSize(1.6.cssRem)
		fontWeight(FontWeight.Normal)
		lineHeight(1)
		justifyContent(org.jetbrains.compose.web.css.JustifyContent.Center)
		transition(0.25.s, "color", "transform")
		width(1.4.cssRem)

		child(self, type("svg")) style {
			width(1.35.cssRem)
			height(1.35.cssRem)
		}
	}

	val questionIndicatorOpened by style {
		transform {
			rotate(90.deg)
		}
	}

	val answerWrapper by style {
		display(DisplayStyle.Grid)
		gridTemplateRows(GridEntry.TrackSize(0.fr))
		opacity(0)
		overflow(Overflow.Hidden)
		transition(0.2.s, "grid-template-rows", "opacity", "visibility")
		visibility(Visibility.Hidden)
	}

	val answerWrapperOpened by style {
		gridTemplateRows(GridEntry.TrackSize(1.fr))
		opacity(1)
		visibility(Visibility.Visible)
	}

	val answerInner by style {
		minHeight(0.px)
		overflow(Overflow.Hidden)
		transition(0.2.s, "transform")
		transform {
			translateY((-8).px)
		}
	}

	val answerInnerOpened by style {
		transform {
			translateY(0.px)
		}
	}

	val answer by style {
		fontSize(1.02.cssRem)
		fontWeight(FontWeight.Normal)
		color(LandingVars.Muted.value())
		lineHeight(1.6)
		marginTop(0.8.cssRem)
		marginBottom(0.px)
		paddingLeft(0.px)

		mdMax(self) {
			fontSize(0.98.cssRem)
		}
	}
}
