package id.tukangkilat.backend

import id.tukangkilat.shared.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.SqlExpressionBuilder.neq
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.vendors.ForUpdateOption
import java.time.LocalDate
import java.time.OffsetDateTime

/** v6: connects existing commerce features into the real order, payout and ledger flow. */
object CoreWiringService {

    data class FlashConsumption(val saleId: Long?, val discount: Long)

    /** Commission rate from the active rule with the highest priority; global rule is the fallback. */
    fun effectiveCommissionPercent(serviceId: Long): Int = transaction {
        val specific = CommissionRulesTable.selectAll().where {
            (CommissionRulesTable.isActive eq true) and (CommissionRulesTable.serviceId eq serviceId)
        }.orderBy(CommissionRulesTable.priority to SortOrder.DESC)
            .limit(1).map { it[CommissionRulesTable.percent] }.firstOrNull()
        if (specific != null) return@transaction specific.coerceIn(0, 50)
        CommissionRulesTable.selectAll().where {
            (CommissionRulesTable.isActive eq true) and CommissionRulesTable.serviceId.isNull()
        }.orderBy(CommissionRulesTable.priority to SortOrder.DESC)
            .limit(1).map { it[CommissionRulesTable.percent] }.firstOrNull()?.coerceIn(0, 50) ?: 15
    }

    /** Applies an active flash sale to one order and consumes its quota atomically. */
    fun consumeFlashSale(serviceId: Long): FlashConsumption = transaction {
        val now = OffsetDateTime.now()
        val sale = FlashSalesTable.selectAll().forUpdate().where {
            (FlashSalesTable.serviceId eq serviceId) and
                (FlashSalesTable.isActive eq true) and
                (FlashSalesTable.startsAt lessEq now) and
                (FlashSalesTable.endsAt greaterEq now) and
                ((FlashSalesTable.quota eq 0) or (FlashSalesTable.used less FlashSalesTable.quota))
        }.orderBy(FlashSalesTable.discountPercent to SortOrder.DESC).limit(1).singleOrNull()
        if (sale == null) return@transaction FlashConsumption(null, 0)
        val base = ServicesTable.selectAll().where { ServicesTable.id eq serviceId }
            .singleOrNull()?.get(ServicesTable.basePrice) ?: 0L
        val discount = base * sale[FlashSalesTable.discountPercent] / 100
        FlashSalesTable.update({ FlashSalesTable.id eq sale[FlashSalesTable.id] }) {
            it[used] = sale[FlashSalesTable.used] + 1
        }
        FlashConsumption(sale[FlashSalesTable.id], discount)
    }

    /** Membership priority used by dispatch ranking. */
    fun tierPriorityWeight(userId: Long): Int = transaction {
        val lifetime = LoyaltyTable.selectAll().where { LoyaltyTable.userId eq userId }
            .singleOrNull()?.get(LoyaltyTable.lifetime)?.toInt() ?: 0
        MembershipTiersTable.selectAll()
            .where { MembershipTiersTable.minLifetimePoints lessEq lifetime }
            .orderBy(MembershipTiersTable.minLifetimePoints to SortOrder.DESC)
            .limit(1).map { it[MembershipTiersTable.priorityWeight] }.firstOrNull() ?: 0
    }

    fun snapshot(
        serviceFee: Long,
        visitFee: Long,
        discount: Long,
        flashSaleId: Long?,
        commissionRate: Int,
        source: String
    ): String = "{\"serviceFee\":$serviceFee,\"visitFee\":$visitFee,\"discount\":$discount," +
        "\"flashSaleId\":${flashSaleId ?: 0},\"commissionRate\":$commissionRate,\"source\":\"$source\"}"

    /** Double-entry ledger record. Returns the ledger entry id. */
    fun ledger(account: String, debit: Long, credit: Long, reference: String): Long = transaction {
        val code = "LED" + System.currentTimeMillis().toString().takeLast(13) + (1000..9999).random().toString()
        LedgerEntriesTable.insert {
            it[LedgerEntriesTable.code] = code
            it[LedgerEntriesTable.account] = account.trim().take(64)
            it[LedgerEntriesTable.debit] = debit.coerceAtLeast(0)
            it[LedgerEntriesTable.credit] = credit.coerceAtLeast(0)
            it[LedgerEntriesTable.reference] = reference.trim().take(128)
            it[createdAt] = OffsetDateTime.now()
        } get LedgerEntriesTable.id
    }

