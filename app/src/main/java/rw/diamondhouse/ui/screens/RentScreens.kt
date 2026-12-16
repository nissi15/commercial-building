package rw.diamondhouse.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import rw.diamondhouse.domain.Books
import rw.diamondhouse.domain.PaymentRow
import rw.diamondhouse.domain.RentStatus
import rw.diamondhouse.domain.Rooms
import rw.diamondhouse.domain.TenantRow
import rw.diamondhouse.domain.shortLabel
import rw.diamondhouse.ui.Routes
import rw.diamondhouse.ui.components.ButtonStyle
import rw.diamondhouse.ui.components.DhCard
import rw.diamondhouse.ui.components.ListCard
import rw.diamondhouse.ui.components.ListRow
import rw.diamondhouse.ui.components.Money
import rw.diamondhouse.ui.components.MonthPicker
import rw.diamondhouse.ui.components.PrimaryButton
import rw.diamondhouse.ui.components.ScreenTitle
import rw.diamondhouse.ui.components.Segmented
import rw.diamondhouse.ui.components.SortMenu
import rw.diamondhouse.ui.components.SubPage
import rw.diamondhouse.ui.components.Tag
import rw.diamondhouse.ui.components.TagTone
import rw.diamondhouse.ui.components.rwf
import rw.diamondhouse.ui.icons.Lucide
import java.time.YearMonth

/** "9 tenants ........ ⇅ Highest balance ⌄" */
@Composable
fun <T> CountAndSort(count: Int, noun: String, options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (count == 1) "1 $noun" else "$count ${noun}s",
            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(start = 4.dp),
        )
        SortMenu(options, selected, label, onSelect)
    }
}

