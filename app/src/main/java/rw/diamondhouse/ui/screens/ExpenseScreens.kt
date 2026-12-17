package rw.diamondhouse.ui.screens

import rw.diamondhouse.ui.components.FocusDialog
import rw.diamondhouse.ui.components.SlideToConfirm
import rw.diamondhouse.ui.components.LocalToast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import rw.diamondhouse.data.db.ExpenseEntity
import rw.diamondhouse.domain.Books
import rw.diamondhouse.domain.shortLabel
import rw.diamondhouse.ui.Routes
import rw.diamondhouse.ui.Save
import rw.diamondhouse.ui.components.AmountRow
import rw.diamondhouse.ui.components.ButtonStyle
import rw.diamondhouse.ui.components.ChoiceRow
import rw.diamondhouse.ui.components.CircleButton
import rw.diamondhouse.ui.components.DateRow
import rw.diamondhouse.ui.components.DhCard
import rw.diamondhouse.ui.components.ListCard
import rw.diamondhouse.ui.components.ListRow
import rw.diamondhouse.ui.components.Money
import rw.diamondhouse.ui.components.MonthPicker
import rw.diamondhouse.ui.components.Note
import rw.diamondhouse.ui.components.PrimaryButton
import rw.diamondhouse.ui.components.RowDivider
import rw.diamondhouse.ui.components.ScreenTitle
import rw.diamondhouse.ui.components.SubPage
import rw.diamondhouse.ui.components.SumRow
import rw.diamondhouse.ui.components.Tag
import rw.diamondhouse.ui.components.TextRow
import rw.diamondhouse.ui.components.dateText
import rw.diamondhouse.ui.components.rwf
import rw.diamondhouse.ui.icons.Lucide
import java.time.LocalDate
import java.time.YearMonth

const val SHARED_AREAS = "Shared areas"
private val categories = listOf("Services", "Utilities", "Repairs", "Supplies", "Other")
private const val PAGE = 50

enum class ExpenseSort(val label: String, val order: Comparator<ExpenseEntity>) {
    Newest("Newest first", compareByDescending<ExpenseEntity> { it.spentOn }.thenByDescending { it.id }),
    Oldest("Oldest first", compareBy<ExpenseEntity> { it.spentOn }.thenBy { it.id }),
    Highest("Highest amount", compareByDescending<ExpenseEntity> { it.amount }.thenByDescending { it.spentOn }),
    Lowest("Lowest amount", compareBy<ExpenseEntity> { it.amount }.thenByDescending { it.spentOn }),
    Category("Category", compareBy<ExpenseEntity> { it.category }.thenByDescending { it.spentOn }),
}

/** Where a cost or a repair belongs. [current] stays in the list even if its room was removed. */
fun areas(books: Books, current: String): List<String> = (listOf(SHARED_AREAS) + books.rooms + current).distinct()

