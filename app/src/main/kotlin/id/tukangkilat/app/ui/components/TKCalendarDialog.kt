package id.tukangkilat.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import id.tukangkilat.app.ui.theme.TKShape
import id.tukangkilat.app.ui.theme.TKSpacing
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Compact month calendar in a dialog. Past dates are disabled and today is outlined.
 * Replaces the stock Material date picker so the look matches the rest of the app.
 */
@Composable
fun TKCalendarDialog(
    initial: LocalDate,
    minDate: LocalDate = LocalDate.now(),
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    var month by remember { mutableStateOf(YearMonth.from(initial)) }
    var selected by remember { mutableStateOf(initial) }
    val locale = Locale.forLanguageTag("id")
    val monthLabel = month.atDay(1)
        .format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))
        .replaceFirstChar { it.uppercase() }
    val weekLabels = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
    val scheme = MaterialTheme.colorScheme
    val today = LocalDate.now()

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = TKShape.Sheet, color = scheme.surface) {
            Column(Modifier.fillMaxWidth().padding(TKSpacing.Sm)) {
                Text("Pilih tanggal", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(TKSpacing.Xs))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { month = month.minusMonths(1) },
                        enabled = month.isAfter(YearMonth.from(minDate))
                    ) { Icon(Icons.Filled.ChevronLeft, "Bulan sebelumnya") }
                    Text(
                        monthLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { month = month.plusMonths(1) }) {
                        Icon(Icons.Filled.ChevronRight, "Bulan berikutnya")
                    }
                }
                Row(Modifier.fillMaxWidth()) {
                    weekLabels.forEach {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                val daysInMonth = month.lengthOfMonth()
                val offset = month.atDay(1).dayOfWeek.value - 1
                for (row in 0 until 6) {
                    Row(Modifier.fillMaxWidth()) {
                        for (col in 0 until 7) {
                            val dayNumber = row * 7 + col - offset + 1
                            val date = if (dayNumber in 1..daysInMonth) month.atDay(dayNumber) else null
                            Box(
                                Modifier.weight(1f).aspectRatio(1f).padding(2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (date != null) {
                                    val enabled = !date.isBefore(minDate)
                                    val isSelected = date == selected
                                    val shape = CircleShape
                                    Box(
                                        Modifier.fillMaxSize().clip(shape)
                                            .background(if (isSelected) scheme.primary else Color.Transparent)
                                            .then(
                                                if (date == today && !isSelected) Modifier.border(1.dp, scheme.primary, shape)
                                                else Modifier
                                            )
                                            .clickable(enabled = enabled) { selected = date },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            "${date.dayOfMonth}",
                                            color = when {
                                                isSelected -> scheme.onPrimary
                                                !enabled -> scheme.onSurfaceVariant.copy(alpha = 0.4f)
                                                else -> scheme.onSurface
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(TKSpacing.Xs))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Batal") }
                    TextButton(onClick = { onConfirm(selected) }) { Text("Pilih tanggal") }
                }
            }
        }
    }
}
