package io.github.ayfri.kore.website.components.doc

import androidx.compose.runtime.*
import com.varabyte.kobweb.compose.css.*
import com.varabyte.kobweb.compose.ui.Modifier
import com.varabyte.kobweb.compose.ui.modifiers.ariaHidden
import com.varabyte.kobweb.silk.components.icons.lucide.LucideArrowDown
import com.varabyte.kobweb.silk.components.icons.lucide.LucideArrowUp
import com.varabyte.kobweb.silk.components.icons.lucide.LucideX
import io.github.ayfri.kore.website.LandingVars
import io.github.ayfri.kore.website.components.common.HighlightedCode
import io.github.ayfri.kore.website.utils.alpha
import io.github.ayfri.kore.website.utils.monoFont
import org.jetbrains.compose.web.css.*
import org.jetbrains.compose.web.css.AlignItems
import org.jetbrains.compose.web.css.JustifyContent
import org.jetbrains.compose.web.dom.*

private const val TRACER_KOTLIN_ID = "execute-tracer-kotlin"
private const val TRACER_MAX_STEPS = 8
private const val TRACER_MCFUNCTION_ID = "execute-tracer-mcfunction"

private val TRACER_COLUMNS = listOf<(TracerContext) -> String>(
	{ it.executor?.name ?: "server" },
	{ "${it.x.tracerShort()} ${it.y.tracerShort()} ${it.z.tracerShort()}" },
	{ "${it.yaw.tracerShort()} ${it.pitch.tracerShort()}" },
	{ it.dimension.label },
)

/**
 * An editable `execute` chain on a fixed scene: after each subcommand, the contexts running the rest of the chain on a top-down map and
 * in a table, with the Kore code writing the chain and the command it gives.
 */
@Composable
fun ExecuteContextTracer() {
	Style(TracerStyle)
	var preset by remember { mutableStateOf(TRACER_PRESETS.first()) }
	var steps by remember { mutableStateOf(preset.steps) }
	/** The step whose contexts the map shows and the editor edits, 0 being the start of the function. */
	var selected by remember { mutableStateOf(steps.size) }
	val stages = steps.runningFold(listOf(TRACER_SERVER)) { contexts, step -> contexts.flatMap(step::next) }

	fun edit(changed: List<TracerStep>, select: Int) {
		steps = changed
		selected = select.coerceIn(0, changed.size)
	}

	fun move(index: Int, by: Int) = edit(steps.toMutableList().apply { add(index + by, removeAt(index)) }, index + by + 1)

	Div({ classes(DocControlsStyle.widget) }) {
		Div({ classes(DocControlsStyle.panel, DocControlsStyle.presets) }) {
			Span({ classes(DocControlsStyle.controlLabel) }) { Text("pitfalls") }
			PillGroup("Pitfall", TRACER_PRESETS, preset, TracerPreset::label) {
				preset = it
				edit(it.steps, it.steps.size)
			}
			Div({ classes(DocControlsStyle.caption) }) {
				preset.caption.split('`').forEachIndexed { index, part ->
					if (index % 2 == 1) Span({ classes(DocControlsStyle.captionFile) }) { Text(part) } else Text(part)
				}
			}
		}

		Div({ classes(TracerStyle.body) }) {
			Div({ classes(DocControlsStyle.panel, DocControlsStyle.stack, TracerStyle.chainPanel) }) {
				Ol({ classes(TracerStyle.chain) }) {
					TracerRow(null, selected == 0, { selected = 0 })
					steps.forEachIndexed { index, step ->
						TracerRow(step, selected == index + 1, { selected = index + 1 }) {
							IconButton("Move up", index > 0, { move(index, -1) }) { LucideArrowUp(Modifier.ariaHidden()) }
							IconButton("Move down", index < steps.lastIndex, { move(index, 1) }) { LucideArrowDown(Modifier.ariaHidden()) }
							IconButton("Remove", true, { edit(steps.filterIndexed { other, _ -> other != index }, index) }) { LucideX(Modifier.ariaHidden()) }
						}
						if (selected == index + 1) Li({ classes(TracerStyle.editor) }) {
							TracerStepEditor(step) { changed -> edit(steps.mapIndexed { other, it -> if (other == index) changed else it }, selected) }
						}
					}
				}
				if (steps.size < TRACER_MAX_STEPS) ControlField(if (selected == 0) "add at the start" else "add after ${steps[selected - 1].command}") {
					Div({ classes(DocControlsStyle.group) }) {
						TracerStepKind.entries.forEach { kind ->
							Pill(kind.label) { edit(steps.toMutableList().apply { add(selected, kind.create()) }, selected + 1) }
						}
					}
				}
			}

			Div({ classes(DocControlsStyle.stack, TracerStyle.mapPanel) }) {
				Div({ classes(DocControlsStyle.caption) }) {
					if (selected == 0) Text("At the start, the function runs once, as the server at the world spawn.")
					else {
						Text("After ")
						Span({ classes(DocControlsStyle.captionFile) }) { Text(steps[selected - 1].command) }
						Text(
							when (val count = stages[selected].size) {
								0 -> ", nothing is selected: the rest of the chain doesn't run."
								1 -> ", the rest of the chain runs once."
								else -> ", the rest of the chain runs $count times."
							}
						)
					}
				}
				TracerMap(stages[selected])
			}
		}

		HighlightedCode(TRACER_KOTLIN_ID, steps.joinToString("") { "\t${it.kotlin}\n" }.let { "execute {\n$it\trun { say(\"hi\") }\n}" }, "kotlin")
		HighlightedCode(TRACER_MCFUNCTION_ID, (listOf("execute") + steps.map { it.command } + "run say hi").joinToString(" "), "mcfunction")

		Div({ classes(TracerStyle.tableWrap) }) {
			Table {
				Thead {
					Tr { listOf("After", "Contexts", "Executor", "Position", "Rotation", "Dimension").forEach { Th { Text(it) } } }
				}
				Tbody {
					stages.forEachIndexed { index, contexts ->
						Tr({
							classes(TracerStyle.tableRow)
							if (index == selected) classes(TracerStyle.tableRowSelected)
							onClick { selected = index }
						}) {
							Td { Text(if (index == 0) "function start" else steps[index - 1].command) }
							Td { Text(contexts.size.toString()) }
							TRACER_COLUMNS.forEach { column ->
								Td {
									if (contexts.isEmpty()) Text("-")
									contexts.forEachIndexed { line, context ->
										if (line > 0) Br()
										Text(column(context))
									}
								}
							}
						}
					}
				}
			}
		}
	}
}

