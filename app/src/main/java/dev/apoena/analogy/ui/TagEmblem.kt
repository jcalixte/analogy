package dev.apoena.analogy.ui

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val EmblemSize = 200.dp
private val EmblemCore = 80.dp
private val EmblemIcon = 36.dp
private val RingStroke = 1.5.dp
private const val RINGS = 3
private const val RING_ALPHA = 0.7f
private const val RIPPLE_MILLIS = 2400

/**
 * Rings travel outward while the phone is listening for a tag and stand still when it is not, so
 * the motion means "hold it here now" rather than decorating the wait. Once the tag has done its
 * job, [doneColor] and [doneIcon] say what that job was, which is not always good news.
 */
@Composable
fun TagEmblem(
    listening: Boolean,
    done: Boolean,
    doneColor: Color,
    onDoneColor: Color,
    doneIcon: ImageVector = Icons.Rounded.Check,
) {
    val scheme = MaterialTheme.colorScheme
    val phase = if (listening && !rememberReducedMotion()) {
        val ripple = rememberInfiniteTransition(label = "listening")
        ripple.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(RIPPLE_MILLIS, easing = LinearEasing), RepeatMode.Restart),
            label = "ripple",
        ).value
    } else {
        0f
    }
    val ringColor = when {
        done -> doneColor
        listening -> scheme.primary
        else -> scheme.outline
    }
    Box(Modifier.size(EmblemSize), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val inner = EmblemCore.toPx() / 2
            val outer = size.minDimension / 2 - RingStroke.toPx()
            repeat(RINGS) { ring ->
                val travelled = (phase + ring.toFloat() / RINGS) % 1f
                drawCircle(
                    color = ringColor,
                    radius = inner + (outer - inner) * travelled,
                    alpha = (1f - travelled) * RING_ALPHA,
                    style = Stroke(RingStroke.toPx()),
                )
            }
        }
        Box(
            Modifier
                .size(EmblemCore)
                .background(if (done) doneColor else scheme.surfaceContainerHigh, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (done) doneIcon else Icons.Rounded.Nfc,
                contentDescription = null,
                tint = when {
                    done -> onDoneColor
                    listening -> scheme.primary
                    else -> scheme.onSurfaceVariant
                },
                modifier = Modifier.size(EmblemIcon),
            )
        }
    }
}

/** True when the system has animations switched off, which is Android's reduced-motion setting. */
@Composable
private fun rememberReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}
