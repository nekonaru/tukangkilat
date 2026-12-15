package id.tukangkilat.app.ui.util

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Base64
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import id.tukangkilat.app.ui.theme.TKColor
import java.io.ByteArrayOutputStream

/** Lightweight native signature pad that exports a base64 PNG data URL. */
@Composable
fun SignaturePad(onSaved: (String) -> Unit) {
    val paths = remember { mutableStateListOf<List<Offset>>() }
    val current = remember { mutableStateListOf<Offset>() }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    Column {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(androidx.compose.ui.graphics.Color.White)
                .border(1.dp, TKColor.InkLine, RoundedCornerShape(12.dp))
                .onSizeChanged { canvasSize = it }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { current.add(it) },
                        onDrag = { change, _ ->
                            change.consume()
                            current.add(change.position)
                        },
                        onDragEnd = {
                            if (current.isNotEmpty()) paths.add(current.toList())
                            current.clear()
                        }
                    )
                }
        ) {
            (paths + listOf(current.toList())).forEach { points ->
                when {
                    points.size > 1 -> drawPath(
                        path = smoothPath(points),
                        color = androidx.compose.ui.graphics.Color.Black,
                        style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    points.size == 1 -> drawCircle(
                        color = androidx.compose.ui.graphics.Color.Black,
                        radius = 2f,
                        center = points.first()
                    )
                }
            }
        }
        Row {
            TextButton(onClick = {
                if (current.isNotEmpty()) paths.add(current.toList())
                current.clear()
            }) { Text("Selesai", maxLines = 1) }
            TextButton(onClick = {
                paths.clear()
                current.clear()
            }) { Text("Hapus", maxLines = 1) }
            TextButton(onClick = {
                val finished = paths + listOf(current.toList())
                // Export at canvas pixel size so stroke coordinates are not clipped.
                val bitmap = androidx.core.graphics.createBitmap(
                    canvasSize.width.coerceAtLeast(1),
                    canvasSize.height.coerceAtLeast(1)
                )
                bitmap.eraseColor(Color.WHITE)
                val canvas = android.graphics.Canvas(bitmap)
                val paint = android.graphics.Paint().apply {
                    color = Color.BLACK
                    isAntiAlias = true
                    style = android.graphics.Paint.Style.STROKE
                    strokeWidth = 5f
                    strokeCap = android.graphics.Paint.Cap.ROUND
                    strokeJoin = android.graphics.Paint.Join.ROUND
                }
                finished.forEach { points ->
                    if (points.size > 1) {
                        canvas.drawPath(smoothAndroidPath(points), paint)
                    } else if (points.size == 1) {
                        paint.style = android.graphics.Paint.Style.FILL
                        canvas.drawCircle(points.first().x, points.first().y, 2.5f, paint)
                        paint.style = android.graphics.Paint.Style.STROKE
                    }
                }
                val bytes = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.PNG, 80, bytes)
                onSaved("data:image/png;base64," + Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP))
            }) { Text("Simpan", maxLines = 1) }
        }
    }
}

/** Midpoint quadratic smoothing so strokes curve instead of connecting dots with straight segments. */
private fun smoothPath(points: List<Offset>): Path = Path().apply {
    if (points.isEmpty()) return@apply
    moveTo(points.first().x, points.first().y)
    if (points.size == 2) {
        lineTo(points[1].x, points[1].y)
        return@apply
    }
    for (i in 1 until points.size - 1) {
        val p = points[i]
        val next = points[i + 1]
        quadraticBezierTo(p.x, p.y, (p.x + next.x) / 2f, (p.y + next.y) / 2f)
    }
    lineTo(points.last().x, points.last().y)
}

/** Same smoothing for the exported PNG so the saved signature matches the preview. */
private fun smoothAndroidPath(points: List<Offset>): android.graphics.Path = android.graphics.Path().apply {
    if (points.isEmpty()) return@apply
    moveTo(points.first().x, points.first().y)
    if (points.size == 2) {
        lineTo(points[1].x, points[1].y)
        return@apply
    }
    for (i in 1 until points.size - 1) {
        val p = points[i]
        val next = points[i + 1]
        quadTo(p.x, p.y, (p.x + next.x) / 2f, (p.y + next.y) / 2f)
    }
    lineTo(points.last().x, points.last().y)
}
