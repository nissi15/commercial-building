package rw.diamondhouse.domain

import java.time.LocalDate
import java.time.YearMonth

/*
 * The money rules. Plain Kotlin with no Android code, so every rule is unit-tested.
 *
 * Rules (the same as the prototype's reports.js):
 *  - Amounts are whole Rwandan francs (Long). RWF has no smaller unit.
 *  - A receipt is never deleted. A reversed payment stays on record but counts nowhere.
 *  - "Received" counts a payment in the month it was received.
 *  - "Rent covered" counts it in the month(s) it settles. Payments settle the oldest unpaid
 *    rent first, unless the manager chose the month to start from ("Apply to").
 *  - Money left after the last month of the agreement is credit.
 */

/** A tenant's agreement: what they pay, when, and for how long. */
data class Lease(
    val tenantId: Long,
    val monthlyRent: Long,
    /** Day of the month rent is due, 1 to 31. Short months use their last day. */
    val dueDay: Int,
    val start: LocalDate,
    val end: LocalDate,
    /** Set when the agreement was ended early. No rent is charged after this month. */
    val endedOn: LocalDate? = null,
    /** Debt carried over from before the app, confirmed by the manager during import. */
    val openingDebt: Long = 0,
    /** Credit carried over from before the app. */
    val openingCredit: Long = 0,
) {
    val firstMonth: YearMonth get() = YearMonth.from(start)
    val lastMonth: YearMonth get() = YearMonth.from(endedOn?.takeIf { it < end } ?: end)

    fun dueDate(month: YearMonth): LocalDate = month.atDay(dueDay.coerceIn(1, month.lengthOfMonth()))
}

/** A change to one month's rent, or to the rent from a month onwards. */
data class RentChange(
    val tenantId: Long,
    val month: YearMonth,
    val kind: Kind,
    /** Discount amount, or the new monthly rent. Unused for the other kinds. */
    val amount: Long = 0,
    val reason: String = "",
) {
    enum class Kind {
        /** Reduce this month's rent by [amount]. */
        Discount,
        /** No rent this month. */
        Waive,
        /** No rent from this month until a [Resume]. */
        Pause,
        Resume,
        /** Rent becomes [amount] from this month onwards. */
        NewRent,
    }
}

data class Payment(
    val id: Long,
    val tenantId: Long,
    val amount: Long,
    val receivedOn: LocalDate,
    /** The month the manager chose to start settling from. Null means the oldest unpaid month. */
    val applyFrom: YearMonth? = null,
    val reversed: Boolean = false,
)

/**
 * Part of a payment that settles one month. A null [month] means the opening debt.
 * [paymentId] is [OPENING_CREDIT] when the money is credit carried over from before the app.
 */
data class Allocation(val paymentId: Long, val tenantId: Long, val month: YearMonth?, val amount: Long) {
    companion object {
        const val OPENING_CREDIT = -1L
    }
}

enum class RentStatus { Paid, Partial, Unpaid, NoRent }

data class MonthLine(val month: YearMonth, val charged: Long, val covered: Long) {
    val owing: Long get() = (charged - covered).coerceAtLeast(0)
    val status: RentStatus
        get() = when {
            charged == 0L -> RentStatus.NoRent
            covered >= charged -> RentStatus.Paid
            covered > 0 -> RentStatus.Partial
            else -> RentStatus.Unpaid
        }
}

/** Everything about one tenant's money, as of a month. */
data class Statement(
    val tenantId: Long,
    val asOf: YearMonth,
    val openingDebt: Long,
    val openingCredit: Long,
    /** Rent charged from the first month up to and including [asOf]. */
    val charged: Long,
    /** Payments received up to the end of [asOf], reversals excluded. */
    val paid: Long,
    /** Every month of the agreement, with what had been paid towards it by the end of [asOf]. */
    val months: List<MonthLine>,
    /** Part of [openingDebt] not yet paid. */
    val openingOwing: Long,
) {
    /** What is owed less what was paid ahead. Negative means the tenant is in credit overall. */
    val balance: Long get() = openingDebt - openingCredit + charged - paid
    /** Rent owed up to [asOf]. Money the manager put towards a later month does not reduce it. */
    val due: Long get() = openingOwing + months.filter { it.month <= asOf }.sumOf { it.owing }
    /** Money paid ahead: put towards later months, or not needed yet. */
    val credit: Long get() = due - balance
    fun line(month: YearMonth): MonthLine? = months.firstOrNull { it.month == month }
}

object Ledger {

    private fun changesTo(lease: Lease, changes: List<RentChange>, month: YearMonth) =
        changes.filter { it.tenantId == lease.tenantId && it.month <= month }.sortedBy { it.month }

    /** The agreed rent in [month], before discounts, pauses and free months. */
    fun rentAt(lease: Lease, changes: List<RentChange>, month: YearMonth): Long =
        changesTo(lease, changes, month).lastOrNull { it.kind == RentChange.Kind.NewRent }?.amount ?: lease.monthlyRent

