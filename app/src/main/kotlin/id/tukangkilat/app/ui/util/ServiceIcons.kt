package id.tukangkilat.app.ui.util

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalLaundryService
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Maps a backend service icon code to a Material icon.
 * Unknown codes fall back to a bolt so a new service never crashes the UI.
 */
fun serviceIcon(code: String): ImageVector = when (code) {
    "water_drop", "drain", "shower", "wc", "pump", "pipa" -> Icons.Filled.WaterDrop
    "ac_unit", "ac_clean", "ac_install", "freon", "fridge", "ac" -> Icons.Filled.AcUnit
    "lightbulb" -> Icons.Filled.Lightbulb
    "fan" -> Icons.Filled.Air
    "washer" -> Icons.Filled.LocalLaundryService
    "weld" -> Icons.Filled.Whatshot
    "cctv" -> Icons.Filled.Videocam
    "stove" -> Icons.Filled.LocalFireDepartment
    else -> Icons.Filled.ElectricBolt
}
