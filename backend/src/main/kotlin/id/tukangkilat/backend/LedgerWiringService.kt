package id.tukangkilat.backend

import id.tukangkilat.shared.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.OffsetDateTime

/** v7.1: brings every money movement into the ledger and provides reconciliation. */
object LedgerWiringService {

    /** Balance derived from wallet transactions only. */
    fun reconcile(userId: Long): ReconciliationDto = transaction {
        val wallet = WalletsTable.selectAll().where { WalletsTable.userId eq userId }
            .singleOrNull()?.get(WalletsTable.balance) ?: 0L
        val expected = WalletTransactionsTable.selectAll()
            .where { WalletTransactionsTable.userId eq userId }
            .sumOf { it[WalletTransactionsTable.amount] }
        ReconciliationDto(userId, wallet, expected, wallet == expected)
    }

    /** Full ledger history for one user through wallet-linked entries. */
    fun userLedger(userId: Long): List<LedgerEntryDto> = transaction {
        val refs = mutableSetOf<String>()
        OrdersTable.select(OrdersTable.id).where { OrdersTable.consumerId eq userId }
            .forEach {
                refs.add("ORDER:${it[OrdersTable.id]}")
                refs.add("ESCROW_MASUK:ORDER:${it[OrdersTable.id]}")
                refs.add("ESCROW_LEPAS:ORDER:${it[OrdersTable.id]}")
            }
        WalletTransactionsTable.select(WalletTransactionsTable.reference)
            .where { WalletTransactionsTable.userId eq userId }
            .forEach { refs.add(it[WalletTransactionsTable.reference]) }
        TipsTable.select(TipsTable.orderId).where { TipsTable.consumerId eq userId }
            .forEach { refs.add("TIP:${it[TipsTable.orderId]}") }
        InstallmentPlansTable.select(InstallmentPlansTable.id)
            .where { InstallmentPlansTable.consumerId eq userId }
            .forEach { refs.add("CICILAN:${it[InstallmentPlansTable.id]}") }
        LedgerEntriesTable.selectAll().orderBy(LedgerEntriesTable.createdAt to SortOrder.DESC)
            .toList().filter { row ->
                val ref = row[LedgerEntriesTable.reference]
                ref in refs || ref.startsWith("TARIK:$userId:") || ref.contains(":$userId:")
            }.map {
                LedgerEntryDto(
                    it[LedgerEntriesTable.id], it[LedgerEntriesTable.code], it[LedgerEntriesTable.account],
                    it[LedgerEntriesTable.debit], it[LedgerEntriesTable.credit], it[LedgerEntriesTable.reference],
                    it[LedgerEntriesTable.createdAt].toString()
                )
            }
    }

    /** Plain text invoice for a completed or paid order. */
    fun invoice(orderId: Long): String = transaction {
        val order = OrderQueries.loadOrderRow(orderId)
        val service = ServicesTable.selectAll().where { ServicesTable.id eq order[OrdersTable.serviceId] }
            .singleOrNull()?.get(ServicesTable.name) ?: "Layanan"
        buildString {
            append("INVOICE ${order[OrdersTable.code]}\n")
            append("Layanan: $service\n")
            append("Tanggal: ${order[OrdersTable.scheduledDate]}\n")
            append("Biaya jasa: ${order[OrdersTable.serviceFee]}\n")
            append("Biaya kunjungan: ${order[OrdersTable.visitFee]}\n")
            append("Diskon: ${order[OrdersTable.discount]}\n")
            append("Total: ${order[OrdersTable.total]}\n")
            append("Status bayar: ${order[OrdersTable.paymentStatus]}\n")
        }
    }

    /** Filtered ledger export for admins. */
    fun exportCsv(account: String?, from: String?, to: String?): String = transaction {
        val query = LedgerEntriesTable.selectAll()
        val rows = query.orderBy(LedgerEntriesTable.createdAt to SortOrder.DESC).toList().filter { row ->
            (account.isNullOrBlank() || row[LedgerEntriesTable.account].contains(account, true)) &&
                (from.isNullOrBlank() || row[LedgerEntriesTable.createdAt].toString().take(10) >= from) &&
                (to.isNullOrBlank() || row[LedgerEntriesTable.createdAt].toString().take(10) <= to)
        }
        fun cell(value: String): String {
            var text = value.replace("\n", " ").replace("\r", " ")
            if (text.isNotEmpty() && text.first() in listOf('=', '+', '-', '@')) text = "'$text"
            return "\"" + text.replace("\"", "\"\"") + "\""
        }
        buildString {
            append("kode,akun,debit,kredit,referensi,dibuat\n")
            rows.forEach {
                append(cell(it[LedgerEntriesTable.code]) + ",")
                append(cell(it[LedgerEntriesTable.account]) + ",")
                append("${it[LedgerEntriesTable.debit]},${it[LedgerEntriesTable.credit]},")
                append(cell(it[LedgerEntriesTable.reference]) + ",")
                append(cell(it[LedgerEntriesTable.createdAt].toString()) + "\n")
            }
        }
    }

    /** Records a withdrawal as a ledger movement. */
    fun recordWithdrawal(technicianId: Long, amount: Long, reference: String) = transaction {
        CoreWiringService.ledger("PENARIKAN", amount, 0, reference)
        CoreWiringService.ledger("KAS", 0, amount, reference)
    }
}
