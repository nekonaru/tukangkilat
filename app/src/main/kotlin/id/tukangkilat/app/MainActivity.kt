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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingOrderId = intent?.orderIdExtra()
        setContent {
            val themeMode by uiPreferences.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.System)
            TukangKilatTheme(themeMode = themeMode) {
                TukangKilatApp(
                    startOrderId = pendingOrderId,
                    onStartOrderConsumed = { pendingOrderId = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.orderIdExtra()?.let { pendingOrderId = it }
    }

    private fun Intent.orderIdExtra(): Long? = getLongExtra("orderId", 0L).takeIf { it > 0 }
}
