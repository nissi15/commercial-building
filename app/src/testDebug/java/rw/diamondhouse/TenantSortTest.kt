package rw.diamondhouse

import org.junit.Assert.assertEquals
import org.junit.Test
import rw.diamondhouse.data.Seed
import rw.diamondhouse.domain.Books
import rw.diamondhouse.ui.screens.TenantSort
import rw.diamondhouse.ui.screens.ordinal

class TenantSortTest {
    private val books = Books.from(Seed.records(), Seed.today!!)
    private val tenants = books.tenants

    @Test fun balanceSortPutsLargestDebtFirst() {
        val sorted = tenants.sortedWith(TenantSort.Balance.order)
        assertEquals(350_000L, sorted.first().balance)
        assertEquals(sorted.map { it.balance }, sorted.map { it.balance }.sortedDescending())
    }

    @Test fun dueDateSortIsByDayOfMonth() {
        val days = tenants.sortedWith(TenantSort.DueDate.order).map { it.dueDay }
        assertEquals(days.sorted(), days)
    }

    @Test fun nameAndRoomSorts() {
        assertEquals("Arrow", tenants.sortedWith(TenantSort.Name.order).first().name)
        assertEquals("A01", tenants.sortedWith(TenantSort.Room.order).first().room)
    }

    @Test fun ordinals() {
        assertEquals(listOf("1st", "2nd", "3rd", "4th", "11th", "12th", "13th", "21st", "22nd", "30th"),
            listOf(1, 2, 3, 4, 11, 12, 13, 21, 22, 30).map(::ordinal))
    }

}