/** The chain line of [step], the function start when null, selecting it on click, then its [actions]. */
@Composable
private fun TracerRow(step: TracerStep?, selected: Boolean, onSelect: () -> Unit, actions: @Composable () -> Unit = {}) {
	Li({ classes(TracerStyle.row) }) {
		Button({
			classes(TracerStyle.rowCommand)
			if (selected) classes(TracerStyle.rowSelected)
			attr("aria-pressed", selected.toString())
			attr("type", "button")
			onClick { onSelect() }
		}) {
			Text(step?.command ?: "function start")
		}
		actions()
	}
}

@Composable
private fun IconButton(label: String, enabled: Boolean, onClick: () -> Unit, icon: @Composable () -> Unit) {
	Button({
		classes(TracerStyle.iconButton)
		attr("aria-label", label)
		attr("title", label)
		attr("type", "button")
		if (!enabled) attr("disabled", "")
		onClick { onClick() }
	}) {
		icon()
	}
}

@Composable
private fun TracerSelectorPills(selector: TracerSelector, onChange: (TracerSelector) -> Unit) =
	ControlField("target") { PillGroup("Target selector", TracerSelector.entries, selector, TracerSelector::label, onSelect = onChange) }

/** Sliders for a block position, offsets of a few blocks when [relative], else coordinates within the map. */
@Composable
private fun TracerCoordinates(x: Int, y: Int, z: Int, relative: Boolean, onChange: (Int, Int, Int) -> Unit) {
	val range = if (relative) listOf(-8.0..8.0, -8.0..8.0, -8.0..8.0)
	else listOf(TRACER_MAP_MIN_X.toDouble()..TRACER_MAP_MAX_X.toDouble(), 0.0..128.0, TRACER_MAP_MIN_Z.toDouble()..TRACER_MAP_MAX_Z.toDouble())
	val values = listOf(x, y, z)
	listOf("x", "y", "z").forEachIndexed { axis, name ->
		SliderField("execute-tracer-$name", if (relative) "~$name" else name, values[axis].toDouble(), range[axis].start, range[axis].endInclusive, 1.0) { value ->
			values.toMutableList().apply { this[axis] = value.toInt() }.let { (newX, newY, newZ) -> onChange(newX, newY, newZ) }
		}
	}
}

