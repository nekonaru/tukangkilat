package id.tukangkilat.backend

import id.tukangkilat.shared.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.OffsetDateTime
import java.util.concurrent.ConcurrentHashMap

/** v6.2: makes existing control settings take effect at runtime. */
object ControlWiringService {

    private val calls = ConcurrentHashMap<String, MutableList<Long>>()

    /** Simple sliding-window limiter backed by the admin-configured rules. */
    fun allow(code: String): Boolean {
        val rule = transaction {
            RateLimitsTable.selectAll().where { RateLimitsTable.code eq code }.singleOrNull()
        } ?: return true
        if (!rule[RateLimitsTable.enabled]) return true
        val now = System.currentTimeMillis()
        val window = rule[RateLimitsTable.windowSeconds] * 1000L
        val bucket = calls.computeIfAbsent(code) { mutableListOf() }
        synchronized(bucket) {
            bucket.removeAll { now - it > window }
            if (bucket.size >= rule[RateLimitsTable.maxCalls]) return false
            bucket.add(now)
        }
        return true
    }

    /** Applies retention policies by deleting rows older than the configured window. */
    fun runRetention(): Int {
        var deleted = 0
        val policies = transaction {
            RetentionPoliciesTable.selectAll().where { RetentionPoliciesTable.enabled eq true }.toList()
        }
        policies.forEach { policy ->
            val table = policy[RetentionPoliciesTable.policyTable]
            if (table !in setOf("sync_operations", "wallet_transactions")) return@forEach
            val cutoff = OffsetDateTime.now().minusDays(policy[RetentionPoliciesTable.days].toLong())
            try {
                deleted += transaction {
                    AuditLogsTable.insert {
                        it[adminId] = 1L
                        it[action] = "RETENTION"
                        it[target] = "$table:${policy[RetentionPoliciesTable.code]}"
                        it[createdAt] = OffsetDateTime.now()
                    }
                    when (table) {
                        "sync_operations" -> SyncOperationsTable.deleteWhere {
                            with(SqlExpressionBuilder) { SyncOperationsTable.createdAt less cutoff }
                        }
                        "wallet_transactions" -> WalletTransactionsTable.deleteWhere {
                            with(SqlExpressionBuilder) { WalletTransactionsTable.createdAt less cutoff }
                        }
                        else -> 0
                    }
                }
            } catch (_: Exception) {}
        }
        return deleted
    }

    /** Notifies all admins when a new SOS alert is raised. */
    suspend fun notifySos(alertId: Long, userId: Long) {
        val admins = transaction {
            UsersTable.selectAll().where { UsersTable.role eq Role.ADMIN.name }.map { it[UsersTable.id] }
        }
        admins.forEach { WsHub.sendTo(it, WsEvent(WsEventType.SOS_ALERT, alertId)) }
        WsHub.sendTo(userId, WsEvent(WsEventType.ORDER_STATUS, alertId))
    }

    /** Applies a queued sync operation using the documented server-wins rule. */
    fun applySyncOperations(userId: Long): Int = transaction {
        val pending = SyncOperationsTable.selectAll().where {
            (SyncOperationsTable.userId eq userId) and (SyncOperationsTable.status eq "TERSINKRON")
        }.toList()
        var applied = 0
        pending.forEach { row ->
            val entity = row[SyncOperationsTable.entity].trim().take(32)
            val reference = "SYNC:$userId:$entity:${row[SyncOperationsTable.entityId]}"
            if (entity == "JOURNAL" && !row[SyncOperationsTable.conflict]) {
                WorkJournalsTable.insert {
                    it[this.technicianId] = userId
                    it[entryDate] = java.time.LocalDate.now()
                    it[note] = row[SyncOperationsTable.payload].take(2000)
                    it[createdAt] = OffsetDateTime.now()
                }
            }
            if (!AdminNotesTable.selectAll().where { AdminNotesTable.note eq reference }.any()) {
                AdminNotesTable.insert {
                    it[adminId] = userId
                    it[targetType] = entity
                    it[targetId] = row[SyncOperationsTable.entityId].toLongOrNull() ?: 0
                    it[note] = reference
                    it[createdAt] = OffsetDateTime.now()
                }
                applied++
            }
        }
        applied
    }

    /** Feature flag evaluation for a role. */
    fun isEnabled(key: String, role: String): Boolean = transaction {
        FeatureFlagsTable.selectAll().where { FeatureFlagsTable.key eq key }
            .singleOrNull()?.let { row ->
                row[FeatureFlagsTable.enabled] &&
                    (row[FeatureFlagsTable.targetRole].isBlank() || row[FeatureFlagsTable.targetRole] == role)
            } ?: true
    }

    /** API version gate. */
    fun isVersionActive(version: String): Boolean = transaction {
        ApiVersionsTable.selectAll().where { ApiVersionsTable.version eq version }
            .singleOrNull()?.get(ApiVersionsTable.status) == "AKTIF"
    }
}
