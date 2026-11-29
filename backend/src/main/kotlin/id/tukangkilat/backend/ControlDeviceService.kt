package id.tukangkilat.backend

import id.tukangkilat.shared.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.OffsetDateTime

/** v7.2: device trust, group membership and executable jobs. */
object ControlDeviceService {

    fun joinGroup(userId: Long, groupId: Long): GroupBuyDto = transaction {
        val group = GroupBuysTable.selectAll().where { GroupBuysTable.id eq groupId }
            .singleOrNull() ?: throw NotFoundException("Kelompok tidak ditemukan")
        if (group[GroupBuysTable.status] != "OPEN") throw ConflictException("Kelompok sudah ditutup")
        val already = GroupBuyMembersTable.selectAll().where {
            (GroupBuyMembersTable.groupId eq groupId) and (GroupBuyMembersTable.userId eq userId)
        }.any()
        if (!already) {
            GroupBuyMembersTable.insert {
                it[this.groupId] = groupId
                it[this.userId] = userId
                it[joinedAt] = OffsetDateTime.now()
            }
            val joined = GroupBuyMembersTable.selectAll()
                .where { GroupBuyMembersTable.groupId eq groupId }.count().toInt()
            GroupBuysTable.update({ GroupBuysTable.id eq groupId }) {
                it[joinedCount] = joined
                it[status] = if (joined >= group[GroupBuysTable.targetCount]) "TERCAPAI" else "OPEN"
            }
        }
        val updated = GroupBuysTable.selectAll().where { GroupBuysTable.id eq groupId }.single()
        GroupBuyDto(
            updated[GroupBuysTable.id], updated[GroupBuysTable.serviceId], updated[GroupBuysTable.areaName],
            updated[GroupBuysTable.targetCount], updated[GroupBuysTable.joinedCount], updated[GroupBuysTable.status]
        )
    }

    fun myGroups(userId: Long): List<GroupBuyDto> = transaction {
        val ids = GroupBuyMembersTable.select(GroupBuyMembersTable.groupId)
            .where { GroupBuyMembersTable.userId eq userId }.map { it[GroupBuyMembersTable.groupId] }
        if (ids.isEmpty()) return@transaction emptyList()
        GroupBuysTable.selectAll().where { GroupBuysTable.id inList ids }
            .orderBy(GroupBuysTable.createdAt to SortOrder.DESC).map {
                GroupBuyDto(
                    it[GroupBuysTable.id], it[GroupBuysTable.serviceId], it[GroupBuysTable.areaName],
                    it[GroupBuysTable.targetCount], it[GroupBuysTable.joinedCount], it[GroupBuysTable.status]
                )
            }
    }

    /** True when this account requires an OTP because a device was marked untrusted. */
    fun requiresOtp(userId: Long): Boolean = transaction {
        TrustedDevicesTable.selectAll().where {
            (TrustedDevicesTable.userId eq userId) and
                (TrustedDevicesTable.trusted eq false) and
                (TrustedDevicesTable.loginOtpRequired eq true)
        }.any()
    }

    /** Backup artifact as a portable text snapshot of key tables. */
    fun backupArtifact(): String = transaction {
        val users = UsersTable.selectAll().count()
        val orders = OrdersTable.selectAll().count()
        val wallet = WalletsTable.selectAll().sumOf { it[WalletsTable.balance] }
        val ledger = LedgerEntriesTable.selectAll().count()
        """
        Tukang Kilat backup
        generated=${OffsetDateTime.now()}
        users=$users
        orders=$orders
        walletBalance=$wallet
        ledgerEntries=$ledger
        """.trimIndent()
    }
}
