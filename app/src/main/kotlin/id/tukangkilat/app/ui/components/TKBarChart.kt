package id.tukangkilat.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

/** Lightweight native bar chart with staggered grow-in. No external chart dependency. */
@Composable
fun TKBarChart(
    values: List<Float>,
    labels: List<String>,
    modifier: Modifier = Modifier
) {
    if (values.isEmpty()) return
    val reduceMotion = rememberReduceMotion()
    val progressAnim = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(values) {
        if (reduceMotion) {
            progressAnim.snapTo(1f)
        } else {
            progressAnim.snapTo(0f)
            progressAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(TKMotionDurations.Long, easing = TKMotionEasing.Emphasized)
            )
        }
    }
    val progress = progressAnim.value
    val color = MaterialTheme.colorScheme.tertiary
    val highlight = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    val baseline = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val measurer: TextMeasurer = rememberTextMeasurer()
    val textStyle = MaterialTheme.typography.labelSmall
    val max = (values.maxOrNull() ?: 1f).coerceAtLeast(1f)
    Canvas(modifier.fillMaxWidth().height(140.dp)
        .semantics {
            contentDescription = labels.zip(values).joinToString(", ") { (label, value) ->
                "$label ${if (value % 1f == 0f) value.toInt() else value}"
            }
        }) {
        val count = values.size
        val slot = size.width / count
        val barWidth = slot * 0.45f
        val cornerRadius = (barWidth / 2f).coerceAtMost(26f)
        val chartHeight = size.height - 28f
        drawRect(
            color = baseline,
            topLeft = Offset(0f, chartHeight - 1f),
            size = Size(size.width, 1f)
        )
        values.forEachIndexed { index, value ->
            val left = index * slot + (slot - barWidth) / 2
            // Each bar grows in its own delayed window of the shared progress.
            val localRaw = ((progress - index * 0.06f) / 0.55f).coerceIn(0f, 1f)
            val eased = 1f - (1f - localRaw) * (1f - localRaw) * (1f - localRaw)
            val rawHeight = (value / max) * chartHeight * eased
            // Zero values still leave a small stub so every slot reads as a bar.
            val height = if (rawHeight > 0f) rawHeight else if (eased > 0.02f) 14f * eased else 0f
            drawPath(
                path = topRoundedBarPath(left, 0f, barWidth, chartHeight, cornerRadius),
                color = track
            )
            if (height > 0f) {
                drawPath(
                    path = topRoundedBarPath(left, chartHeight - height, barWidth, height, cornerRadius),
                    color = if (value >= max) highlight else color
                )
            }
            if (index < labels.size) {
                val text = labels[index]
                val layout = measurer.measure(
                    text = text,
                    style = textStyle,
                    constraints = Constraints(maxWidth = slot.toInt().coerceAtLeast(1)),
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    maxLines = 1
                )
                drawText(
                    textLayoutResult = layout,
                    color = labelColor,
                    topLeft = Offset(left - (layout.size.width - barWidth) / 2f, size.height - 22f)
                )
            }
        }
    }
}

/** Bar outline with rounded top corners and square bottom corners sitting on the baseline. */
private fun topRoundedBarPath(left: Float, top: Float, width: Float, height: Float, radius: Float): Path {
    val r = radius.coerceAtMost(width / 2f).coerceAtMost(height)
    return Path().apply {
        moveTo(left, top + height)
        lineTo(left, top + r)
        quadraticBezierTo(left, top, left + r, top)
        lineTo(left + width - r, top)
        quadraticBezierTo(left + width, top, left + width, top + r)
        lineTo(left + width, top + height)
        close()
    }
}
