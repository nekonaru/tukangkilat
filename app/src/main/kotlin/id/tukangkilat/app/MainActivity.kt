package id.tukangkilat.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import id.tukangkilat.app.data.local.UiPreferencesManager
import id.tukangkilat.app.ui.TukangKilatApp
import id.tukangkilat.app.ui.theme.TukangKilatTheme
import id.tukangkilat.app.ui.theme.ThemeMode
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var uiPreferences: UiPreferencesManager

    private var pendingOrderId by mutableStateOf<Long?>(null)
    private var pendingViewIntent by mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingOrderId = intent?.orderIdExtra()
        pendingViewIntent = intent?.viewIntent()
        setContent {
            val themeMode by uiPreferences.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.System)
            TukangKilatTheme(themeMode = themeMode) {
                TukangKilatApp(
                    startOrderId = pendingOrderId,
                    onStartOrderConsumed = { pendingOrderId = null },
                    startViewIntent = pendingViewIntent,
                    onStartViewIntentConsumed = { pendingViewIntent = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.orderIdExtra()?.let { pendingOrderId = it }
        intent.viewIntent()?.let { pendingViewIntent = it }
    }

    private fun Intent.orderIdExtra(): Long? = getLongExtra("orderId", 0L).takeIf { it > 0 }

    /** A tukangkilat:// link that the navigation graph knows how to route. */
    private fun Intent.viewIntent(): Intent? =
        takeIf { action == Intent.ACTION_VIEW && data != null }
}
