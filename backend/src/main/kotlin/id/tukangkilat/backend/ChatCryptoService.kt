package id.tukangkilat.backend

import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.transactions.transaction
import java.security.MessageDigest
import java.util.Base64

/**
 * Simulated end-to-end encryption for direct chat. The key is derived locally from the
 * conversation pair, so no external key service is involved.
 */
object ChatCryptoService {

    private fun conversationKey(a: Long, b: Long): ByteArray {
        val pair = if (a < b) "$a:$b" else "$b:$a"
        return MessageDigest.getInstance("SHA-256").digest(("tukangkilat:chat:$pair").toByteArray(Charsets.UTF_8))
    }

    fun encrypt(a: Long, b: Long, text: String): String {
        val key = conversationKey(a, b)
        val bytes = text.toByteArray(Charsets.UTF_8)
        val out = ByteArray(bytes.size)
        for (i in bytes.indices) out[i] = (bytes[i].toInt() xor key[i % key.size].toInt()).toByte()
        return Base64.getEncoder().encodeToString(out)
    }

    fun decrypt(a: Long, b: Long, encoded: String): String = try {
        val key = conversationKey(a, b)
        val bytes = Base64.getDecoder().decode(encoded)
        val out = ByteArray(bytes.size)
        for (i in bytes.indices) out[i] = (bytes[i].toInt() xor key[i % key.size].toInt()).toByte()
        String(out, Charsets.UTF_8)
    } catch (_: Exception) {
        encoded
    }

    fun reveal(consumerId: Long, technicianId: Long, body: String, cipher: String): String =
        if (cipher == "XOR1") decrypt(consumerId, technicianId, body) else body

    /** True when quiet hours from user preferences should suppress a chat push. */
    fun isQuiet(userId: Long): Boolean {
        val prefs = transaction {
            UserPreferencesTable.selectAll().where { UserPreferencesTable.userId eq userId }.singleOrNull()
        } ?: return false
        val start = prefs[UserPreferencesTable.quietStart]
        val end = prefs[UserPreferencesTable.quietEnd]
        if (start.isBlank() || end.isBlank()) return false
        return try {
            val now = java.time.LocalTime.now(java.time.ZoneId.of("Asia/Jakarta"))
            val s = java.time.LocalTime.parse(start)
            val e = java.time.LocalTime.parse(end)
            if (e.isAfter(s)) !now.isBefore(s) && now.isBefore(e)
            else !now.isBefore(s) || now.isBefore(e)
        } catch (_: Exception) { false }
    }
}