    fun isPaused(lease: Lease, changes: List<RentChange>, month: YearMonth): Boolean =
        changesTo(lease, changes, month).lastOrNull { it.kind == RentChange.Kind.Pause || it.kind == RentChange.Kind.Resume }
            ?.kind == RentChange.Kind.Pause

    /** Rent charged for [month] under [lease], after any changes. */
    fun charge(lease: Lease, changes: List<RentChange>, month: YearMonth): Long {
        if (month < lease.firstMonth || month > lease.lastMonth) return 0
        if (isPaused(lease, changes, month)) return 0
        val rent = rentAt(lease, changes, month)
        val thisMonth = changesTo(lease, changes, month).filter { it.month == month }
        if (thisMonth.any { it.kind == RentChange.Kind.Waive }) return 0
        val discount = thisMonth.filter { it.kind == RentChange.Kind.Discount }.sumOf { it.amount }
        return (rent - discount).coerceAtLeast(0)
    }

    /**
     * Splits each payment over the months it settles. Payments are applied in the order they were
     * received. Each fills the opening debt first, then the oldest month with rent still owing,
     * or starts at its [Payment.applyFrom] month. Money that fits in no month of the agreement is
     * left unallocated: it shows as credit in the [Statement] balance.
     */
    fun allocate(lease: Lease, changes: List<RentChange>, payments: List<Payment>): List<Allocation> {
        val months = monthsOf(lease)
        val owing = months.associateWith { charge(lease, changes, it) }.toMutableMap()
        var openingLeft = (lease.openingDebt - lease.openingCredit).coerceAtLeast(0)
        // Opening credit settles the earliest rent, as if it were a payment received before the first month.
        val result = mutableListOf<Allocation>()
        var creditLeft = (lease.openingCredit - lease.openingDebt).coerceAtLeast(0)
        for (m in months) {
            if (creditLeft == 0L) break
            val take = minOf(creditLeft, owing.getValue(m))
            if (take == 0L) continue
            result += Allocation(Allocation.OPENING_CREDIT, lease.tenantId, m, take)
            owing[m] = owing.getValue(m) - take
            creditLeft -= take
        }

        val ordered = payments.filter { it.tenantId == lease.tenantId && !it.reversed }
            .sortedWith(compareBy<Payment> { it.receivedOn }.thenBy { it.id })
        for (p in ordered) {
            var left = p.amount
            if (p.applyFrom == null && openingLeft > 0) {
                val take = minOf(left, openingLeft)
                result += Allocation(p.id, p.tenantId, null, take)
                openingLeft -= take
                left -= take
            }
            for (m in months) {
                if (left == 0L) break
                if (p.applyFrom != null && m < p.applyFrom) continue
                val take = minOf(left, owing.getValue(m))
                if (take == 0L) continue
                result += Allocation(p.id, p.tenantId, m, take)
                owing[m] = owing.getValue(m) - take
                left -= take
            }
        }
        return result
    }

    fun statement(lease: Lease, changes: List<RentChange>, payments: List<Payment>, asOf: YearMonth): Statement {
        val known = payments.filter {
            it.tenantId == lease.tenantId && !it.reversed && YearMonth.from(it.receivedOn) <= asOf
        }
        val allocations = allocate(lease, changes, known)
        val lines = monthsOf(lease).map { m ->
            MonthLine(m, charge(lease, changes, m), allocations.filter { it.month == m }.sumOf { it.amount })
        }
        return Statement(
            tenantId = lease.tenantId,
            asOf = asOf,
            openingDebt = lease.openingDebt,
            openingCredit = lease.openingCredit,
            charged = lines.filter { it.month <= asOf }.sumOf { it.charged },
            paid = known.sumOf { it.amount },
            months = lines,
            openingOwing = (lease.openingDebt - lease.openingCredit).coerceAtLeast(0) -
                allocations.filter { it.month == null }.sumOf { it.amount },
        )
    }

    /** Rent for [month] is late once its due date has passed and it is not fully paid. */
    fun isLate(lease: Lease, line: MonthLine, today: LocalDate): Boolean =
        line.charged > 0 && line.covered < line.charged && today.isAfter(lease.dueDate(line.month))

    /** Total received in [month], by payment date. Reversed payments are excluded. */
    fun received(payments: List<Payment>, month: YearMonth): Long =
        payments.filter { !it.reversed && YearMonth.from(it.receivedOn) == month }.sumOf { it.amount }

    /** Total rent settled for [month], whenever it was paid. */
    fun covered(allocations: List<Allocation>, month: YearMonth): Long =
        allocations.filter { it.month == month }.sumOf { it.amount }

    private fun monthsOf(lease: Lease): List<YearMonth> =
        generateSequence(lease.firstMonth) { it.plusMonths(1) }.takeWhile { it <= lease.lastMonth }.toList()
}