    /** Locks the order row so escrow release and refund serialize against each other. Caller tx only. */
    internal fun lockOrderRow(orderId: Long): ResultRow =
        OrdersTable.selectAll().forUpdate(ForUpdateOption.ForUpdate)
            .where { OrdersTable.id eq orderId }.singleOrNull()
            ?: throw NotFoundException("Pesanan tidak ditemukan")

    internal fun hasLedgerReference(reference: String): Boolean =
        LedgerEntriesTable.selectAll().where { LedgerEntriesTable.reference eq reference }.any()

    /** Wallet movement tied to a ledger entry. Locks the wallet row so concurrent moves cannot lose updates. */
    fun wallet(userId: Long, amount: Long, type: String, reference: String, ledgerRef: Long? = null) = transaction {
        EcosystemService.ensureWallet(userId)
        val row = WalletsTable.selectAll().forUpdate(ForUpdateOption.ForUpdate)
            .where { WalletsTable.userId eq userId }.single()
        WalletsTable.update({ WalletsTable.userId eq userId }) {
            it[balance] = (row[WalletsTable.balance] + amount).coerceAtLeast(0)
            it[updatedAt] = OffsetDateTime.now()
        }
        WalletTransactionsTable.insert {
            it[WalletTransactionsTable.userId] = userId
            it[WalletTransactionsTable.amount] = amount
            it[WalletTransactionsTable.type] = type
            it[WalletTransactionsTable.reference] = reference.take(64)
            it[WalletTransactionsTable.createdAt] = OffsetDateTime.now()
            it[WalletTransactionsTable.ledgerId] = ledgerRef
        }
    }

    /** Money is received but held until the consumer validates the finished job. Idempotent. */
    fun recordOrderPayment(orderId: Long) = transaction {
        val reference = "ESCROW_MASUK:ORDER:$orderId"
        val order = lockOrderRow(orderId)
        if (hasLedgerReference(reference)) return@transaction
        if (order[OrdersTable.payoutStatus] != "DITAHAN") return@transaction
        val total = order[OrdersTable.total]
        ledger("ESCROW", total, 0, reference)
        ledger("KEWAJIBAN", 0, total, reference)
        OrdersTable.update({ OrdersTable.id eq orderId }) { it[payoutStatus] = "DITAHAN" }
    }

    /**
     * Releases held money to the technician wallet. Idempotent and race-safe: the order row is
     * locked, then payout_status is claimed with a compare-and-set from DITAHAN, so a concurrent
     * release or refund cannot pay out twice. A refunded escrow is never released.
     */
    fun releaseEscrow(orderId: Long) = transaction {
        val order = lockOrderRow(orderId)
        if (order[OrdersTable.payoutStatus] != "DITAHAN") return@transaction
        val refunded = hasLedgerReference("REFUND:$orderId") || hasLedgerReference("REFUND_ESCROW:$orderId")
        if (refunded) {
            OrdersTable.update({
                (OrdersTable.id eq orderId) and (OrdersTable.payoutStatus eq "DITAHAN")
            }) { it[payoutStatus] = "DIKEMBALIKAN" }
            return@transaction
        }
        val reference = "ESCROW_LEPAS:ORDER:$orderId"
        if (hasLedgerReference(reference)) {
            OrdersTable.update({
                (OrdersTable.id eq orderId) and (OrdersTable.payoutStatus eq "DITAHAN")
            }) { it[payoutStatus] = "DILEPAS" }
            return@transaction
        }
        val claimed = OrdersTable.update({
            (OrdersTable.id eq orderId) and (OrdersTable.payoutStatus eq "DITAHAN")
        }) { it[payoutStatus] = "DILEPAS" }
        if (claimed == 0) return@transaction
        val total = order[OrdersTable.total]
        val held = hasLedgerReference("ESCROW_MASUK:ORDER:$orderId")
        val technicianId = order[OrdersTable.technicianId]
        if (held && technicianId != null) {
            val commission = order[OrdersTable.serviceFee] * order[OrdersTable.commissionRate] / 100
            val payout = total - commission
            ledger("KEWAJIBAN", total, 0, reference)
            ledger("KOMISI", 0, commission, reference)
            ledger("PENDAPATAN", 0, payout, reference)
            wallet(technicianId, payout, "PAYOUT_TUKANG", reference, null)
        }
    }

