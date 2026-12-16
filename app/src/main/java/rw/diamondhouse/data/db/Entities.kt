package rw.diamondhouse.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.time.YearMonth

/*
 * The tables on the phone. Amounts are whole RWF. Dates are stored as ISO text
 * ("2027-01-19", "2027-01") so they sort correctly and read clearly when synced.
 * Nothing about money is ever deleted: payments are reversed, tenants archived.
 */

@Entity(tableName = "rooms")
data class RoomEntity(
    @PrimaryKey val code: String,
    val note: String = "",
)

/** How a tenant is reminded. Saved by name, so add new ones freely but never rename one. */
enum class Channel { WhatsApp, Sms, Both }

@Entity(tableName = "tenants")
data class TenantEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val contactName: String = "",
    val phone: String = "",
    val channel: Channel = Channel.WhatsApp,
    val archived: Boolean = false,
    /** Tax number. */
    @ColumnInfo(defaultValue = "") val tin: String = "",
    @ColumnInfo(defaultValue = "") val otherPhone: String = "",
)

/** What a tenant pays, when, and for how long. One agreement can cover several rooms. */
@Entity(
    tableName = "agreements",
    foreignKeys = [ForeignKey(entity = TenantEntity::class, parentColumns = ["id"], childColumns = ["tenantId"])],
    indices = [Index("tenantId")],
)
data class AgreementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tenantId: Long,
    val monthlyRent: Long,
    /** Day of the month rent is due, 1 to 31. */
    val dueDay: Int,
    val start: LocalDate,
    val end: LocalDate,
    val endedOn: LocalDate? = null,
    val openingDebt: Long = 0,
    val openingCredit: Long = 0,
) {
    /** The day it really ends: early if it was ended, otherwise the end date. */
    val lastDay: LocalDate get() = endedOn?.takeIf { it < end } ?: end
}

@Entity(
    tableName = "agreement_rooms",
    primaryKeys = ["agreementId", "roomCode"],
    foreignKeys = [
        ForeignKey(entity = AgreementEntity::class, parentColumns = ["id"], childColumns = ["agreementId"]),
        ForeignKey(entity = RoomEntity::class, parentColumns = ["code"], childColumns = ["roomCode"]),
    ],
    indices = [Index("roomCode")],
)
data class AgreementRoomEntity(val agreementId: Long, val roomCode: String)

enum class RentChangeKind { Discount, Waive, Pause, Resume, NewRent }

@Entity(tableName = "rent_changes", indices = [Index("tenantId")])
data class RentChangeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tenantId: Long,
    val month: YearMonth,
    val kind: RentChangeKind,
    val amount: Long = 0,
    val reason: String = "",
)

enum class PayMethod { Cash, MoMo, Bank }

@Entity(tableName = "payments", indices = [Index("tenantId"), Index("receivedOn")])
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tenantId: Long,
    val amount: Long,
    val receivedOn: LocalDate,
    val method: PayMethod,
    val reference: String = "",
    /** The month the manager chose to start settling from; null means the oldest unpaid month. */
    val applyFrom: YearMonth? = null,
    val receiptNo: String = "",
    val reversed: Boolean = false,
    val reversedOn: LocalDate? = null,
    val reversalReason: String = "",
)

@Entity(tableName = "expenses", indices = [Index("spentOn")])
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String,
    /** A room code, or "Shared areas". */
    val area: String,
    val spentOn: LocalDate,
    val amount: Long,
    val repairId: Long? = null,
    @ColumnInfo(defaultValue = "") val reference: String = "",
)

enum class RepairStatus { Open, InProgress, Complete }
enum class Priority { Normal, High, Urgent }

@Entity(tableName = "repairs")
data class RepairEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val area: String,
    val priority: Priority,
    val status: RepairStatus,
    val reportedOn: LocalDate,
    val detail: String = "",
    val completedOn: LocalDate? = null,
)

enum class DocumentKind { Agreement, Invoice, Receipt, Other }

/** A file the manager attached. The file itself is in the app's own folder, and is not in the online copy. */
@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: DocumentKind,
    /** Null when it is about the whole building. */
    val tenantId: Long? = null,
    val addedOn: LocalDate,
    /** The file's name in the app's folder. */
    val file: String,
    val type: String,
)

/** Every change the manager makes, for Activity history. */
@Entity(tableName = "audit_log")
data class AuditEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val at: LocalDate,
    val action: String,
    val detail: String,
    val paymentId: Long? = null,
)

/** A closed month is read-only: no payment or expense can be dated inside it. */
@Entity(tableName = "closed_months")
data class ClosedMonthEntity(@PrimaryKey val month: YearMonth, val closedOn: LocalDate)
