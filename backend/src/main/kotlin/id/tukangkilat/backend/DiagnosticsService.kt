package id.tukangkilat.backend

import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.transactions.transaction

/** Local diagnostics snapshot for the quality screen. */
object DiagnosticsService {
    fun snapshot(): Map<String, String> = transaction {
        mapOf(
            "users" to UsersTable.selectAll().count().toString(),
            "orders" to OrdersTable.selectAll().count().toString(),
            "walletTransactions" to WalletTransactionsTable.selectAll().count().toString(),
            "ledgerEntries" to LedgerEntriesTable.selectAll().count().toString(),
            "directMessages" to DirectMessagesTable.selectAll().count().toString(),
            "announcements" to AnnouncementsTable.selectAll().count().toString()
        )
    }
}
