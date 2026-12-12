package dev.apoena.analogy.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.min
import dev.apoena.analogy.domain.GRANT_SIZE_CEILING_MINUTES

/** One tick per minute, and the ceiling is sixty: the dial is a clock face with nothing to add. */
private const val TICKS = GRANT_SIZE_CEILING_MINUTES
private const val DEGREES_PER_TICK = 360f / TICKS

/** How much of the dial's width the numeral is tall. It shrinks with the dial, not with the font scale. */
private const val NUMERAL_TO_DIAL = 0.34f

private val MarkerWidth = 8.dp
private val MarkerHeight = 6.dp
private val MarkerGap = 4.dp

/** A tick is drawn in one of three states, and no state differs from another by colour alone. */
private class TickStyle(val length: Dp, val stroke: Dp)

private val Beyond = TickStyle(length = 8.dp, stroke = 1.5.dp)
private val Granted = TickStyle(length = 12.dp, stroke = 2.dp)
private val Lit = TickStyle(length = 20.dp, stroke = 3.dp)

private const val BALANCE_MILLIS = 300
private const val GRANT_MILLIS = 150

/**
 * The Balance, read like a minute hand: the last lit tick points at the minutes left. The ticks
 * up to the Grant Size stand a little taller than the rest, with a pip marking where a Grant
 * would set the Balance, so moving the Grant Size is visible on the same face.
 *
 * [live] is false whenever the Balance is not what stands between you and a Blocked App. The lit
 * ticks then lose the accent, and the line of text under the dial says why.
 */
@Composable
fun BalanceDial(
    balanceMinutes: Int,
    grantSizeMinutes: Int,
    live: Boolean,
    modifier: Modifier = Modifier,
) {
    val lit by animateFloatAsState(
        balanceMinutes.toFloat(), tween(BALANCE_MILLIS), label = "balance",
    )
    val granted by animateFloatAsState(
        grantSizeMinutes.toFloat(), tween(GRANT_MILLIS), label = "grant size",
    )
    val scheme = MaterialTheme.colorScheme
    val litColor by animateColorAsState(
        if (live) scheme.primary else scheme.onSurfaceVariant, tween(BALANCE_MILLIS), label = "lit",
    )
    val grantedColor = scheme.outline
    val beyondColor = scheme.outlineVariant

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = "Balance: $balanceMinutes minutes left. " +
                    "A Grant sets it to $grantSizeMinutes minutes."
            },
        contentAlignment = Alignment.Center,
    ) {
        val dial = min(maxWidth, Size.dial)
        Box(Modifier.size(dial), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val markerRoom = (MarkerHeight + MarkerGap).toPx()
                val outer = size.minDimension / 2 - markerRoom
                for (minute in 1..TICKS) {
                    val isLit = (lit - (minute - 1)).coerceIn(0f, 1f)
                    val isGranted = (granted - (minute - 1)).coerceIn(0f, 1f)
                    val length = lerp(lerp(Beyond.length, Granted.length, isGranted), Lit.length, isLit)
                    val stroke = lerp(lerp(Beyond.stroke, Granted.stroke, isGranted), Lit.stroke, isLit)
                    val color = lerp(lerp(beyondColor, grantedColor, isGranted), litColor, isLit)
                    rotate(minute * DEGREES_PER_TICK) {
                        drawLine(
                            color = color,
                            start = Offset(center.x, center.y - outer),
                            end = Offset(center.x, center.y - outer + length.toPx()),
                            strokeWidth = stroke.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }
                // A pip outside the track, pointing in at the tick a Grant would reach.
                rotate(granted * DEGREES_PER_TICK) {
                    val half = MarkerWidth.toPx() / 2
                    val pip = Path().apply {
                        moveTo(center.x - half, center.y - outer - markerRoom)
                        lineTo(center.x + half, center.y - outer - markerRoom)
                        lineTo(center.x, center.y - outer - MarkerGap.toPx())
                        close()
                    }
                    drawPath(pip, litColor)
                }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Space.xs),
            ) {
                val numeral = with(LocalDensity.current) { (dial * NUMERAL_TO_DIAL).toSp() }
                Text(
                    balanceMinutes.toString(),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = numeral,
                        lineHeight = numeral,
                    ),
                )
                Text(
                    "MIN LEFT",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
