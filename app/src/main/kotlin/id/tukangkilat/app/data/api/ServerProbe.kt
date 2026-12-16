package id.tukangkilat.app.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Quick reachability check for the "Alamat server" dialogs.
 * Plain HttpURLConnection: no Retrofit, no auth, no interceptor rewriting.
 */
object ServerProbe {

    /** Calls `<url>/health` and returns a short human-readable result. */
    suspend fun probe(serverUrl: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val base = serverUrl.trim().trimEnd('/')
            require(base.startsWith("http://") || base.startsWith("https://")) {
                "Alamat harus diawali http:// atau https://"
            }
            val conn = URL("$base/health").openConnection() as HttpURLConnection
            conn.connectTimeout = 4_000
            conn.readTimeout = 4_000
            conn.requestMethod = "GET"
            try {
                val code = conn.responseCode
                if (code in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }.take(160)
                    "Terhubung ($code): $body"
                } else {
                    throw IllegalStateException("Server menjawab kode $code")
                }
            } finally {
                conn.disconnect()
            }
        }
    }
}