    /**
     * Refund reverses the ledger, releases escrow and credits the consumer. Idempotent.
     * Refuses to run once the escrow has been released to the technician; the payout_status
     * claim (not DILEPAS) plus the order row lock close the release-versus-refund race.
     */
    fun recordRefund(orderId: Long, amount: Long) = transaction {
        val order = lockOrderRow(orderId)
        val reference = "REFUND:$orderId"
        if (hasLedgerReference(reference)) return@transaction
        if (order[OrdersTable.payoutStatus] == "DILEPAS" ||
            hasLedgerReference("ESCROW_LEPAS:ORDER:$orderId")
        ) {
            throw ConflictException("Escrow sudah dilepas ke teknisi, refund tidak bisa diproses")
        }
        val claimed = OrdersTable.update({
            (OrdersTable.id eq orderId) and (OrdersTable.payoutStatus neq "DILEPAS")
        }) { it[payoutStatus] = "DIKEMBALIKAN" }
        if (claimed == 0) throw ConflictException("Escrow sudah dilepas ke teknisi, refund tidak bisa diproses")
        val total = amount.coerceIn(0, order[OrdersTable.total])
        ledger("REFUND", total, 0, reference)
        ledger("KAS", 0, total, reference)
        val escrowRef = "ESCROW_MASUK:ORDER:$orderId"
        if (hasLedgerReference(escrowRef)) {
            val releaseRef = "REFUND_ESCROW:$orderId"
            ledger("KEWAJIBAN", total, 0, releaseRef)
            ledger("ESCROW", 0, total, releaseRef)
        }
        wallet(order[OrdersTable.consumerId], total, "REFUND", reference)
    }

    /** Price-drop notification pushed to the notification center. */
    suspend fun notifyPriceAlerts() {
        val pairs: List<Pair<Long, Long>> = transaction {
            val rows = PriceAlertsTable.selectAll().where { PriceAlertsTable.triggered eq false }.toList()
            val result = mutableListOf<Pair<Long, Long>>()
            rows.forEach { row ->
                val service = ServicesTable.selectAll()
                    .where { ServicesTable.id eq row[PriceAlertsTable.serviceId] }.singleOrNull()
                val price = (service?.get(ServicesTable.basePrice) ?: 0L) +
                    (service?.get(ServicesTable.visitFee) ?: 0L)
                if (price > 0 && price <= row[PriceAlertsTable.targetPrice]) {
                    result.add(row[PriceAlertsTable.consumerId] to row[PriceAlertsTable.serviceId])
                }
            }
            result
        }
        for (pair in pairs) {
            val userId = pair.first
            val serviceId = pair.second
            transaction {
                PriceAlertsTable.update({
                    (PriceAlertsTable.consumerId eq userId) and (PriceAlertsTable.serviceId eq serviceId) and
                        (PriceAlertsTable.triggered eq false)
                }) { it[PriceAlertsTable.triggered] = true }
            }
            WsHub.sendTo(userId, WsEvent(WsEventType.PRICE_ALERT, null))
        }
    }

    /** Renews due subscriptions and pays them from the wallet when possible. */
    fun processSubscriptions(): Int {
        val due = transaction {
            SubscriptionsTable.selectAll().where {
                (SubscriptionsTable.status eq "AKTIF") and (SubscriptionsTable.nextDate lessEq LocalDate.now())
            }.map { it[SubscriptionsTable.id] to it[SubscriptionsTable.consumerId] }
        }
        var count = 0
        for ((id, consumerId) in due) {
            try {
                val row = transaction { SubscriptionsTable.selectAll().where { SubscriptionsTable.id eq id }.single() }
                val slot = transaction {
                    TimeSlotsTable.selectAll().orderBy(TimeSlotsTable.id).limit(1).singleOrNull()?.get(TimeSlotsTable.id)
                } ?: continue
                val order = OrderService.createOrder(consumerId, CreateOrderRequest(
                    serviceId = row[SubscriptionsTable.serviceId],
                    description = "Pesanan otomatis dari langganan",
                    addressId = row[SubscriptionsTable.addressId],
                    scheduledDate = LocalDate.now().plusDays(1).toString(),
                    slotId = slot
                ))
                val paid = runCatching { CommerceService.payWithWallet(consumerId, order.id) }.isSuccess
                if (!paid) {
                    // An unpaid renewal order would block every new order from this consumer.
                    // Cancel it so the subscription simply pauses until the next cycle.
                    runCatching {
                        transaction {
                            OrderService.transitionInTx(
                                order.id, OrderStatus.DIBATALKAN, consumerId, OrderStateMachine.Actor.KONSUMEN
                            )
                        }
                    }
                }
                transaction {
                    SubscriptionsTable.update({ SubscriptionsTable.id eq id }) {
                        it[nextDate] = LocalDate.now().plusDays(row[SubscriptionsTable.intervalDays].toLong())
                        if (!paid) it[status] = "JEDA_TAGIHAN"
                    }
                }
                if (paid) count++
            } catch (_: Exception) {}
        }
        return count
    }
}
