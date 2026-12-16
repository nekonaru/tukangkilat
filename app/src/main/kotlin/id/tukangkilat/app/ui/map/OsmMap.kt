package id.tukangkilat.app.ui.map

import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.DrawableCompat
import id.tukangkilat.app.BuildConfig
import id.tukangkilat.app.R
import id.tukangkilat.app.ui.theme.TKColor
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker

data class MapMarker(
    val lat: Double,
    val lng: Double,
    val title: String,
    val isHome: Boolean
)

/**
 * Minimal OpenStreetMap view with markers (no API key required).
 *
 * When [onPick] is set the map becomes a picker: a tap moves the target point,
 * the first marker is draggable, and both report the new coordinates.
 */
@Composable
fun OsmMap(
    centerLat: Double,
    centerLng: Double,
    markers: List<MapMarker>,
    modifier: Modifier = Modifier,
    zoom: Double = 16.0,
    onPick: ((lat: Double, lng: Double) -> Unit)? = null
) {
    var lastSignature by remember { mutableStateOf("") }
    val pinTint = TKColor.Orange
    val homeTint = TKColor.Green
    Box(modifier = modifier.clip(RoundedCornerShape(16.dp))) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                Configuration.getInstance().setUserAgentValue(BuildConfig.APPLICATION_ID)
                MapView(context).apply {
                    setTileSource(TileSourceFactory.MAPNIK)
                    setMultiTouchControls(true)
                    layoutParams = android.widget.FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { map ->
                val signature = "$centerLat,$centerLng,$zoom|" +
                    markers.joinToString { "${it.lat},${it.lng},${it.title},${it.isHome}" }
                if (signature == lastSignature) return@AndroidView
                lastSignature = signature
                map.controller.setZoom(zoom)
                map.controller.setCenter(GeoPoint(centerLat, centerLng))
                map.overlays.clear()
                if (onPick != null) {
                    map.overlays.add(MapEventsOverlay(object : MapEventsReceiver {
                        override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                            if (p != null) onPick(p.latitude, p.longitude)
                            return true
                        }

                        override fun longPressHelper(p: GeoPoint?): Boolean {
                            if (p != null) onPick(p.latitude, p.longitude)
                            return true
                        }
                    }))
                }
                markers.forEach { marker ->
                    val iconRes = R.drawable.ic_map_pin
                    val tint = if (marker.isHome) homeTint else pinTint
                    val drawable = context_icon(map.context, iconRes).mutate()
                    val wrapped = DrawableCompat.wrap(drawable)
                    DrawableCompat.setTint(wrapped, tint.toArgb())
                    wrapped.setBounds(0, 0, 84, 84)
                    val m = Marker(map).apply {
                        position = GeoPoint(marker.lat, marker.lng)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        title = marker.title
                        setIcon(wrapped)
                    }
                    if (onPick != null) {
                        m.setDraggable(true)
                        m.setOnMarkerDragListener(object : Marker.OnMarkerDragListener {
                            override fun onMarkerDragStart(marker: Marker?) {}
                            override fun onMarkerDrag(marker: Marker?) {}
                            override fun onMarkerDragEnd(marker: Marker?) {
                                marker?.position?.let { onPick(it.latitude, it.longitude) }
                            }
                        })
                    }
                    map.overlays.add(m)
                }
                map.invalidate()
            }
        )
        Text(
            "© OpenStreetMap contributors",
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(6.dp)
                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
            color = Color.White,
            fontSize = 9.sp
        )
    }
}

private fun context_icon(context: android.content.Context, resId: Int): android.graphics.drawable.Drawable {
    return androidx.core.content.ContextCompat.getDrawable(context, resId)!!
}
