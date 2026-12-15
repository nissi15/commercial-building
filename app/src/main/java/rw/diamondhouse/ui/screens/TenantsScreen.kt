package rw.diamondhouse.ui.screens

import rw.diamondhouse.ui.icons.Lucide
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.ui.zIndex
import rw.diamondhouse.ui.icons.Doodles
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.foundation.layout.padding
import rw.diamondhouse.domain.Books
import rw.diamondhouse.domain.Rooms
import rw.diamondhouse.ui.Routes
import rw.diamondhouse.ui.components.CircleButton
import rw.diamondhouse.ui.components.ListCard
import rw.diamondhouse.ui.components.ScreenTitle
import rw.diamondhouse.ui.components.Segmented
import rw.diamondhouse.domain.TenantRow

@Composable
fun TenantsScreen(books: Books, open: (String) -> Unit) {
    TabPage {
        Row(Modifier.fillMaxWidth().padding(top = 6.dp).zIndex(1f), verticalAlignment = Alignment.Top) {
            ScreenTitle("Tenants", "${books.tenants.size} tenants · ${books.vacant.size} rooms vacant", Modifier.weight(1f))
            Image(Doodles.Cloud, null, Modifier.padding(end = 6.dp).size(92.dp, 64.dp).offset(y = 16.dp))
            CircleButton(Lucide.Plus, "New tenant", { open(Routes.newTenant()) })
        }
        TenantBrowser(books) { open(Routes.tenant(it.id)) }
    }
}

fun TenantRow.matches(query: String): Boolean =
    query.isBlank() || listOf(name, contact, room, phone).any { it.contains(query.trim(), true) }

/** Search, filter, sort and list. Used by Tenants and by Choose tenant. */
@Composable
fun TenantBrowser(books: Books, onPick: (TenantRow) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var sort by rememberSaveable { mutableStateOf(TenantSort.Balance) }
    val shown = remember(books, query, filter, sort) {
        books.tenants.filter { t ->
            t.matches(query) && when (filter) {
                1 -> t.balance > 0
                2 -> t.balance <= 0
                3 -> t.credit > 0
                else -> true
            }
        }.sortedWith(sort.order)
    }
    SearchField(query, { query = it }, "Search by tenant or room")
    Segmented(listOf("All", "Due", "Paid", "Credit"), filter, { filter = it })
    CountAndSort(shown.size, "tenant", TenantSort.entries, sort, { it.label }, { sort = it })
    ListCard(shown) { t -> TenantLine(t, sort) { onPick(t) } }
}

/** Orders for the tenant list. Balance first, so whoever owes most is on top. */
enum class TenantSort(val label: String, val order: Comparator<TenantRow>) {
    Balance("Highest balance", compareByDescending<TenantRow> { it.balance }.thenBy { it.name }),
    DueDate("Due date", compareBy<TenantRow> { it.dueDay }.thenByDescending { it.balance }.thenBy { it.name }),
    Name("Name A–Z", compareBy { it.name.lowercase() }),
    Room("Room", compareBy(Rooms.order) { it.room }),
}

/** 1 → "1st", 22 → "22nd", 13 → "13th". */
fun ordinal(day: Int): String = day.toString() + when {
    day % 100 in 11..13 -> "th"
    day % 10 == 1 -> "st"
    day % 10 == 2 -> "nd"
    day % 10 == 3 -> "rd"
    else -> "th"
}
