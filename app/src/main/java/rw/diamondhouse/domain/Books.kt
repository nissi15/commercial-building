package rw.diamondhouse.domain

import rw.diamondhouse.data.db.AgreementEntity
import rw.diamondhouse.data.db.AgreementRoomEntity
import rw.diamondhouse.data.db.AuditEntity
import rw.diamondhouse.data.db.Channel
import rw.diamondhouse.data.db.ClosedMonthEntity
import rw.diamondhouse.data.db.DocumentEntity
import rw.diamondhouse.data.db.ExpenseEntity
import rw.diamondhouse.data.db.PaymentEntity
import rw.diamondhouse.data.db.RentChangeEntity
import rw.diamondhouse.data.db.RentChangeKind
import rw.diamondhouse.data.db.RepairEntity
import rw.diamondhouse.data.db.RepairStatus
import rw.diamondhouse.data.db.RoomEntity
import rw.diamondhouse.data.db.TenantEntity
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/** Everything stored on the phone, as read from the database. */
data class Records(
    val rooms: List<RoomEntity> = emptyList(),
    val tenants: List<TenantEntity> = emptyList(),
    val agreements: List<AgreementEntity> = emptyList(),
    val agreementRooms: List<AgreementRoomEntity> = emptyList(),
    val rentChanges: List<RentChangeEntity> = emptyList(),
    val payments: List<PaymentEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val repairs: List<RepairEntity> = emptyList(),
    val closedMonths: List<ClosedMonthEntity> = emptyList(),
    /** Newest first. */
    val audit: List<AuditEntity> = emptyList(),
    /** Newest first. */
    val documents: List<DocumentEntity> = emptyList(),
)

data class TenantRow(
    val id: Long,
    val name: String,
    /** Room codes joined, e.g. "A12" or "B01, B02". */
    val room: String,
    val monthlyRent: Long,
    /** Positive: owes this much. Negative: owes nothing and has paid this much ahead. */
    val balance: Long,
    /** Money paid ahead. Can be above 0 while [balance] is owed, if it was put towards a later month. */
    val credit: Long,
    val dueDay: Int,
    val channel: Channel,
    /** This month's rent. */
    val status: RentStatus,
    val late: Boolean,
    val phone: String = "",
    val contact: String = "",
    val state: LeaseState = LeaseState.Active,
)

enum class LeaseState {
    NotStarted, Active, Paused,
    /** Ends within 60 days. */
    EndsSoon,
    /** Past its end date, but nobody has said the tenant left. No rent is added until it is renewed. */
    Expired,
    Ended,
}

/** A room, and who has it. */
data class RoomRow(val code: String, val tenant: TenantRow?)

data class MonthSummary(
    val month: YearMonth,
    /** Payments received this month, by payment date. */
    val received: Long,
    /** Rent for this month that has been settled, whenever it was paid. */
    val covered: Long,
    /** Rent charged for this month. */
    val expected: Long,
    /** What tenants owed at the end of this month (or today, for the current month). */
    val outstanding: Long,
    val expenses: Long,
    val payments: Int,
    val closed: Boolean,
) {
    val label: String get() = month.label()
    val short: String get() = month.month.getDisplayName(TextStyle.SHORT, Locale.UK).take(3)
    /** Share of expected rent that was received, 0 when nothing was expected. */
    val percent: Int get() = if (expected == 0L) 0 else (received * 100 / expected).toInt()
}

data class PaymentRow(
    val id: Long,
    val receiptNo: String,
    val tenantId: Long,
    val tenant: String,
    val room: String,
    val receivedOn: LocalDate,
    val method: String,
    val amount: Long,
    val reversed: Boolean,
    val reference: String = "",
    val reversalReason: String = "",
    /** Dated in a closed month, so it can no longer be reversed. */
    val closed: Boolean = false,
)

/** One part of a payment, in words: "January 2027" or "Opening debt", and how much went there. */
data class PaidTowards(val label: String, val amount: Long)

