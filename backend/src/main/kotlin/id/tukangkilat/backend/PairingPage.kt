package id.tukangkilat.backend

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.URLEncoder

/**
 * Self-service pairing page served at /pair.
 *
 * The page shows a QR that the phone camera opens as `tukangkilat://server?url=...`,
 * which the app stores as its backend address. Open the page through the address the
 * phone should use (LAN IP or tunnel URL) so the QR carries exactly that address.
 */
object PairingPage {

    /** First private IPv4 address of this machine, used when the page opens on localhost. */
    fun lanAddress(): String? = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .mapNotNull { it.hostAddress }
            .firstOrNull { isPrivate(it) }
    }.getOrNull()

    private fun isPrivate(host: String): Boolean =
        host.startsWith("192.168.") || host.startsWith("10.") ||
            Regex("^172\\.(1[6-9]|2[0-9]|3[01])\\.").containsMatchIn(host)

    private fun isLoopback(host: String): Boolean =
        host == "localhost" || host == "127.0.0.1" || host == "::1" || host.startsWith("127.")

    /**
     * Address to encode. A query override wins, then the host header. Loopback is
     * replaced by the LAN address because a phone cannot reach the laptop's localhost.
     */
    fun resolveUrl(hostHeader: String?, port: Int, requested: String?): String {
        if (!requested.isNullOrBlank()) return requested.trim().trimEnd('/')
        val raw = hostHeader?.trim().orEmpty()
        if (raw.isBlank()) return "http://${lanAddress() ?: "localhost"}:$port"
        val host = raw.substringBefore(':')
        val givenPort = raw.substringAfter(':', "").toIntOrNull()
        if (isLoopback(host)) return "http://${lanAddress() ?: "localhost"}:${givenPort ?: port}"
        // A tunnel host comes from the internet and must be https; a raw IP is a LAN address.
        val isIp = host.count { it == '.' } == 3
        val scheme = if (isIp || host.endsWith(".lan")) "http" else "https"
        // Only a LAN address keeps the local port. A tunnel host has its own public port.
        val effectivePort = givenPort ?: if (scheme == "http") port else -1
        val portPart = when {
            effectivePort <= 0 -> ""
            scheme == "https" && effectivePort == 443 -> ""
            scheme == "http" && effectivePort == 80 -> ""
            else -> ":$effectivePort"
        }
        return "$scheme://$host$portPart"
    }

    fun deepLink(serverUrl: String): String =
        "tukangkilat://server?url=" + URLEncoder.encode(serverUrl, "UTF-8")

    /** Inline SVG QR. Pure zxing plus string building, so no AWT or ImageIO is needed. */
    fun qrSvg(content: String, size: Int = 280, margin: Int = 2): String {
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to margin
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints)
        val path = StringBuilder()
        for (y in 0 until matrix.height) {
            for (x in 0 until matrix.width) {
                if (matrix[x, y]) path.append("M$x ${y}h1v1h-1z")
            }
        }
        return "<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 ${matrix.width} ${matrix.height}' " +
            "width='$size' height='$size' shape-rendering='crispEdges' role='img' aria-label='QR pairing'>" +
            "<rect width='100%' height='100%' fill='#ffffff'/>" +
            "<path d='$path' fill='#000000'/></svg>"
    }

    private fun escape(value: String): String = value
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;")

    fun html(serverUrl: String): String {
        val link = deepLink(serverUrl)
        return """
<!doctype html>
<html lang="id">
<head>
<meta charset="utf-8"/>
<meta name="viewport" content="width=device-width, initial-scale=1"/>
<title>Pairing HP - Tukang Kilat</title>
<style>
  body { margin: 0; font-family: system-ui, sans-serif; background: #0f1b2b; color: #f5f7fa; }
  main { max-width: 520px; margin: 0 auto; padding: 24px 20px 40px; }
  h1 { font-size: 22px; margin: 0 0 6px; }
  p { color: #b8c4d2; font-size: 14px; line-height: 1.5; margin: 8px 0; }
  .card { background: #1b2a3d; border: 1px solid #2d3f56; border-radius: 16px; padding: 18px; text-align: center; margin: 18px 0; }
  .url { font-family: ui-monospace, monospace; font-size: 15px; color: #ffb24d; word-break: break-all; }
  form { display: flex; gap: 8px; margin-top: 14px; }
  input { flex: 1; padding: 10px 12px; border-radius: 10px; border: 1px solid #2d3f56; background: #0f1b2b; color: #f5f7fa; font-size: 14px; }
  button { padding: 10px 14px; border-radius: 10px; border: 0; background: #ff7a1a; color: #101010; font-weight: 700; }
  ol { color: #d6dee8; font-size: 14px; line-height: 1.7; padding-left: 20px; }
  .hint { font-size: 12px; color: #8fa0b4; }
</style>
</head>
<body>
<main>
  <h1>Tukang Kilat - Pairing HP</h1>
  <p>Pindai QR di bawah dengan <b>kamera HP</b>, lalu pilih buka Tukang Kilat. Aplikasi otomatis memakai alamat server ini.</p>

  <div class="card">
    ${qrSvg(link)}
    <p class="url">${escape(serverUrl)}</p>
  </div>

  <ol>
    <li>Buka kamera HP dan arahkan ke QR.</li>
    <li>Ketuk tautan <b>tukangkilat://server</b> yang muncul.</li>
    <li>Ulangi di HP kedua bila perlu.</li>
  </ol>

  <p class="hint">QR ini hanya berisi alamat server, bukan kata sandi. Kedua HP harus memakai alamat yang sama agar data dan daftar tukang terlihat sama.</p>

  <form method="get" action="/pair">
    <input name="url" value="${escape(serverUrl)}" aria-label="Alamat server"/>
    <button type="submit">Buat QR</button>
  </form>
  <p class="hint">Bila halaman ini terbuka lewat alamat yang salah (misalnya localhost), tempel alamat yang benar lalu tekan Buat QR.</p>
</main>
</body>
</html>
""".trimIndent()
    }
}
