package id.tukangkilat.backend

import id.tukangkilat.shared.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.vendors.ForUpdateOption
import java.time.OffsetDateTime

/** v6.1: makes existing wallet, tip, referral and payout features operational. */
object EconomyWiringService {

    /** Automatic top-up executed from the maintenance tick. */
    fun processAutoTopups(): Int = transaction {
        var count = 0
        WalletSettingsTable.selectAll().where { WalletSettingsTable.autoTopupEnabled eq true }.forEach { settings ->
            val userId = settings[WalletSettingsTable.userId]
            val wallet = WalletsTable.selectAll().where { WalletsTable.userId eq userId }.singleOrNull()
            if (wallet != null && wallet[WalletsTable.balance] < settings[WalletSettingsTable.autoTopupThreshold]) {
                val amount = settings[WalletSettingsTable.autoTopupAmount]
                if (amount > 0) {
                    val reference = "AUTO_TOPUP:$userId"
                    if (!WalletTransactionsTable.selectAll().where {
                            (WalletTransactionsTable.userId eq userId) and (WalletTransactionsTable.reference eq reference)
                        }.any()) {
                        CoreWiringService.ledger("KAS", amount, 0, reference)
                        CoreWiringService.wallet(userId, amount, "AUTO_TOPUP", reference)
                        count++
                    }
                }
            }
        }
        count
    }

    /** Records a tip as a real wallet transfer with balanced ledger entries. */
    fun recordTip(orderId: Long, consumerId: Long, technicianId: Long, amount: Long) = transaction {
        val reference = "TIP:$orderId"
        val ledgerId = CoreWiringService.ledger("TIP", 0, amount, reference)
        CoreWiringService.ledger("KAS", amount, 0, reference)
        CoreWiringService.wallet(consumerId, -amount, "TIP_KELUAR", reference, ledgerId)
        CoreWiringService.wallet(technicianId, amount, "TIP_MASUK", reference, ledgerId)
        TipsTable.update({ TipsTable.orderId eq orderId }) { it[TipsTable.ledgerId] = ledgerId }
    }

    /** Level 2 referral reward for the inviter's inviter. */
    fun rewardSecondLevel(invitedUserId: Long, basePoints: Int) = transaction {
        val first = ReferralsTable.selectAll()
            .where { (ReferralsTable.invitedUserId eq invitedUserId) and (ReferralsTable.status eq "BERHASIL") }
            .singleOrNull() ?: return@transaction 0
        val inviter = first[ReferralsTable.consumerId]
        val parent = ReferralsTable.selectAll()
            .where { (ReferralsTable.invitedUserId eq inviter) and (ReferralsTable.level eq 1) }
            .singleOrNull() ?: return@transaction 0
        val reward = basePoints / 2
        val loyalty = LoyaltyTable.selectAll().forUpdate(ForUpdateOption.ForUpdate)
            .where { LoyaltyTable.userId eq parent[ReferralsTable.consumerId] }.singleOrNull()
        if (loyalty != null) {
            LoyaltyTable.update({ LoyaltyTable.userId eq parent[ReferralsTable.consumerId] }) {
                it[points] = loyalty[LoyaltyTable.points] + reward
                it[lifetime] = loyalty[LoyaltyTable.lifetime] + reward
            }
        }
        reward
    }

    /** Payout schedule rules applied to withdrawals. */
    fun assertPayoutAllowed(technicianId: Long, amount: Long) = transaction {
        val schedule = PayoutSchedulesTable.selectAll()
            .where { PayoutSchedulesTable.technicianId eq technicianId }.singleOrNull()
        if (schedule == null || !schedule[PayoutSchedulesTable.enabled]) return@transaction
        if (amount < schedule[PayoutSchedulesTable.minAmount]) {
            throw BadRequestException("Minimum penarikan ${schedule[PayoutSchedulesTable.minAmount]}")
        }
    }

    /** Quality score derived from a completed checklist. */
    fun scoreChecklist(orderId: Long, technicianId: Long): Int = transaction {
        val items = ChecklistItemsTable.selectAll().where { ChecklistItemsTable.orderId eq orderId }.toList()
        if (items.isEmpty() || items.any { !it[ChecklistItemsTable.done] }) return@transaction 0
        val withPhotos = items.count { it[ChecklistItemsTable.photoUrl].isNotBlank() }
        val score = 60 + withPhotos * 40 / items.size
        val existing = QualityScoresTable.selectAll().where { QualityScoresTable.orderId eq orderId }.singleOrNull()
        if (existing == null) {
            QualityScoresTable.insert {
                it[QualityScoresTable.orderId] = orderId
                it[QualityScoresTable.technicianId] = technicianId
                it[this.score] = score
                it[note] = "Checklist lengkap"
                it[createdAt] = OffsetDateTime.now()
            }
        } else {
            QualityScoresTable.update({ QualityScoresTable.id eq existing[QualityScoresTable.id] }) {
                it[this.score] = score
            }
        }
        score
    }
}
