package rw.diamondhouse

import org.junit.Assert.assertEquals
import org.junit.Test
import rw.diamondhouse.data.Seed
import rw.diamondhouse.domain.Books
import rw.diamondhouse.domain.Records
import rw.diamondhouse.domain.Phone
import rw.diamondhouse.domain.Reminder
import rw.diamondhouse.domain.RentStatus
import java.time.LocalDate
import java.time.YearMonth

/** The sample data, run through the money rules, gives the prototype's numbers. */
class BooksTest {
    private val books = Books.from(Seed.records(), Seed.today!!)
    private fun month(y: Int, m: Int) = books.months.first { it.month == YearMonth.of(y, m) }

    @Test fun januaryMatchesTheDesign() {
        val jan = books.current
        assertEquals(YearMonth.of(2027, 1), jan.month)
        assertEquals(8_400_000, jan.received)
        assertEquals(37, jan.payments)
        assertEquals(10_500_000, jan.expected)
        assertEquals(620_000, jan.expenses)
        assertEquals(2_100_000, jan.outstanding)
        assertEquals(80, jan.percent)
        assertEquals(false, jan.closed)
    }

    @Test fun tenantsAndRooms() {
        assertEquals(45, books.tenants.size)
        assertEquals(2_100_000, books.outstanding)
        assertEquals(9, books.dueCount)
        assertEquals(36, books.paidCount)
        assertEquals(listOf("D10", "D11", "D12"), books.vacant)
        assertEquals(2, books.openRepairs)
        val kivu = books.tenants.first { it.name == "Kivu Studio" }
        assertEquals(150_000, kivu.balance)
        assertEquals("A12", kivu.room)
        assertEquals(true, kivu.late) // due on the 15th, today is the 19th
    }

    @Test fun closedMonthsCountByPaymentDateAndByRentCovered() {
        val nov = month(2026, 11)
        val dec = month(2026, 12)
        // Nova Print paid December's rent on 29 November.
        assertEquals(10_750_000, nov.received)
        assertEquals(46, nov.payments)
        assertEquals(10_250_000, dec.received)
        assertEquals(44, dec.payments)
        assertEquals(10_500_000, nov.covered)
        assertEquals(10_500_000, dec.covered)
        assertEquals(0, dec.outstanding)
        assertEquals(515_000, nov.expenses)
        assertEquals(480_000, dec.expenses)
        assertEquals(true, nov.closed && dec.closed)
        assertEquals(3, books.months.size)
    }

    @Test fun recentPaymentsAreNewestFirst() {
        val jan = books.paymentsIn(YearMonth.of(2027, 1))
        assertEquals(listOf("DH-0045", "DH-0041", "DH-0034"), jan.take(3).map { it.receiptNo })
        assertEquals("Open Office", jan[1].tenant)
    }

    @Test fun dueTrendFallsToTodaysTotal() {
        assertEquals(7, books.dueTrend.size)
        assertEquals(2_100_000, books.dueTrend.last())
        assertEquals(books.dueTrend.sortedDescending(), books.dueTrend)
    }

    @Test fun emptyPhoneDoesNotCrash() {
        val empty = Books.from(Records(), LocalDate.of(2026, 12, 15))
        assertEquals(1, empty.months.size)
        assertEquals(0, empty.current.percent)
        assertEquals(0, empty.outstanding)
        assertEquals(listOf(0L), empty.dueTrend.distinct())
    }

    private val jan = YearMonth.of(2027, 1)
    private val today = Seed.today!!

    @Test fun previewShowsWhereThePaymentGoes() {
        val part = books.preview(1, 100_000, today, null)!!
        assertEquals(listOf(150_000L, 50_000L, 0L), listOf(part.dueBefore, part.dueAfter, part.creditAfter))
        val over = books.preview(1, 500_000, today, null)!!
        assertEquals(0, over.dueAfter)
        assertEquals(350_000, over.creditAfter)
        assertEquals(listOf("January 2027" to 150_000L, "February 2027" to 350_000L), over.parts.map { it.label to it.amount })
        val ahead = books.preview(1, 100_000, today, jan.plusMonths(1))!!
        assertEquals(150_000, ahead.dueAfter)
        assertEquals(100_000, ahead.creditAfter)
    }

    @Test fun receiptSaysWhichMonthItPaid() {
        assertEquals(listOf("January 2027"), books.paidTowards(45).map { it.label })
        // Nova Print's 29 November payment settled December.
        assertEquals(listOf("December 2026"), books.paidTowards(12002).map { it.label })
        assertEquals(350_000, books.dueAfterReversal(45))
    }

    @Test fun rentForAMonth() {
        val rows = books.rentFor(jan)
        assertEquals(2_100_000, rows.sumOf { it.balance })
        assertEquals(1, rows.count { it.status == RentStatus.Partial })
        assertEquals(8, rows.count { it.status == RentStatus.Unpaid })
        assertEquals(0, books.rentFor(YearMonth.of(2026, 12)).sumOf { it.balance })
        assertEquals(listOf(jan, jan.plusMonths(1)), books.applyChoices(1))
    }

    @Test fun reminderWordingAndNumbers() {
        val kivu = books.tenant(1)!!
        assertEquals(
            "Hello Kivu Studio, your rent balance for room A12 is 150,000 RWF. Thank you, Diamond House.",
            Reminder.fill(Reminder.DEFAULT_TEMPLATE, kivu),
        )
        for (n in listOf("0788 123 456", "+250 788 123 456", "788123456", "250788123456", "00250788123456"))
            assertEquals("250788123456", Reminder.internationalNumber(n))
        assertEquals(null, Reminder.internationalNumber(""))
        assertEquals(null, Reminder.internationalNumber("12345"))
        assertEquals("256772123456", Reminder.internationalNumber("+256 772 123 456"))
        for (n in listOf("0751234567", "078812345", "07881234567", "+250 751 234 567", "0788-12a456", "256772123456"))
            assertEquals(n, null, Reminder.internationalNumber(n))
        for (n in listOf("", "0729999999", "0731234567", "0791234567")) assertEquals(n, null, Phone.check(n))
        for (n in listOf("0", "07", "078", "25", "+25", "+2507", "7", "078812345")) assertEquals(n, true, Phone.check(n)!!.unfinished)
        for (n in listOf("1", "06", "075", "+25075", "07881234567")) assertEquals(n, false, Phone.check(n)!!.unfinished)
    }
}