@Composable
fun ExpensesScreen(books: Books, month: YearMonth?, save: Save, back: () -> Unit, open: (String) -> Unit) {
    var adding by rememberSaveable { mutableStateOf(false) }
    if (adding) ExpenseSheet(books, 0, save) { adding = false }
    // Null is "All".
    val choices = remember(books) { listOf<YearMonth?>(null) + books.months.map { it.month }.reversed() }
    var picked by rememberSaveable { mutableIntStateOf(choices.indexOf(month ?: books.current.month).coerceAtLeast(0)) }
    var sort by rememberSaveable { mutableStateOf(ExpenseSort.Newest) }
    var query by rememberSaveable { mutableStateOf("") }
    var limit by rememberSaveable { mutableIntStateOf(PAGE) }
    val chosen = choices.getOrNull(picked)
    val rows = remember(books, chosen, sort, query) {
        val words = query.trim()
        books.expenses.filter { e ->
            (chosen == null || YearMonth.from(e.spentOn) == chosen) &&
                (words.isEmpty() || listOf(e.name, e.category, e.area, e.reference).any { it.contains(words, true) })
        }.sortedWith(sort.order)
    }
    SubPage(
        back, action = { CircleButton(Lucide.Plus, "New expense", { adding = true }) },
        bottom = { PrimaryButton("Add expense", { adding = true }, icon = Lucide.Plus) },
    ) {
        ScreenTitle("Expenses")
        MonthPicker(choices.map { it?.shortLabel() ?: "All" }, picked, { picked = it; limit = PAGE })
        DhCard(Modifier.fillMaxWidth(), padding = PaddingValues(18.dp), spacing = 8.dp) {
            Text("Total expenses", style = MaterialTheme.typography.bodyMedium)
            Money(rows.sumOf { it.amount })
            // One bar for each expense, or for each month under "All".
            val bars = if (chosen == null) books.months.map { m -> rows.filter { YearMonth.from(it.spentOn) == m.month }.sumOf { it.amount } }
            else rows.sortedBy { it.spentOn }.map { it.amount }
            if (bars.size in 2..31) Bars(bars)
        }
        SearchField(query, { query = it; limit = PAGE }, "Search name, category or room")
        CountAndSort(rows.size, "expense", ExpenseSort.entries, sort, { it.label }, { sort = it })
        ListCard(rows.take(limit), empty = "No expenses here") { e ->
            ListRow(e.name, "${e.category} · ${e.area}", Lucide.ArrowUpRight, onClick = { open(Routes.expense(e.id)) }) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(rwf(e.amount), style = MaterialTheme.typography.titleSmall)
                    Text(dateText(e.spentOn), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (rows.size > limit) PrimaryButton("Show more", { limit += PAGE }, style = ButtonStyle.Alt)
    }
}

@Composable
fun ExpenseScreen(books: Books, id: Long, save: Save, back: () -> Unit, open: (String) -> Unit) {
    val e = books.expense(id) ?: return
    val closed = books.lastClosed?.let { it >= YearMonth.from(e.spentOn) } ?: false
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var removing by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    if (editing) ExpenseSheet(books, id, save) { editing = false }
    val toast = LocalToast.current
    SubPage(
        back, focus = removing,
        bottom = if (closed) null else { {
            error?.let { Note(it, error = true) }
            if (removing) {
                Note("It will no longer count in your totals. Activity history keeps a note of it.")
                SlideToConfirm("Slide to remove", { save({ error = it }, { toast("Expense removed"); back() }) { removeExpense(id) } }, danger = true)
                PrimaryButton("Cancel", { removing = false; error = null }, style = ButtonStyle.Alt)
            } else {
                PrimaryButton("Edit expense", { editing = true }, icon = Lucide.Pencil)
                PrimaryButton("Remove expense", { removing = true }, style = ButtonStyle.Alt)
            }
        } },
    ) {
        ScreenTitle("Expense details")
        DhCard(Modifier.fillMaxWidth(), padding = PaddingValues(18.dp), spacing = 8.dp) {
            Row { Tag(e.category) }
            Money(e.amount)
            Text(e.name, style = MaterialTheme.typography.headlineSmall)
            RowDivider()
            SumRow("Date", dateText(e.spentOn))
            SumRow("Location", e.area)
            SumRow("Reference", e.reference.ifEmpty { "—" })
        }
        e.repairId?.let(books::repair)?.let { r ->
            ListCard(listOf(r)) { ListRow("Repair", it.title, Lucide.Wrench, onClick = { open(Routes.repair(it.id)) }, chevron = true) }
        }
        if (closed) Note("Its month is closed, so it can't be changed.")
    }
}

/** Adds an expense, or changes one when [id] is above 0. Slides up over the page. */
@Composable
fun ExpenseSheet(books: Books, id: Long, save: Save, close: () -> Unit) {
    val old = books.expense(id)
    if (id > 0 && old == null) return
    var name by rememberSaveable { mutableStateOf(old?.name.orEmpty()) }
    var amount by rememberSaveable { mutableStateOf(old?.amount) }
    var category by rememberSaveable { mutableStateOf(old?.category ?: categories[0]) }
    var date by rememberSaveable { mutableStateOf((old?.spentOn ?: books.today).toString()) }
    var area by rememberSaveable { mutableStateOf(old?.area ?: SHARED_AREAS) }
    var reference by rememberSaveable { mutableStateOf(old?.reference.orEmpty()) }
    val toast = LocalToast.current
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    FocusDialog(if (old == null) "Add expense" else "Edit expense", close) { done ->
        FormCard {
            TextRow(Lucide.Pencil, "Description", name, { name = it.take(80); error = null }, "Water supply")
            RowDivider()
            AmountRow(Lucide.Banknote, "Amount", amount) { amount = it; error = null }
            RowDivider()
            ChoiceRow(Lucide.Tag, "Category", (categories + category).distinct(), category, { it }) { category = it }
            RowDivider()
            DateRow(Lucide.Calendar, "Date", LocalDate.parse(date)) { date = it.toString(); error = null }
            RowDivider()
            ChoiceRow(Lucide.DoorOpen, "Location", areas(books, area), area, { it }) { area = it }
            RowDivider()
            TextRow(Lucide.Hash, "Reference", reference, { reference = it.take(60) }, "Optional")
        }
        if (old?.repairId != null) Note("This is the cost of a repair. It is counted once.")
        error?.let { Note(it, error = true) }
        PrimaryButton("Save expense", {
            error = null
            val e = ExpenseEntity(id.coerceAtLeast(0), name, category, area, LocalDate.parse(date), amount ?: 0, old?.repairId, reference)
            save({ error = it }, { toast(if (old == null) "Expense added" else "Expense saved"); done() }) { saveExpense(e) }
        }, icon = Lucide.Save)
    }
}
