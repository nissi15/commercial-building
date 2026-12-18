package rw.diamondhouse.domain

import java.time.LocalDate
import java.time.YearMonth

/** Rent coming due: a tenant, the day it is due, and what is still to pay for that month. */
class Due(val tenant: TenantRow, val on: LocalDate, val amount: Long)

/** Unpaid rent falling due from today to six days on. Rent already late is not here; the bell and Payments due cover it. */
fun dueThisWeek(books: Books): List<Due> {
    val first = books.today
    val last = first.plusDays(6)
    val months = listOf(YearMonth.from(first), YearMonth.from(last)).distinct()
    return books.tenants.flatMap { t ->
        val lines = books.statement(t.id)?.months?.associateBy { it.month } ?: emptyMap()
        months.mapNotNull { m ->
            val day = books.dueDate(t.id, m) ?: return@mapNotNull null
            val owing = lines[m]?.owing ?: 0
            if (owing > 0 && !day.isBefore(first) && !day.isAfter(last)) Due(t, day, owing) else null
        }
    }.sortedWith(compareBy<Due> { it.on }.thenByDescending { it.amount })
}

/** One phone notification: what it says, and the page it opens. */
data class Nudge(val id: Int, val title: String, val text: String, val route: String)

/**
 * The morning notifications. The app can't see mobile money or the bank, so it asks the manager:
 * rent due today (did it come in?), rent due in the next two days (remind them?), and late rent.
 * [money] formats an amount, and [due] / [home] are the pages they open.
 */
fun morningNudges(books: Books, money: (Long) -> String, due: String, home: String): List<Nudge> = buildList {
    val week = dueThisWeek(books)
    fun names(list: List<Due>): String {
        val people = list.map { it.tenant.name }.distinct()
        return if (people.size <= 2) people.joinToString(" and ") else "${people[0]}, ${people[1]} and ${people.size - 2} more"
    }
    val today = week.filter { it.on == books.today }
    if (today.isNotEmpty()) add(Nudge(
        1, if (today.size == 1) "Rent due today: ${today[0].tenant.name}" else "${today.size} rents due today",
        "${money(today.sumOf { it.amount })} RWF from ${names(today)}. Did it come in? Tap to mark it paid.", due,
    ))
    val soon = week.filter { it.on.isAfter(books.today) && !it.on.isAfter(books.today.plusDays(2)) }
    if (soon.isNotEmpty()) {
        val first = soon.first()
        val day = if (first.on == books.today.plusDays(1)) "tomorrow" else "on ${first.on.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.UK)}"
        add(Nudge(
            2, if (soon.size == 1) "${first.tenant.name}'s rent is due $day" else "${soon.size} rents are due soon",
            "Send a reminder now, so it's paid on time.", home,
        ))
    }
    val late = books.tenants.filter { it.late && it.balance > 0 }
    if (late.isNotEmpty()) add(Nudge(
        3, if (late.size == 1) "${late[0].name} is late" else "${late.size} tenants are late",
        "${money(late.sumOf { it.balance })} RWF to collect. Tap to send reminders or record what came in.", due,
    ))
}
