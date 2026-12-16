package id.tukangkilat.app

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import id.tukangkilat.app.data.api.BaseUrlInterceptor
import id.tukangkilat.app.data.local.ServerConfigManager
import id.tukangkilat.app.data.local.UiPreferencesManager
import id.tukangkilat.app.ui.TukangKilatApp
import id.tukangkilat.app.ui.theme.TukangKilatTheme
import id.tukangkilat.app.ui.theme.ThemeMode
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var uiPreferences: UiPreferencesManager
    @Inject lateinit var serverConfig: ServerConfigManager

    private var pendingOrderId by mutableStateOf<Long?>(null)
    private var pendingViewIntent by mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingOrderId = intent?.orderIdExtra()
        applyServerPair(intent)
        pendingViewIntent = intent?.viewIntent()?.takeUnless { it.isServerPair() }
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
        applyServerPair(intent)
        intent.viewIntent()?.takeUnless { it.isServerPair() }?.let { pendingViewIntent = it }
    }

    private fun Intent.orderIdExtra(): Long? = getLongExtra("orderId", 0L).takeIf { it > 0 }

    /** A tukangkilat:// link that the navigation graph knows how to route. */
    private fun Intent.viewIntent(): Intent? =
        takeIf { action == Intent.ACTION_VIEW && data != null }

    /** tukangkilat://server?url=... comes from the /pair QR page and only sets the server. */
    private fun Intent.isServerPair(): Boolean {
        val data = data ?: return false
        return action == Intent.ACTION_VIEW && data.scheme == "tukangkilat" && data.host == "server"
    }

    private fun applyServerPair(intent: Intent?) {
        val data = intent?.takeIf { it.isServerPair() }?.data ?: return
        val url = data.getQueryParameter("url") ?: return
        lifecycleScope.launch {
            if (serverConfig.save(url)) {
                BaseUrlInterceptor.invalidate()
                Toast.makeText(this@MainActivity, "Alamat server disimpan: $url", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(this@MainActivity, "Alamat server tidak valid: $url", Toast.LENGTH_LONG).show()
            }
        }
    }
}
