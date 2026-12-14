package rw.diamondhouse.ui.screens

import rw.diamondhouse.ui.icons.Lucide
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.ui.zIndex
import rw.diamondhouse.ui.icons.Doodles
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.foundation.layout.padding
import rw.diamondhouse.domain.Books
import rw.diamondhouse.ui.components.CircleButton
import rw.diamondhouse.ui.components.ListCard
import rw.diamondhouse.ui.components.ListRow
import rw.diamondhouse.ui.components.ScreenTitle
import rw.diamondhouse.ui.components.Segmented
import rw.diamondhouse.ui.components.SortMenu
import rw.diamondhouse.domain.TenantRow
import rw.diamondhouse.ui.components.rwf

@Composable
fun TenantsScreen(books: Books, open: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var sort by rememberSaveable { mutableStateOf(TenantSort.Balance) }
    val shown = remember(books, query, filter, sort) {
        books.tenants.filter { t ->
            val matches = query.isBlank() || t.name.contains(query, true) || t.room.contains(query, true)
            val inFilter = when (filter) {
                1 -> t.balance > 0
                2 -> t.balance == 0L
                3 -> t.balance < 0
                else -> true
            }
            matches && inFilter
        }.sortedWith(sort.order)
    }

    TabPage {
        Row(Modifier.fillMaxWidth().padding(top = 6.dp).zIndex(1f), verticalAlignment = Alignment.Top) {
            ScreenTitle("Tenants", "${books.tenants.size} tenants · ${books.vacant.size} rooms vacant", Modifier.weight(1f))
            Image(Doodles.Cloud, null, Modifier.padding(end = 6.dp).size(92.dp, 64.dp).offset(y = 16.dp))
            CircleButton(Lucide.Plus, "New tenant", { open("New tenant") })
        }
        SearchField(query, { query = it }, "Search by tenant or room")
        Segmented(listOf("All", "Due", "Paid", "Credit"), filter, { filter = it })
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (shown.size == 1) "1 tenant" else "${shown.size} tenants",
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(start = 4.dp),
            )
            SortMenu(TenantSort.entries, sort, { it.label }, { sort = it })
        }
        ListCard(shown) { t ->
            val subtitle = if (sort == TenantSort.DueDate) "${t.room} · due ${ordinal(t.dueDay)}" else t.room
            ListRow(t.name, subtitle, Lucide.Building2, onClick = { open("Tenant overview") }) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(rwf(t.balance.coerceAtLeast(0).takeIf { it > 0 } ?: t.monthlyRent), style = MaterialTheme.typography.titleSmall)
                    Text(if (t.balance > 0) (if (t.late) "Late" else "Due") else if (t.balance < 0) "Credit" else "Paid", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

/** Orders for the tenant list. Balance first, so whoever owes most is on top. */
enum class TenantSort(val label: String, val order: Comparator<TenantRow>) {
    Balance("Highest balance", compareByDescending<TenantRow> { it.balance }.thenBy { it.name }),
    DueDate("Due date", compareBy<TenantRow> { it.dueDay }.thenByDescending { it.balance }.thenBy { it.name }),
    Name("Name A–Z", compareBy { it.name.lowercase() }),
    Room("Room", compareBy { it.room }),
}

/** 1 → "1st", 22 → "22nd", 13 → "13th". */
fun ordinal(day: Int): String = day.toString() + when {
    day % 100 in 11..13 -> "th"
    day % 10 == 1 -> "st"
    day % 10 == 2 -> "nd"
    day % 10 == 3 -> "rd"
    else -> "th"
}