@Composable
private fun TracerStepEditor(step: TracerStep, onChange: (TracerStep) -> Unit) = when (step) {
	is TracerAs -> TracerSelectorPills(step.selector) { onChange(TracerAs(it)) }
	is TracerAt -> TracerSelectorPills(step.selector) { onChange(TracerAt(it)) }
	is TracerIn -> ControlField("dimension") {
		PillGroup("Dimension", TracerDimension.entries, step.dimension, TracerDimension::label) { onChange(TracerIn(it)) }
	}
	is TracerPositioned -> {
		ControlField("coordinates") {
			PillGroup("Coordinates", listOf(true, false), step.relative, { if (it) "relative ~" else "absolute" }) { relative ->
				if (relative != step.relative) onChange(if (relative) TracerPositioned(0, 2, 0, relative = true) else TracerPositioned(0, 64, 0, relative = false))
			}
		}
		TracerCoordinates(step.x, step.y, step.z, step.relative) { x, y, z -> onChange(TracerPositioned(x, y, z, step.relative)) }
	}
	is TracerRotated -> {
		SliderField("execute-tracer-yaw", "yaw", step.yaw.toDouble(), -180.0, 180.0, 15.0) { onChange(TracerRotated(it.toInt(), step.pitch)) }
		SliderField("execute-tracer-pitch", "pitch", step.pitch.toDouble(), -90.0, 90.0, 15.0) { onChange(TracerRotated(step.yaw, it.toInt())) }
	}
}

private object TracerStyle : StyleSheet() {
	val body by style {
		alignItems(AlignItems.FlexStart)
		display(DisplayStyle.Flex)
		flexWrap(FlexWrap.Wrap)
		gap(1.cssRem)
	}

	val chain by style {
		display(DisplayStyle.Flex)
		flexDirection(FlexDirection.Column)
		gap(0.25.cssRem)
		listStyle(ListStyle.None)
		margin(0.px)
		padding(0.px)
	}

	/** Wide enough for `as @e[type=minecraft:zombie]` and its three buttons on one line. */
	val chainPanel by style {
		flexBasis(20.cssRem)
		flexGrow(1)
	}

	val editor by style {
		borderBottom(1.px, LineStyle.Solid, LandingVars.Border.value())
		display(DisplayStyle.Flex)
		flexDirection(FlexDirection.Column)
		gap(0.6.cssRem)
		margin(0.px)
		padding(0.4.cssRem, 0.px, 0.8.cssRem)
	}

	val iconButton by style {
		alignItems(AlignItems.Center)
		backgroundColor(Color.transparent)
		border(0.px)
		borderRadius(0.4.cssRem)
		color(LandingVars.Muted.value())
		cursor(Cursor.Pointer)
		display(DisplayStyle.Flex)
		flexShrink(0)
		height(1.5.cssRem)
		justifyContent(JustifyContent.Center)
		padding(0.px)
		width(1.5.cssRem)

		self + hover style {
			backgroundColor(LandingVars.Card.value())
			color(LandingVars.Text.value())
		}

		self + disabled style {
			opacity(0.3)
			pointerEvents(PointerEvents.None)
		}
	}

	val mapPanel by style {
		flexBasis(22.cssRem)
		flexGrow(1.3)
	}

	val row by style {
		alignItems(AlignItems.Center)
		display(DisplayStyle.Flex)
		gap(0.15.cssRem)
		margin(0.px)
	}

	val rowCommand by style {
		backgroundColor(Color.transparent)
		border(1.px, LineStyle.Solid, Color.transparent)
		borderRadius(0.4.cssRem)
		color(LandingVars.Muted.value())
		cursor(Cursor.Pointer)
		flexGrow(1)
		fontSize(0.8.cssRem)
		minWidth(0.px)
		monoFont()
		padding(0.3.cssRem, 0.5.cssRem)
		textAlign(TextAlign.Left)

		self + hover style {
			color(LandingVars.Text.value())
		}
	}

	val rowSelected by style {
		backgroundColor(LandingVars.Accent.value().alpha(0.14))
		border(1.px, LineStyle.Solid, LandingVars.Accent.value().alpha(0.6))
		color(LandingVars.Text.value())
	}

	val tableRow by style {
		cursor(Cursor.Pointer)
	}

	val tableRowSelected by style {
		backgroundColor(LandingVars.Accent.value().alpha(0.12))
		fontWeight(600)
	}

	val tableWrap by style {
		maxWidth(100.percent)
		overflowX(Overflow.Auto)
	}
}
