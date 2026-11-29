package id.tukangkilat.backend

import id.tukangkilat.shared.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.transactions.transaction

/** v7: chat features built on the existing direct message store. */
object ChatWiringService {

    fun setPinned(userId: Long, messageId: Long, pinned: Boolean) = transaction {
        val row = DirectMessagesTable.selectAll().where { DirectMessagesTable.id eq messageId }
            .singleOrNull() ?: throw NotFoundException("Pesan tidak ditemukan")
        if (row[DirectMessagesTable.senderId] != userId &&
            row[DirectMessagesTable.consumerId] != userId &&
            row[DirectMessagesTable.technicianId] != userId
        ) throw ForbiddenException("Bukan pesanan Anda")
        DirectMessagesTable.update({ DirectMessagesTable.id eq messageId }) { it[this.pinned] = pinned }
    }

    fun export(userId: Long, peerId: Long): String = transaction {
        val rows = DirectMessagesTable.selectAll().where {
            ((DirectMessagesTable.consumerId eq userId) and (DirectMessagesTable.technicianId eq peerId)) or
                ((DirectMessagesTable.consumerId eq peerId) and (DirectMessagesTable.technicianId eq userId))
        }.orderBy(DirectMessagesTable.createdAt to SortOrder.ASC).toList()
        buildString {
            append("Riwayat percakapan Tukang Kilat\n")
            rows.forEach { row ->
                val sender = if (row[DirectMessagesTable.senderId] == userId) "Saya" else "Lawan bicara"
                val body = if (row[DirectMessagesTable.cipher] == "XOR1")
                    ChatCryptoService.decrypt(
                        row[DirectMessagesTable.consumerId], row[DirectMessagesTable.technicianId],
                        row[DirectMessagesTable.body]
                    )
                else row[DirectMessagesTable.body]
                append("${row[DirectMessagesTable.createdAt]} [$sender] $body\n")
            }
        }
    }

    suspend fun notifyTyping(from: Long, peerId: Long) {
        if (!ChatCryptoService.isQuiet(peerId)) {
            WsHub.sendTo(peerId, WsEvent(WsEventType.CHAT_TYPING, null))
        }
    }
}
