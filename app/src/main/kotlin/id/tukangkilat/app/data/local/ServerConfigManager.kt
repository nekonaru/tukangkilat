package id.tukangkilat.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import id.tukangkilat.app.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.serverDataStore by preferencesDataStore(name = "tukangkilat_server")

private val KEY_SERVER_URL = stringPreferencesKey("server_url")

/** Stores the backend address chosen at runtime, so one APK works on emulator and on a real device. */
@Singleton
class ServerConfigManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    val serverUrl: Flow<String> = context.serverDataStore.data.map { prefs ->
        prefs[KEY_SERVER_URL]?.takeIf { it.isNotBlank() && isAllowed(it) } ?: BuildConfig.BASE_URL
    }

    suspend fun current(): String = serverUrl.first()

    /** Saves [url] only when it is https or a local-network http address. */
    suspend fun save(url: String): Boolean {
        val trimmed = url.trim().trimEnd('/')
        if (trimmed.isNotBlank() && !isAllowed(trimmed)) return false
        context.serverDataStore.edit { prefs ->
            if (trimmed.isBlank()) prefs.remove(KEY_SERVER_URL)
            else prefs[KEY_SERVER_URL] = trimmed
        }
        return true
    }

    /** Plain http is accepted only for loopback, private LAN and `.lan` hosts. */
    fun isAllowed(url: String): Boolean {
        val uri = runCatching { java.net.URI(url) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        val host = uri.host?.lowercase() ?: return false
        return when (scheme) {
            "https" -> true
            "http" -> isLocalHost(host)
            else -> false
        }
    }

    companion object {
        /** Deep link understood by MainActivity: tukangkilat://server?url=... */
        fun deepLink(serverUrl: String): String =
            "tukangkilat://server?url=" + java.net.URLEncoder.encode(serverUrl.trim().trimEnd('/'), "UTF-8")
    }

    private fun isLocalHost(host: String): Boolean {
        if (host == "localhost" || host.endsWith(".lan") || host == "10.0.2.2") return true
        val parts = host.split('.').mapNotNull { it.toIntOrNull() }
        if (parts.size != 4 || parts.any { it !in 0..255 }) return false
        return parts[0] == 127 || parts[0] == 10 ||
            (parts[0] == 192 && parts[1] == 168) ||
            (parts[0] == 172 && parts[1] in 16..31)
    }
}
