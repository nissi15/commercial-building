package rw.diamondhouse.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import rw.diamondhouse.domain.Books
import rw.diamondhouse.domain.MonthSummary
import rw.diamondhouse.ui.Routes
import rw.diamondhouse.ui.components.ListCard
import rw.diamondhouse.ui.components.ListRow
import rw.diamondhouse.ui.components.Note
import rw.diamondhouse.ui.components.PrimaryButton
import rw.diamondhouse.ui.components.ScreenTitle
import rw.diamondhouse.ui.components.Segmented
import rw.diamondhouse.ui.components.SubPage
import rw.diamondhouse.ui.components.pressable
import rw.diamondhouse.ui.components.rwf
import rw.diamondhouse.ui.components.rwfShort
import rw.diamondhouse.ui.icons.Lucide
import rw.diamondhouse.ui.theme.Dh
import java.time.YearMonth

/** Chooses the month Home shows. */
@Composable
fun PeriodScreen(books: Books, shown: YearMonth, choose: (YearMonth) -> Unit, back: () -> Unit, open: (String) -> Unit) {
    SubPage(back, bottom = { PrimaryButton("Compare months", { open(Routes.COMPARE) }, icon = Lucide.ChartNoAxesColumn) }) {
        ScreenTitle("Statement period", "Rent collected each month, in RWF")
        ListCard(books.months.reversed()) { m ->
            val state = if (m.month == books.current.month) "This month" else if (m.closed) "Closed" else "Not closed yet"
            ListRow(m.label, state, if (m.month == shown) Lucide.CalendarCheck else Lucide.Calendar, onClick = { choose(m.month) }) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(rwf(m.received), style = MaterialTheme.typography.titleSmall)
                    if (m.month == shown) Text("On Home", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

private enum class Measure(val label: String, val of: (MonthSummary) -> Long, val help: String) {
    Received("Received", { it.received }, "Counted in the month the money came in, even if it was for another month."),
    Covered("Rent covered", { it.covered }, "Counted in the month the rent was for, even if it was paid early or late."),
    Expenses("Expenses", { it.expenses }, "Counted in the month the money was spent."),
}

private enum class MonthSort(val label: String) { Newest("Newest first"), Oldest("Oldest first"), Highest("Highest amount"), Lowest("Lowest amount") }

@Composable
fun CompareScreen(books: Books, back: () -> Unit, open: (String) -> Unit) {
    var picked by rememberSaveable { mutableIntStateOf(0) }
    var sort by rememberSaveable { mutableStateOf(MonthSort.Newest) }
    val measure = Measure.entries[picked]
    val months = when (sort) {
        MonthSort.Newest -> books.months.reversed()
        MonthSort.Oldest -> books.months
        MonthSort.Highest -> books.months.sortedByDescending(measure.of)
        MonthSort.Lowest -> books.months.sortedBy(measure.of)
    }
    val largest = months.maxOf(measure.of).coerceAtLeast(1)
    SubPage(back) {
        ScreenTitle("Compare months", "All amounts in RWF")
        Segmented(Measure.entries.map { it.label }, picked, { picked = it })
        CountAndSort(months.size, "month", MonthSort.entries, sort, { it.label }, { sort = it })
        ListCard(months) { m ->
            val amount = measure.of(m)
            Column(
                Modifier.fillMaxWidth().pressable { open(Routes.month(m.month)) }.padding(horizontal = 4.dp, vertical = 15.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Row {
                    Text(m.label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    Text(rwf(amount), style = MaterialTheme.typography.titleSmall)
                }
                Box(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(Dh.GaugeEmpty)) {
                    Box(Modifier.fillMaxWidth(amount.toFloat() / largest).height(7.dp).clip(CircleShape).background(Dh.Primary))
                }
                Text(
                    when (measure) {
                        Measure.Received -> if (m.payments == 1) "1 payment" else "${m.payments} payments"
                        Measure.Covered -> if (m.expected == 0L) "No rent expected" else "${m.covered * 100 / m.expected}% of ${rwfShort(m.expected)} expected"
                        Measure.Expenses -> books.expensesIn(m.month).size.let { if (it == 1) "1 expense" else "$it expenses" }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        Note(measure.help)
    }
}