/** What a payment would do, shown before it is saved. */
data class PaymentPreview(val dueBefore: Long, val dueAfter: Long, val creditAfter: Long, val parts: List<PaidTowards>)

fun YearMonth.label(): String = month.getDisplayName(TextStyle.FULL, Locale.UK) + " " + year
fun YearMonth.shortLabel(): String = month.getDisplayName(TextStyle.SHORT, Locale.UK).take(3) + " " + year

/** The figures every screen shows, worked out from [Records] with the [Ledger] rules. */
class Books(
    val today: LocalDate,
    val tenants: List<TenantRow>,
    /** Oldest first, ending with the current month. */
    val months: List<MonthSummary>,
    val rooms: List<String>,
    val vacant: List<String>,
    val openRepairs: Int,
    /** Newest first, reversals included (they are shown as reversed). */
    val payments: List<PaymentRow>,
    val expenses: List<ExpenseEntity>,
    /** What was still owed for this month's rent at points from the 1st to today. */
    val dueTrend: List<Long>,
    private val leases: Map<Long, Lease> = emptyMap(),
    private val changes: List<RentChange> = emptyList(),
    private val ledgerPayments: List<Payment> = emptyList(),
    private val records: Records = Records(),
) {
    val current: MonthSummary get() = months.last()
    val outstanding: Long get() = tenants.sumOf { it.balance.coerceAtLeast(0) }
    val dueCount: Int get() = tenants.count { it.balance > 0 }
    /** Tenants whose rent for this month is fully paid. */
    val paidCount: Int get() = tenants.count { it.status == RentStatus.Paid }

    /** Tenants with rent to pay this month. Paused, ended and free months are not counted. */
    val rentCount: Int get() = tenants.count { it.status != RentStatus.NoRent }
    val archived: List<TenantEntity> get() = records.tenants.filter { it.archived }.sortedBy { it.name.lowercase() }
    /** The oldest month that is over and not closed. Months close in order. */
    val nextToClose: MonthSummary? get() = months.firstOrNull { !it.closed }?.takeIf { it.month < current.month }
    fun closedOn(month: YearMonth): LocalDate? = records.closedMonths.firstOrNull { it.month == month }?.closedOn
    val lastClosed: YearMonth? get() = records.closedMonths.maxOfOrNull { it.month }

    fun details(tenantId: Long): TenantEntity? = records.tenants.firstOrNull { it.id == tenantId }
    private val newestAgreements by lazy { newest(records.agreements) }
    fun agreement(tenantId: Long): AgreementEntity? = newestAgreements[tenantId]
    fun roomsOf(tenantId: Long): List<String> {
        val id = agreement(tenantId)?.id ?: return emptyList()
        return records.agreementRooms.filter { it.agreementId == id }.map { it.roomCode }.sortedWith(Rooms.order)
    }
    /** Newest first. */
    fun rentChanges(tenantId: Long): List<RentChangeEntity> = records.rentChanges.filter { it.tenantId == tenantId }
        .sortedWith(compareByDescending<RentChangeEntity> { it.month }.thenByDescending { it.id })

    val roomRows: List<RoomRow> by lazy {
        // Someone moving in later comes first, so the tenant who has the room now replaces them.
        val owner = tenants.filter { it.state != LeaseState.Ended }.sortedByDescending { it.state == LeaseState.NotStarted }.flatMap { t -> roomsOf(t.id).map { it to t } }.toMap()
        rooms.map { RoomRow(it, owner[it]) }
    }

    /** Who has each room on or after [day], other than [except]. Rooms not in it can be rented from that day. */
    fun rentedFrom(day: LocalDate, except: Long = 0): Map<String, String> = tenants
        .filter { t -> t.id != except && agreement(t.id)?.endedOn.let { it == null || it >= maxOf(day, today) } }
        .flatMap { t -> roomsOf(t.id).map { it to t.name } }.toMap()

    fun isPaused(tenantId: Long, month: YearMonth) = leases[tenantId]?.let { Ledger.isPaused(it, changes, month) } ?: false
    fun rentAt(tenantId: Long, month: YearMonth): Long = leases[tenantId]?.let { Ledger.rentAt(it, changes, month) } ?: 0
    fun firstMonth(tenantId: Long): YearMonth? = leases[tenantId]?.firstMonth
    fun lastMonth(tenantId: Long): YearMonth? = leases[tenantId]?.lastMonth

    /** What the tenant would owe if [change] were saved. */
    fun dueAfterChange(change: RentChange): Long {
        val lease = leases[change.tenantId] ?: return 0
        return Ledger.statement(lease, changes + change, ledgerPayments, current.month).due
    }

    /** What would be owed, and paid ahead, if the agreement ended on [lastDay]. */
    fun afterEnding(tenantId: Long, lastDay: LocalDate): Pair<Long, Long> {
        val lease = leases[tenantId] ?: return 0L to 0L
        val ended = lease.copy(endedOn = minOf(lastDay, lease.endedOn ?: lastDay))
        val s = Ledger.statement(ended, changes, ledgerPayments, current.month)
        return s.due to s.credit
    }

    fun tenant(id: Long): TenantRow? = tenants.firstOrNull { it.id == id }
    fun payment(id: Long): PaymentRow? = payments.firstOrNull { it.id == id }
    fun paymentsOf(tenantId: Long) = payments.filter { it.tenantId == tenantId }
    fun isClosed(month: YearMonth) = months.any { it.month == month && it.closed }

    private val statements: Map<Long, Statement> by lazy {
        leases.mapValues { (_, l) -> Ledger.statement(l, changes, ledgerPayments, current.month) }
    }
    fun statement(tenantId: Long): Statement? = statements[tenantId]
    fun dueDate(tenantId: Long, month: YearMonth): LocalDate? = leases[tenantId]?.dueDate(month)

    /** Every tenant's rent for one month as it stands today. [TenantRow.balance] is what is owed for that month alone. */
    fun rentFor(month: YearMonth): List<TenantRow> = tenants.mapNotNull { t ->
        val lease = leases[t.id] ?: return@mapNotNull null
        val line = statements[t.id]?.line(month) ?: return@mapNotNull null
        t.copy(monthlyRent = line.charged, balance = line.owing, credit = 0, status = line.status, late = Ledger.isLate(lease, line, today))
    }

    /** Months a payment can start from: every unpaid month so far, this month and the next. */
    fun applyChoices(tenantId: Long): List<YearMonth> {
        val s = statements[tenantId] ?: return emptyList()
        val next = current.month.plusMonths(1)
        return s.months.filter { (it.month <= current.month && it.owing > 0) || it.month == current.month || it.month == next }
            .filter { it.charged > 0 }.map { it.month }
    }

    /** Where a saved payment went. A reversed payment went nowhere. */
    fun paidTowards(paymentId: Long): List<PaidTowards> {
        val p = ledgerPayments.firstOrNull { it.id == paymentId && !it.reversed } ?: return emptyList()
        return towards(p, ledgerPayments)
    }

    fun preview(tenantId: Long, amount: Long, receivedOn: LocalDate, applyFrom: YearMonth?): PaymentPreview? {
        val lease = leases[tenantId] ?: return null
        val before = statements[tenantId] ?: return null
        if (amount <= 0) return PaymentPreview(before.due, before.due, before.credit, emptyList())
        // The id sorts last, as the saved payment's will.
        val p = Payment(Long.MAX_VALUE, tenantId, amount, receivedOn, applyFrom)
        val after = Ledger.statement(lease, changes, ledgerPayments + p, current.month)
        return PaymentPreview(before.due, after.due, after.credit, towards(p, ledgerPayments + p))
    }

    /** What the tenant would owe if this payment were reversed. */
    fun dueAfterReversal(paymentId: Long): Long {
        val p = ledgerPayments.firstOrNull { it.id == paymentId } ?: return 0
        val lease = leases[p.tenantId] ?: return 0
        return Ledger.statement(lease, changes, ledgerPayments - p, current.month).due
    }

    private fun towards(p: Payment, all: List<Payment>): List<PaidTowards> {
        val lease = leases[p.tenantId] ?: return emptyList()
        val parts = Ledger.allocate(lease, changes, all).filter { it.paymentId == p.id }
        val left = p.amount - parts.sumOf { it.amount }
        return parts.map { PaidTowards(it.month?.label() ?: "Opening debt", it.amount) } +
            if (left > 0) listOf(PaidTowards("Advance credit", left)) else emptyList()
    }

    fun paymentsIn(month: YearMonth) = payments.filter { YearMonth.from(it.receivedOn) == month && !it.reversed }
    fun expense(id: Long): ExpenseEntity? = expenses.firstOrNull { it.id == id }
    /** The cost recorded for a repair. */
    fun costOf(repairId: Long): ExpenseEntity? = expenses.firstOrNull { it.repairId == repairId }
    /** Open repairs first, the most urgent on top. */
    val repairs: List<RepairEntity> by lazy {
        records.repairs.sortedWith(
            compareBy<RepairEntity> { it.status == RepairStatus.Complete }.thenByDescending { if (it.status == RepairStatus.Complete) null else it.priority }
                .thenByDescending { it.completedOn ?: it.reportedOn }.thenByDescending { it.id },
        )
    }
    fun repair(id: Long): RepairEntity? = records.repairs.firstOrNull { it.id == id }
    /** Newest first. */
    val history: List<AuditEntity> get() = records.audit
    val documents: List<DocumentEntity> get() = records.documents
    fun expensesIn(month: YearMonth) = expenses.filter { YearMonth.from(it.spentOn) == month }.sortedBy { it.spentOn }

    companion object {
        fun from(r: Records, today: LocalDate): Books {
            val current = YearMonth.from(today)
            val active = r.tenants.filterNot { it.archived }
            val changes = r.rentChanges.map { it.toDomain() }
            val payments = r.payments.map { it.toDomain() }
            val roomsOf = r.agreementRooms.groupBy({ it.agreementId }, { it.roomCode })

            // Renewing extends the same agreement, so each tenant has one.
            val lease = newest(r.agreements)
            val leases = lease.mapValues { (_, a) -> a.toLease() }

            val rows = active.mapNotNull { t ->
                val a = lease[t.id] ?: return@mapNotNull null
                val l = leases.getValue(t.id)
                val s = Ledger.statement(l, changes, payments, current)
                val line = s.line(current) ?: MonthLine(current, 0, 0)
                TenantRow(
                    id = t.id, name = t.name,
                    room = roomsOf[a.id].orEmpty().sortedWith(Rooms.order).joinToString(", "),
                    monthlyRent = Ledger.rentAt(l, changes, current),
                    balance = if (s.due > 0) s.due else -s.credit, credit = s.credit, dueDay = a.dueDay, channel = t.channel,
                    status = line.status, late = Ledger.isLate(l, line, today), phone = t.phone,
                    contact = t.contactName, state = stateOf(l, changes, today),
                )
            }

            val first = listOfNotNull(
                r.agreements.minOfOrNull { YearMonth.from(it.start) },
                r.payments.minOfOrNull { YearMonth.from(it.receivedOn) },
                r.expenses.minOfOrNull { YearMonth.from(it.spentOn) },
            ).minOrNull()?.coerceAtMost(current) ?: current
            val monthList = generateSequence(first) { it.plusMonths(1) }.takeWhile { it <= current }.toList()
            val closed = r.closedMonths.map { it.month }.toSet()
            val allocations = leases.values.flatMap { Ledger.allocate(it, changes, payments) }
            val summaries = monthList.map { m ->
                MonthSummary(
                    month = m,
                    received = Ledger.received(payments, m),
                    covered = Ledger.covered(allocations, m),
                    expected = leases.values.sumOf { Ledger.charge(it, changes, m) },
                    outstanding = leases.values.filter { it.firstMonth <= m }.sumOf { Ledger.statement(it, changes, payments, m).due },
                    expenses = r.expenses.filter { YearMonth.from(it.spentOn) == m }.sumOf { it.amount },
                    payments = payments.count { !it.reversed && YearMonth.from(it.receivedOn) == m },
                    closed = m in closed,
                )
            }

            val names = r.tenants.associate { it.id to it.name }
            val roomOfTenant = lease.mapValues { (_, a) -> roomsOf[a.id].orEmpty().sortedWith(Rooms.order).joinToString(", ") }
            val paymentRows = r.payments
                .sortedWith(compareByDescending<PaymentEntity> { it.receivedOn }.thenByDescending { it.id })
                .map {
                    PaymentRow(
                        it.id, it.receiptNo, it.tenantId, names[it.tenantId].orEmpty(), roomOfTenant[it.tenantId].orEmpty(),
                        it.receivedOn, it.method.label, it.amount, it.reversed,
                        it.reference, it.reversalReason, closed = YearMonth.from(it.receivedOn) in closed,
                    )
                }

            val let = r.agreements.filter { it.endedOn == null || !it.endedOn.isBefore(today) }
                .filter { lease[it.tenantId]?.id == it.id && active.any { t -> t.id == it.tenantId } }
                .flatMap { roomsOf[it.id].orEmpty() }.toSet()
            val roomCodes = r.rooms.map { it.code }.sortedWith(Rooms.order)

            return Books(
                today = today,
                tenants = rows,
                months = summaries,
                rooms = roomCodes,
                vacant = roomCodes.filterNot { it in let },
                openRepairs = r.repairs.count { it.status != RepairStatus.Complete },
                payments = paymentRows,
                expenses = r.expenses.sortedByDescending { it.spentOn },
                dueTrend = dueTrend(leases.values, changes, payments, today),
                leases = leases, changes = changes, ledgerPayments = payments, records = r,
            )
        }

        private fun newest(all: List<AgreementEntity>) =
            all.groupBy { it.tenantId }.mapValues { (_, list) -> list.maxWith(compareBy<AgreementEntity> { it.start }.thenBy { it.id }) }

        private fun stateOf(l: Lease, changes: List<RentChange>, today: LocalDate): LeaseState = when {
            l.endedOn != null && l.endedOn < today -> LeaseState.Ended
            l.end < today -> LeaseState.Expired
            l.start > today -> LeaseState.NotStarted
            Ledger.isPaused(l, changes, YearMonth.from(today)) -> LeaseState.Paused
            (l.endedOn ?: l.end) < today.plusDays(60) -> LeaseState.EndsSoon
            else -> LeaseState.Active
        }

        /** Seven points from the 1st of the month to [today]: rent for this month still owed on each day. */
        private fun dueTrend(leases: Collection<Lease>, changes: List<RentChange>, payments: List<Payment>, today: LocalDate): List<Long> {
            val month = YearMonth.from(today)
            val last = today.dayOfMonth
            val days = (0 until 7).map { 1 + (last - 1) * it / 6 }.distinct()
            return days.map { day ->
                val upTo = month.atDay(day)
                val paid = payments.filter { !it.receivedOn.isAfter(upTo) }
                leases.sumOf { l -> Ledger.statement(l, changes, paid, month).line(month)?.owing ?: 0 }
            }
        }
    }
}

private val rw.diamondhouse.data.db.PayMethod.label: String
    get() = name

fun AgreementEntity.toLease() = Lease(tenantId, monthlyRent, dueDay, start, end, endedOn, openingDebt, openingCredit)

fun RentChangeEntity.toDomain() = RentChange(
    tenantId, month,
    when (kind) {
        RentChangeKind.Discount -> RentChange.Kind.Discount
        RentChangeKind.Waive -> RentChange.Kind.Waive
        RentChangeKind.Pause -> RentChange.Kind.Pause
        RentChangeKind.Resume -> RentChange.Kind.Resume
        RentChangeKind.NewRent -> RentChange.Kind.NewRent
    },
    amount, reason,
)

fun PaymentEntity.toDomain() = Payment(id, tenantId, amount, receivedOn, applyFrom, reversed)
