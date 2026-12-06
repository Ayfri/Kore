package io.github.ayfri.kore.website.components.doc

import androidx.compose.runtime.Composable
import com.varabyte.kobweb.compose.css.*
import io.github.ayfri.kore.website.LandingVars
import io.github.ayfri.kore.website.components.mc.mcBackground
import io.github.ayfri.kore.website.utils.alpha
import io.github.ayfri.kore.website.utils.monoFont
import org.jetbrains.compose.web.css.*
import org.jetbrains.compose.web.css.AlignItems
import org.jetbrains.compose.web.dom.*
import kotlin.math.round

private const val MAP_GRID = 8
internal const val TRACER_MAP_MAX_X = 48
internal const val TRACER_MAP_MAX_Z = 8
internal const val TRACER_MAP_MIN_X = -8
internal const val TRACER_MAP_MIN_Z = -24

private fun mapLeft(x: Double) = ((x - TRACER_MAP_MIN_X) / (TRACER_MAP_MAX_X - TRACER_MAP_MIN_X)).coerceIn(0.0, 1.0) * 100
private fun mapTop(z: Double) = ((z - TRACER_MAP_MIN_Z) / (TRACER_MAP_MAX_Z - TRACER_MAP_MIN_Z)).coerceIn(0.0, 1.0) * 100

/** The face of a player, the spawn egg of a mob. */
@Composable
private fun ActorSprite(actor: TracerActor, sizing: StyleScope.() -> Unit) = Span({
	classes(TracerMapStyle.sprite)
	style {
		sizing()
		/** The 8 px face at 8 8 of the 64 px skin: the sheet scaled 8 times, shifted by 1/7 of its free room. */
		if (actor.skin == null) mcBackground("item/zombie_spawn_egg")
		else mcBackground(actor.skin, size = BackgroundSize.of(800.percent, 800.percent), position = CSSPosition(14.2857.percent, 14.2857.percent))
	}
})

/** Top-down view of the scene, north up: a ring per spot where [contexts] run, its executors beside it and a line where each one faces. */
@Composable
internal fun TracerMap(contexts: List<TracerContext>) {
	Style(TracerMapStyle)
	val spots = contexts.groupBy { Triple(round(it.x * 100), round(it.z * 100), it.dimension) }.values

	Div({
		classes(TracerMapStyle.map)
		attr("aria-label", "Top-down map: " + contexts.joinToString("; ") {
			"${it.executor?.name ?: "server"} at ${it.x.tracerShort()} ${it.z.tracerShort()} in ${it.dimension.label}"
		})
		attr("role", "img")
	}) {
		(TRACER_MAP_MIN_X + MAP_GRID until TRACER_MAP_MAX_X step MAP_GRID).forEach { x ->
			Div({
				classes(TracerMapStyle.gridX)
				if (x == 0) classes(TracerMapStyle.axis)
				style { left(mapLeft(x.toDouble()).percent) }
			})
		}
		(TRACER_MAP_MIN_Z + MAP_GRID until TRACER_MAP_MAX_Z step MAP_GRID).forEach { z ->
			Div({
				classes(TracerMapStyle.gridZ)
				if (z == 0) classes(TracerMapStyle.axis)
				style { top(mapTop(z.toDouble()).percent) }
			})
		}
		Span({ classes(TracerMapStyle.compass) }) { Text("north ↑") }

		MapPoint(0.0, 0.0) {
			Span({
				classes(TracerMapStyle.sprite, TracerMapStyle.spawn)
				style { square(20.px) }
			})
		}
		TRACER_ACTORS.forEach { actor -> MapPoint(actor.x, actor.z) { ActorSprite(actor) { square(20.px) } } }

		spots.forEach { spot ->
			val first = spot.first()
			val elsewhere = first.dimension != TracerDimension.OVERWORLD
			spot.map { it.yaw }.distinct().forEach { yaw ->
				Div({
					classes(TracerMapStyle.facing)
					if (elsewhere) classes(TracerMapStyle.elsewhere)
					style {
						left(mapLeft(first.x).percent)
						rotate(yaw.deg)
						top(mapTop(first.z).percent)
					}
				})
			}
			MapPoint(first.x, first.z) {
				Div({
					classes(TracerMapStyle.ring)
					if (elsewhere) classes(TracerMapStyle.elsewhere)
				}) {
					Span({ classes(TracerMapStyle.executors) }) {
						spot.forEach { context ->
							context.executor?.let { ActorSprite(it) { square(14.px) } } ?: Span({ classes(TracerMapStyle.server) }) { Text("server") }
						}
					}
				}
			}
		}
	}

	Div({ classes(TracerMapStyle.legend) }) {
		Span({ classes(TracerMapStyle.legendItem) }) {
			Span({ classes(TracerMapStyle.legendRing) })
			Text("where the rest runs, who runs it beside, the line where it looks")
		}
		TRACER_ACTORS.forEach { actor ->
			Span({ classes(TracerMapStyle.legendItem) }) {
				ActorSprite(actor) { square(14.px) }
				Text("${actor.name} ${actor.x.tracerShort()} ${actor.y.tracerShort()} ${actor.z.tracerShort()}")
			}
		}
		Span({ classes(TracerMapStyle.legendItem) }) {
			Span({
				classes(TracerMapStyle.sprite, TracerMapStyle.spawn)
				style { square(14.px) }
			})
			Text("world spawn 0 64 0")
		}
		if (contexts.any { it.dimension != TracerDimension.OVERWORLD }) Span({ classes(TracerMapStyle.legendItem) }) {
			Span({ classes(TracerMapStyle.legendRing, TracerMapStyle.elsewhere) })
			Text("same, in another dimension, at that dimension's coordinates")
		}
	}
}

