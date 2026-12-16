package rw.diamondhouse.ui.screens

import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import rw.diamondhouse.BuildConfig
import rw.diamondhouse.data.BackupState
import rw.diamondhouse.data.db.AuditEntity
import rw.diamondhouse.domain.Books
import rw.diamondhouse.ui.Routes
import rw.diamondhouse.ui.components.ButtonStyle
import rw.diamondhouse.ui.components.CircleButton
import rw.diamondhouse.ui.components.DhCard
import rw.diamondhouse.ui.components.Glyph
import rw.diamondhouse.ui.components.ListCard
import rw.diamondhouse.ui.components.ListRow
import rw.diamondhouse.ui.components.Note
import rw.diamondhouse.ui.components.PrimaryButton
import rw.diamondhouse.ui.components.RowDivider
import rw.diamondhouse.ui.components.ScreenTitle
import rw.diamondhouse.ui.components.Segmented
import rw.diamondhouse.ui.components.SubPage
import rw.diamondhouse.ui.components.SumRow
import rw.diamondhouse.ui.components.dateText
import rw.diamondhouse.ui.icons.Lucide

private const val PAGE = 50

/** Which filter a change is under, and its icon. Every action starts with what was changed. */
private val AuditEntity.group get() = when (action.substringBefore(' ')) {
    "Payment", "Expense", "Month" -> 1
    "Tenant", "Tenants", "Agreement", "Rent", "Ending" -> 2
    else -> 3
}

private val AuditEntity.icon get() = when (action.substringBefore(' ')) {
    "Payment" -> Lucide.ReceiptText
    "Expense" -> Lucide.Wallet
    "Month" -> Lucide.CalendarCheck
    "Tenant", "Tenants" -> Lucide.UserRound
    "Agreement", "Rent", "Ending" -> Lucide.ScrollText
    "Repair" -> Lucide.Wrench
    "Document" -> Lucide.FileText
    "Room" -> Lucide.DoorOpen
    else -> Lucide.History
}

/** Everything the manager changed, newest first. */
@Composable
fun HistoryScreen(books: Books, back: () -> Unit, open: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var limit by rememberSaveable { mutableIntStateOf(PAGE) }
    val rows = remember(books, query, filter) {
        val words = query.trim()
        books.history.filter { (filter == 0 || it.group == filter) && (it.action.contains(words, true) || it.detail.contains(words, true)) }
    }
    SubPage(back, action = { CircleButton(Lucide.ArchiveRestore, "Archived tenants", { open(Routes.agreements(archived = true)) }) }) {
        ScreenTitle("Activity history")
        SearchField(query, { query = it; limit = PAGE }, "Search changes")
        Segmented(listOf("All", "Money", "Tenants", "Building"), filter, { filter = it; limit = PAGE })
        ListCard(rows.take(limit), empty = if (books.history.isEmpty()) "Nothing has been changed yet" else "No changes found") { a ->
            ListRow(a.action, a.detail, a.icon, onClick = { open(Routes.change(a.id)) }) {
                Text(dateText(a.at), style = MaterialTheme.typography.bodySmall)
            }
        }
        if (rows.size > limit) PrimaryButton("Show more", { limit += PAGE }, style = ButtonStyle.Alt)
    }
}

@Composable
fun ChangeScreen(books: Books, id: Long, back: () -> Unit, open: (String) -> Unit) {
    val a = books.history.firstOrNull { it.id == id } ?: return
    val payment = a.paymentId?.let(books::payment)
    SubPage(
        back,
        bottom = if (payment == null) null else { { PrimaryButton("View receipt", { open(Routes.receipt(payment.id)) }, icon = Lucide.ReceiptText) } },
    ) {
        ScreenTitle("Change details")
        DhCard(Modifier.fillMaxWidth(), padding = PaddingValues(18.dp), spacing = 8.dp) {
            Glyph(a.icon)
            Text(a.action, style = MaterialTheme.typography.headlineSmall)
            Text(a.detail, style = MaterialTheme.typography.bodyLarge)
            RowDivider()
            SumRow("Changed by", "Owner & manager")
            SumRow("Date", dateText(a.at))
        }
    }
}

@Composable
fun SettingsScreen(state: BackupState, switch: (Boolean) -> Unit, back: () -> Unit, open: (String) -> Unit) {
    SubPage(back) {
        ScreenTitle("Settings")
        ListCard(listOf(Unit)) { ListRow("Manager account", state.licence(), Lucide.UserRound, onClick = { open(Routes.ACCOUNT) }, chevron = true) }
        SyncCard(state, switch, open)
        ListCard(
            listOf(
                Triple("Activity history", Lucide.History, Routes.HISTORY),
                Triple("Archived tenants", Lucide.ArchiveRestore, Routes.agreements(archived = true)),
            ),
        ) { (title, icon, route) -> ListRow(title, icon = icon, onClick = { open(route) }, chevron = true) }
        Note("Diamond House ${BuildConfig.VERSION_NAME}")
    }
}
