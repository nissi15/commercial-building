package rw.diamondhouse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import rw.diamondhouse.domain.Allocation
import rw.diamondhouse.domain.Lease
import rw.diamondhouse.domain.Ledger
import rw.diamondhouse.domain.Payment
import rw.diamondhouse.domain.RentChange
import rw.diamondhouse.domain.RentChange.Kind
import rw.diamondhouse.domain.RentStatus
import java.time.LocalDate
import java.time.YearMonth

/** The money rules, with the same cases as the prototype's reports.test.cjs. */
class LedgerTest {
    private val nov = YearMonth.of(2026, 11)
    private val dec = YearMonth.of(2026, 12)
    private val jan = YearMonth.of(2027, 1)
    private val feb = YearMonth.of(2027, 2)
    private fun d(s: String) = LocalDate.parse(s)

    /** Kivu Studio: 350,000 a month from November 2026 to December 2027, due on the 15th. */
    private val kivu = Lease(0, 350_000, 15, d("2026-11-01"), d("2027-12-31"))
    private val kivuPaid = listOf(
        Payment(1, 0, 350_000, d("2026-11-20")),
        Payment(2, 0, 350_000, d("2026-12-20")),
        Payment(3, 0, 200_000, d("2027-01-18")),
    )

    @Test fun partPaymentLeavesBalance() {
        val s = Ledger.statement(kivu, emptyList(), kivuPaid, jan)
        assertEquals(150_000, s.balance)
        assertEquals(RentStatus.Partial, s.line(jan)!!.status)
        assertEquals(RentStatus.Paid, s.line(dec)!!.status)
    }

    @Test fun recordingAPaymentReducesTheBalance() {
        val s = Ledger.statement(kivu, emptyList(), kivuPaid + Payment(4, 0, 100_000, d("2027-01-19")), jan)
        assertEquals(50_000, s.balance)
    }

    @Test fun advancePaymentCountsAsReceivedInNovemberButCoversDecember() {
        // Nova Print paid December's rent on 29 November.
        val nova = Lease(1, 250_000, 5, d("2026-11-01"), d("2027-12-31"))
        val pays = listOf(Payment(10, 1, 250_000, d("2026-11-04")), Payment(11, 1, 250_000, d("2026-11-29")))
        val alloc = Ledger.allocate(nova, emptyList(), pays)
        assertEquals(500_000, Ledger.received(pays, nov))
        assertEquals(0, Ledger.received(pays, dec))
        assertEquals(250_000, Ledger.covered(alloc, nov))
        assertEquals(250_000, Ledger.covered(alloc, dec))
        // In credit at the end of November, settled in December, owing again in January.
        assertEquals(-250_000, Ledger.statement(nova, emptyList(), pays, nov).balance)
        assertEquals(0, Ledger.statement(nova, emptyList(), pays, dec).balance)
        assertEquals(250_000, Ledger.statement(nova, emptyList(), pays, jan).balance)
    }

    @Test fun overpaymentRollsIntoTheNextMonth() {
        val pays = kivuPaid + Payment(4, 0, 500_000, d("2027-01-19"))
        val alloc = Ledger.allocate(kivu, emptyList(), pays)
        assertEquals(350_000, Ledger.covered(alloc, jan))
        assertEquals(350_000, Ledger.covered(alloc, feb))
        assertEquals(-350_000, Ledger.statement(kivu, emptyList(), pays, jan).balance)
    }

    @Test fun reversedPaymentCountsNowhere() {
        val pays = kivuPaid + Payment(4, 0, 500_000, d("2027-01-19"), reversed = true)
        val alloc = Ledger.allocate(kivu, emptyList(), pays)
        assertEquals(200_000, Ledger.covered(alloc, jan))
        assertEquals(0, Ledger.covered(alloc, feb))
        assertEquals(200_000, Ledger.received(pays, jan))
        assertEquals(150_000, Ledger.statement(kivu, emptyList(), pays, jan).balance)
    }