/** Who owes rent: everything owed, or one month's rent. */
@Composable
fun DueScreen(books: Books, back: () -> Unit, open: (String) -> Unit) {
    // Null is "All": every unpaid month and any opening debt.
    val choices = remember(books) { listOf<YearMonth?>(null) + books.months.map { it.month }.reversed() }
    var picked by rememberSaveable { mutableIntStateOf(0) }
    var sort by rememberSaveable { mutableStateOf(TenantSort.Balance) }
    val month = choices.getOrNull(picked)
    val rows = remember(books, month, sort) {
        (if (month == null) books.tenants else books.rentFor(month)).filter { it.balance > 0 }.sortedWith(sort.order)
    }
    SubPage(back, bottom = { PrimaryButton("Prepare reminders", { open(Routes.reminders()) }, icon = Lucide.Bell) }) {
        ScreenTitle("Payments due")
        MonthPicker(choices.map { it?.shortLabel() ?: "All" }, picked, { picked = it })
        DhCard(padding = PaddingValues(18.dp), spacing = 8.dp) {
            Text(
                when (rows.size) {
                    0 -> "Nobody owes rent"
                    1 -> "1 tenant with a balance"
                    else -> "${rows.size} tenants with a balance"
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            Money(rows.sumOf { it.balance })
            // The line shows this month's rent being paid off, so earlier months have none.
            if (month == null || month == books.current.month) AreaLine(books.dueTrend)
        }
        CountAndSort(rows.size, "tenant", TenantSort.entries, sort, { it.label }, { sort = it })
        ListCard(rows, empty = "All rent is paid") { t -> TenantLine(t, sort) { open(Routes.tenant(t.id)) } }
    }
}

/** Who has paid for a month. */
@Composable
fun StatusScreen(books: Books, start: YearMonth?, back: () -> Unit, open: (String) -> Unit) {
    val months = remember(books) { books.months.map { it.month }.reversed() }
    var picked by rememberSaveable { mutableIntStateOf(months.indexOf(start).coerceAtLeast(0)) }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var sort by rememberSaveable { mutableStateOf(TenantSort.Balance) }
    val month = months[picked.coerceIn(months.indices)]
    val all = remember(books, month) { books.rentFor(month).filter { it.status != RentStatus.NoRent } }
    val paid = all.count { it.status == RentStatus.Paid }
    val shown = remember(all, filter, sort) {
        val wanted = listOf(null, RentStatus.Paid, RentStatus.Partial, RentStatus.Unpaid)[filter]
        all.filter { wanted == null || it.status == wanted }.sortedWith(sort.order)
    }
    SubPage(back, bottom = { PrimaryButton("Prepare reminders", { open(Routes.reminders()) }, icon = Lucide.Bell) }) {
        ScreenTitle("Rent status")
        MonthPicker(months.map { it.shortLabel() }, picked, { picked = it })
        DhCard(padding = PaddingValues(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$paid of ${all.size} paid", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                if (paid == all.size) Tag("All paid", TagTone.Good) else Tag("${all.size - paid} due")
            }
            Gauge(paid, all.size)
        }
        Segmented(listOf("All", "Paid", "Partial", "Unpaid"), filter, { filter = it })
        CountAndSort(shown.size, "tenant", TenantSort.entries, sort, { it.label }, { sort = it })
        ListCard(shown) { t -> TenantLine(t, sort) { open(Routes.tenant(t.id)) } }
    }
}

enum class PaymentSort(val label: String, val order: Comparator<PaymentRow>) {
    Newest("Newest first", compareByDescending<PaymentRow> { it.receivedOn }.thenByDescending { it.id }),
    Oldest("Oldest first", compareBy<PaymentRow> { it.receivedOn }.thenBy { it.id }),
    Highest("Highest amount", compareByDescending<PaymentRow> { it.amount }.thenByDescending { it.receivedOn }),
    Lowest("Lowest amount", compareBy<PaymentRow> { it.amount }.thenByDescending { it.receivedOn }),
    Tenant("Tenant A–Z", compareBy<PaymentRow> { it.tenant.lowercase() }.thenByDescending { it.receivedOn }),
    Room("Room", compareBy<PaymentRow, String>(Rooms.order) { it.room }.thenByDescending { it.receivedOn }),
}

private const val PAGE = 50

/** Every receipt, for one month or all, for one tenant or everyone. */
@Composable
fun ReceiptsScreen(books: Books, tenantId: Long?, month: YearMonth?, back: () -> Unit, open: (String) -> Unit) {
    val choices = remember(books) { listOf<YearMonth?>(null) + books.months.map { it.month }.reversed() }
    var picked by rememberSaveable { mutableIntStateOf(choices.indexOf(month).coerceAtLeast(0)) }
    var sort by rememberSaveable { mutableStateOf(PaymentSort.Newest) }
    var query by rememberSaveable { mutableStateOf("") }
    var limit by rememberSaveable { mutableIntStateOf(PAGE) }
    val chosen = choices.getOrNull(picked)
    val tenant = tenantId?.let { books.tenant(it) }
    val rows = remember(books, chosen, sort, query, tenantId) {
        val words = query.trim()
        books.payments.filter { p ->
            (tenantId == null || p.tenantId == tenantId) &&
                (chosen == null || YearMonth.from(p.receivedOn) == chosen) &&
                (words.isEmpty() || listOf(p.tenant, p.room, p.receiptNo, p.reference).any { it.contains(words, true) })
        }.sortedWith(sort.order)
    }
    val record = if (tenantId != null) Routes.pay(tenantId) else Routes.PICK
    SubPage(back, bottom = { PrimaryButton("Record payment", { open(record) }, icon = Lucide.Plus) }) {
        ScreenTitle("Receipts", tenant?.let { "${it.name} · ${it.room}" })
        MonthPicker(choices.map { it?.shortLabel() ?: "All" }, picked, { picked = it; limit = PAGE })
        SearchField(query, { query = it; limit = PAGE }, "Search name, room or receipt")
        DhCard(Modifier.fillMaxWidth(), padding = PaddingValues(horizontal = 18.dp, vertical = 15.dp), spacing = 2.dp) {
            Text("Received", style = MaterialTheme.typography.bodyMedium)
            Money(rows.filterNot { it.reversed }.sumOf { it.amount }, size = 28.sp)
        }
        // One tenant's receipts need no tenant or room order.
        val orders = if (tenantId == null) PaymentSort.entries else PaymentSort.entries.take(4)
        CountAndSort(rows.size, "receipt", orders, sort, { it.label }, { sort = it })
        ListCard(rows.take(limit), empty = "No receipts found") { p -> PaymentLine(p) { open(Routes.receipt(p.id)) } }
        if (rows.size > limit) PrimaryButton("Show more", { limit += PAGE }, style = ButtonStyle.Alt)
    }
}

/** A tenant in a list, with what they owe. */
@Composable
fun TenantLine(t: TenantRow, sort: TenantSort? = null, onClick: () -> Unit) {
    val subtitle = if (sort == TenantSort.DueDate) "${t.room} · due ${ordinal(t.dueDay)}" else t.room
    ListRow(t.name, subtitle, Lucide.Building2, onClick = onClick) {
        Column(horizontalAlignment = Alignment.End) {
            Text(
                rwf(if (t.balance > 0) t.balance else if (t.credit > 0) t.credit else t.monthlyRent),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                when {
                    t.balance > 0 && t.late -> "Late"
                    t.balance > 0 -> "Due"
                    t.credit > 0 -> "Credit"
                    t.status == RentStatus.NoRent -> "No rent"
                    else -> "Paid"
                },
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