/** [content] centered on the block column [x] [z], held at the map's edge when outside it. */
@Composable
private fun MapPoint(x: Double, z: Double, content: @Composable () -> Unit) = Div({
	classes(TracerMapStyle.point)
	style {
		left(mapLeft(x).percent)
		top(mapTop(z).percent)
	}
}) { content() }

private fun StyleScope.square(side: CSSLengthValue) {
	height(side)
	width(side)
}

private object TracerMapStyle : StyleSheet() {
	val axis by style {
		backgroundColor(LandingVars.Muted.value().alpha(0.45))
	}

	val compass by style {
		bottom(0.3.cssRem)
		color(LandingVars.Muted.value())
		fontSize(0.65.cssRem)
		monoFont()
		position(Position.Absolute)
		right(0.5.cssRem)
	}

	/** A context in another dimension than the overworld the map shows. */
	val elsewhere by style {}

	val executors by style {
		alignItems(AlignItems.Center)
		display(DisplayStyle.Flex)
		gap(2.px)
		left(100.percent)
		marginLeft(4.px)
		position(Position.Absolute)
		top(50.percent)
		translate(0.percent, (-50).percent)
	}

	val facing by style {
		backgroundColor(LandingVars.Accent.value())
		height(24.px)
		pointerEvents(PointerEvents.None)
		position(Position.Absolute)
		transformOrigin(TransformOrigin.Top)
		translate((-50).percent, 0.percent)
		width(2.px)
		zIndex(1)

		self + className(elsewhere) style {
			backgroundColor(LandingVars.Gold.value())
		}
	}

	val gridX by style {
		backgroundColor(LandingVars.Border.value())
		bottom(0.px)
		position(Position.Absolute)
		top(0.px)
		width(1.px)
	}

	val gridZ by style {
		backgroundColor(LandingVars.Border.value())
		height(1.px)
		left(0.px)
		position(Position.Absolute)
		right(0.px)
	}

	val legend by style {
		color(LandingVars.Muted.value())
		display(DisplayStyle.Flex)
		flexWrap(FlexWrap.Wrap)
		fontSize(0.72.cssRem)
		gap(0.3.cssRem, 0.9.cssRem)
		monoFont()
	}

	val legendItem by style {
		alignItems(AlignItems.Center)
		display(DisplayStyle.LegacyInlineFlex)
		gap(0.35.cssRem)
	}

	val legendRing by style {
		border(2.px, LineStyle.Solid, LandingVars.Accent.value())
		borderRadius(50.percent)
		boxSizing(BoxSizing.BorderBox)
		flexShrink(0)
		height(14.px)
		width(14.px)

		self + className(elsewhere) style {
			border(2.px, LineStyle.Dashed, LandingVars.Gold.value())
		}
	}

	val map by style {
		aspectRatio(AspectRatio.of(TRACER_MAP_MAX_X - TRACER_MAP_MIN_X, TRACER_MAP_MAX_Z - TRACER_MAP_MIN_Z))
		backgroundColor(LandingVars.Surface.value())
		border(1.px, LineStyle.Solid, LandingVars.Border.value())
		borderRadius(0.6.cssRem)
		overflow(Overflow.Clip)
		position(Position.Relative)
		width(100.percent)
	}

	val point by style {
		position(Position.Absolute)
		translate((-50).percent, (-50).percent)
	}

	val ring by style {
		border(2.px, LineStyle.Solid, LandingVars.Accent.value())
		borderRadius(50.percent)
		boxSizing(BoxSizing.BorderBox)
		height(30.px)
		position(Position.Relative)
		width(30.px)
		zIndex(2)

		self + className(elsewhere) style {
			border(2.px, LineStyle.Dashed, LandingVars.Gold.value())
		}
	}

	val server by style {
		backgroundColor(LandingVars.Pane.value())
		borderRadius(0.25.cssRem)
		color(LandingVars.Text.value())
		fontSize(0.65.cssRem)
		monoFont()
		padding(0.px, 0.25.cssRem)
	}

	val spawn by style {
		mcBackground("item/compass_00")
	}

	val sprite by style {
		display(DisplayStyle.Block)
		flexShrink(0)
	}
}