    @Test fun applyToSkipsEarlierMonths() {
        // 100,000 marked "Apply to February" leaves January's 150,000 still owing.
        val pays = kivuPaid + Payment(4, 0, 100_000, d("2027-01-19"), applyFrom = feb)
        val s = Ledger.statement(kivu, emptyList(), pays, jan)
        assertEquals(100_000, s.line(feb)!!.covered)
        assertEquals(150_000, s.line(jan)!!.owing)
        assertEquals(150_000, s.due) // January is still owed in full
        assertEquals(100_000, s.credit) // and February's money shows as paid ahead
        assertEquals(50_000, s.balance)
    }

    @Test fun waivedMonthChargesNothingAndThePaymentMovesOn() {
        val waive = listOf(RentChange(0, jan, Kind.Waive, reason = "Water cut"))
        assertEquals(0, Ledger.charge(kivu, waive, jan))
        val s = Ledger.statement(kivu, waive, kivuPaid, jan)
        assertEquals(-200_000, s.balance)
        assertEquals(200_000, s.line(feb)!!.covered)
    }

    @Test fun discountPauseAndNewRent() {
        assertEquals(300_000, Ledger.charge(kivu, listOf(RentChange(0, jan, Kind.Discount, 50_000)), jan))
        val paused = listOf(RentChange(0, jan, Kind.Pause), RentChange(0, YearMonth.of(2027, 3), Kind.Resume))
        assertEquals(0, Ledger.charge(kivu, paused, jan))
        assertEquals(0, Ledger.charge(kivu, paused, feb))
        assertEquals(350_000, Ledger.charge(kivu, paused, YearMonth.of(2027, 3)))
        val raise = listOf(RentChange(0, feb, Kind.NewRent, 400_000))
        assertEquals(350_000, Ledger.charge(kivu, raise, jan))
        assertEquals(400_000, Ledger.charge(kivu, raise, YearMonth.of(2027, 6)))
    }

    @Test fun noRentOutsideTheAgreementOrAfterItEnds() {
        assertEquals(0, Ledger.charge(kivu, emptyList(), YearMonth.of(2026, 10)))
        assertEquals(0, Ledger.charge(kivu, emptyList(), YearMonth.of(2028, 1)))
        val ended = kivu.copy(endedOn = d("2027-01-19"))
        assertEquals(350_000, Ledger.charge(ended, emptyList(), jan))
        assertEquals(0, Ledger.charge(ended, emptyList(), feb))
    }

    @Test fun openingDebtIsSettledFirst() {
        val lease = kivu.copy(openingDebt = 100_000)
        val alloc = Ledger.allocate(lease, emptyList(), listOf(Payment(1, 0, 400_000, d("2026-11-10"))))
        assertEquals(listOf(Allocation(1, 0, null, 100_000), Allocation(1, 0, nov, 300_000)), alloc)
        assertEquals(50_000, Ledger.statement(lease, emptyList(), listOf(Payment(1, 0, 400_000, d("2026-11-10"))), nov).balance)
    }

    @Test fun openingCreditCoversTheFirstRent() {
        val lease = kivu.copy(openingCredit = 50_000)
        val s = Ledger.statement(lease, emptyList(), emptyList(), nov)
        assertEquals(300_000, s.balance)
        assertEquals(300_000, s.line(nov)!!.owing)
    }

    @Test fun dueDateUsesTheLastDayOfShortMonths() {
        val lease = kivu.copy(dueDay = 31)
        assertEquals(d("2027-02-28"), lease.dueDate(feb))
        assertEquals(d("2027-01-31"), lease.dueDate(jan))
    }

    @Test fun lateOnlyAfterTheDueDate() {
        val line = Ledger.statement(kivu, emptyList(), kivuPaid, jan).line(jan)!!
        assertFalse(Ledger.isLate(kivu, line, d("2027-01-15")))
        assertTrue(Ledger.isLate(kivu, line, d("2027-01-16")))
    }
}
