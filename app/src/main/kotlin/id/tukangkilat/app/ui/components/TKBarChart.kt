package id.tukangkilat.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Lightweight native bar chart. No external chart dependency. */
@Composable
fun TKBarChart(
    values: List<Float>,
    labels: List<String>,
    modifier: Modifier = Modifier
) {
    if (values.isEmpty()) return
    val color = MaterialTheme.colorScheme.tertiary
    val track = MaterialTheme.colorScheme.surfaceVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val measurer: TextMeasurer = rememberTextMeasurer()
    val textStyle = MaterialTheme.typography.labelSmall
    val max = (values.maxOrNull() ?: 1f).coerceAtLeast(1f)
    Canvas(modifier.fillMaxWidth().height(140.dp)
        .semantics { contentDescription = labels.joinToString(", ") }) {
        val count = values.size
        val slot = size.width / count
        val barWidth = slot * 0.55f
        values.forEachIndexed { index, value ->
            val left = index * slot + (slot - barWidth) / 2
            val height = (value / max) * (size.height - 28f)
            drawRect(
                color = track,
                topLeft = Offset(left, 0f),
                size = Size(barWidth, size.height - 28f)
            )
            drawRect(
                color = color,
                topLeft = Offset(left, size.height - 28f - height),
                size = Size(barWidth, height)
            )
            if (index < labels.size) {
                val text = labels[index].take(8)
                val layout = measurer.measure(text, textStyle)
                drawText(
                    textLayoutResult = layout,
                    color = labelColor,
                    topLeft = Offset(left - (layout.size.width - barWidth) / 2f, size.height - 22f)
                )
            }
        }
    }
}
