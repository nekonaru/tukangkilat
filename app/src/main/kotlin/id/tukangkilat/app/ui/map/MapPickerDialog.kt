package id.tukangkilat.app.ui.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import id.tukangkilat.app.ui.components.TKButton
import id.tukangkilat.app.ui.theme.TKShape
import id.tukangkilat.app.ui.theme.TKSpacing
import java.util.Locale

/**
 * Full map picker: tap the map or drag the pin, then confirm the coordinates.
 * Used by the order form so a wrong geocoded address can be corrected by hand.
 */
@Composable
fun MapPickerDialog(
    initialLat: Double,
    initialLng: Double,
    onDismiss: () -> Unit,
    onConfirm: (lat: Double, lng: Double) -> Unit,
    title: String = "Atur lokasi di peta"
) {
    var lat by remember { mutableStateOf(initialLat) }
    var lng by remember { mutableStateOf(initialLng) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = TKShape.Sheet, color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(TKSpacing.Sm)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.TouchApp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Ketuk peta atau geser pin ke titik yang tepat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(TKSpacing.Xs))
                OsmMap(
                    centerLat = initialLat,
                    centerLng = initialLng,
                    markers = listOf(MapMarker(lat, lng, "Lokasi dipilih", isHome = false)),
                    modifier = Modifier.fillMaxWidth().height(320.dp),
                    zoom = 17.0,
                    onPick = { newLat, newLng -> lat = newLat; lng = newLng }
                )
                Spacer(Modifier.height(TKSpacing.Xs))
                Text(
                    String.format(Locale.US, "Koordinat: %.5f, %.5f", lat, lng),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(TKSpacing.Xs))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("Batal") }
                    TKButton("Pakai lokasi ini", onClick = { onConfirm(lat, lng) })
                }
            }
        }
    }
}
