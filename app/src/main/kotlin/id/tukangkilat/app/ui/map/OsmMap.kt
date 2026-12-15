package id.tukangkilat.app.ui.map

import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.DrawableCompat
import id.tukangkilat.app.BuildConfig
import id.tukangkilat.app.R
import id.tukangkilat.app.ui.theme.TKColor
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

data class MapMarker(
    val lat: Double,
    val lng: Double,
    val title: String,
    val isHome: Boolean
)

/** Dark CARTO basemap tiles so the map matches the dark theme. */
private class DarkTileSource : OnlineTileSourceBase(
    "CartoDark", 0, 19, 256, ".png", arrayOf("a", "b", "c", "d")
) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        val x = MapTileIndex.getX(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)
        val z = MapTileIndex.getZoom(pMapTileIndex)
        val sub = ((x + y) % 4 + 4) % 4
        val host = arrayOf("a", "b", "c", "d")[sub]
        return "https://$host.basemaps.cartocdn.com/dark_all/$z/$x/$y.png"
    }
}

/** Minimal OpenStreetMap view with markers (no API key required). */
@Composable
fun OsmMap(
    centerLat: Double,
    centerLng: Double,
    markers: List<MapMarker>,
    modifier: Modifier = Modifier,
    zoom: Double = 16.0
) {
    var lastSignature by remember { mutableStateOf("") }
    var lastDark by remember { mutableStateOf<Boolean?>(null) }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val pinTint = TKColor.Orange
    val homeTint = TKColor.Green
    Box(modifier = modifier.clip(RoundedCornerShape(16.dp))) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                Configuration.getInstance().setUserAgentValue(BuildConfig.APPLICATION_ID)
                MapView(context).apply {
                    setTileSource(if (dark) DarkTileSource() else TileSourceFactory.MAPNIK)
                    setMultiTouchControls(true)
                    layoutParams = android.widget.FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { map ->
                if (dark != lastDark) {
                    map.setTileSource(if (dark) DarkTileSource() else TileSourceFactory.MAPNIK)
                    lastDark = dark
                    lastSignature = ""
                }
                val signature = "$dark,$centerLat,$centerLng,$zoom|" +
                    markers.joinToString { "${it.lat},${it.lng},${it.title},${it.isHome}" }
                if (signature == lastSignature) return@AndroidView
                lastSignature = signature
                map.controller.setZoom(zoom)
                map.controller.setCenter(GeoPoint(centerLat, centerLng))
                map.overlays.clear()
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
                    map.overlays.add(m)
                }
                map.invalidate()
            }
        )
        Text(
            if (dark) "© OpenStreetMap contributors © CARTO" else "© OpenStreetMap contributors",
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
