package rw.diamondhouse.ui.screens

import rw.diamondhouse.ui.components.SlideToConfirm
import rw.diamondhouse.ui.components.LocalToast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import rw.diamondhouse.domain.Books
import rw.diamondhouse.domain.MonthSummary
import rw.diamondhouse.domain.RoomRow
import rw.diamondhouse.ui.Routes
import rw.diamondhouse.ui.Save
import rw.diamondhouse.ui.components.ButtonStyle
import rw.diamondhouse.ui.components.CircleButton
import rw.diamondhouse.ui.components.DhCard
import rw.diamondhouse.ui.components.ListCard
import rw.diamondhouse.ui.components.ListRow
import rw.diamondhouse.ui.components.Money
import rw.diamondhouse.ui.components.Note
import rw.diamondhouse.ui.components.PrimaryButton
import rw.diamondhouse.ui.components.RowDivider
import rw.diamondhouse.ui.components.ScreenTitle
import rw.diamondhouse.ui.components.Segmented
import rw.diamondhouse.ui.components.SubPage
import rw.diamondhouse.ui.components.SumRow
import rw.diamondhouse.ui.components.Tag
import rw.diamondhouse.ui.components.TagTone
import rw.diamondhouse.ui.components.TextRow
import rw.diamondhouse.ui.components.dateText
import rw.diamondhouse.ui.components.rwf
import rw.diamondhouse.ui.icons.Lucide
import java.time.YearMonth

@Composable
fun RoomsScreen(books: Books, vacantOnly: Boolean, back: () -> Unit, open: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(if (vacantOnly) 2 else 0) }
    val shown = books.roomRows.filter { r ->
        (filter == 0 || (filter == 1) == (r.tenant != null)) &&
            (query.isBlank() || r.code.contains(query.trim(), true) || r.tenant?.name?.contains(query.trim(), true) == true)
    }
    SubPage(back, action = { CircleButton(Lucide.Plus, "Add room", { open(Routes.NEW_ROOM) }) }) {
        ScreenTitle("Rooms", "${if (books.rooms.size == 1) "1 room" else "${books.rooms.size} rooms"} · ${books.vacant.size} vacant")
        SearchField(query, { query = it }, "Search by room or tenant")
        Segmented(listOf("All", "Rented", "Vacant"), filter, { filter = it })
        if (shown.isEmpty()) Note(if (books.rooms.isEmpty()) "No rooms yet. Add one, or import your tenants." else "No rooms here.")
        shown.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                pair.forEach { RoomCard(it, Modifier.weight(1f)) { open(Routes.room(it.code)) } }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun RoomCard(r: RoomRow, modifier: Modifier, onClick: () -> Unit) {
    DhCard(modifier, onClick = onClick, padding = PaddingValues(16.dp), spacing = 7.dp) {
        Icon(if (r.tenant != null) Lucide.DoorClosed else Lucide.DoorOpen, null, modifier = Modifier.size(20.dp))
        Text(r.code, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (r.tenant != null) Text(r.tenant.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        else Tag("Vacant", TagTone.Good)
    }
}

@Composable
fun RoomScreen(books: Books, code: String, save: Save, back: () -> Unit, open: (String) -> Unit) {
    var reporting by rememberSaveable { mutableStateOf(false) }
    if (reporting) RepairSheet(books, 0, code, save) { reporting = false }
    val r = books.roomRows.firstOrNull { it.code == code } ?: return
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val t = r.tenant
    SubPage(
        back,
        bottom = {
            error?.let { Note(it, error = true) }
            if (t != null) PrimaryButton("View tenant", { open(Routes.tenant(t.id)) }, icon = Lucide.UserRound)
            else {
                PrimaryButton("Add a tenant here", { open(Routes.newTenant(code)) }, icon = Lucide.Plus)
                PrimaryButton("Remove room", { error = null; save({ error = it }, back) { removeRoom(code) } }, style = ButtonStyle.Alt)
            }
        },
    ) {
        ScreenTitle("Room $code")
        DhCard(Modifier.fillMaxWidth(), padding = PaddingValues(18.dp), spacing = 8.dp) {
            Row { if (t != null) Tag("Rented") else Tag("Vacant", TagTone.Good) }
            Text(t?.name ?: "Free to rent", style = MaterialTheme.typography.headlineSmall)
            if (t != null) {
                SumRow("Monthly rent", "${rwf(t.monthlyRent)} RWF")
                SumRow("Balance due", "${rwf(t.balance.coerceAtLeast(0))} RWF")
            }
        }
        ListCard(listOf(Unit)) { ListRow("Report a repair", icon = Lucide.Wrench, onClick = { reporting = true }, chevron = true) }
    }
}

@Composable
fun NewRoomScreen(save: Save, back: () -> Unit) {
    var code by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    SubPage(
        back,
        bottom = {
            error?.let { Note(it, error = true) }
            PrimaryButton("Save room", { error = null; save({ error = it }, back) { addRoom(code) } }, icon = Lucide.Check)
        },
    ) {
        ScreenTitle("Add room")
        FormCard { TextRow(Lucide.DoorOpen, "Room", code, { code = it.take(20); error = null }, "D13") }
        Note("The room is vacant until you add a tenant to it.")
    }
}

/** A finished month: what came in and what did not. Closed here, then read only. */
@Composable
fun MonthScreen(books: Books, month: YearMonth, save: Save, back: () -> Unit, open: (String) -> Unit) {
    val m: MonthSummary = books.months.firstOrNull { it.month == month } ?: return
    val next = books.nextToClose
    val toast = LocalToast.current
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    SubPage(
        back,
        bottom = {
            error?.let { Note(it, error = true) }
            if (m.month == next?.month) SlideToConfirm(
                "Slide to close ${m.label}", { error = null; save({ error = it }, { toast("${m.label} closed") }) { closeMonth(month) } },
                icon = Lucide.LockKeyhole,
            )
            PrimaryButton("View receipts", { open(Routes.receipts(month = month)) }, icon = Lucide.ReceiptText, style = ButtonStyle.Alt)
        },
    ) {
        ScreenTitle(m.label)
        DhCard(padding = PaddingValues(18.dp), spacing = 8.dp) {
            Row { if (m.closed) Tag("Closed", icon = Lucide.Lock) else Tag("Open", TagTone.Good) }
            Text("Rent collected", style = MaterialTheme.typography.bodyMedium)
            Money(m.received)
            RowDivider()
            SumRow("Rent expected", "${rwf(m.expected)} RWF")
            SumRow("Rent covered", "${rwf(m.covered)} RWF")
            SumRow("Payments", m.payments.toString())
            SumRow("Unpaid at month end", "${rwf(m.outstanding)} RWF")
            SumRow("Expenses", "${rwf(m.expenses)} RWF")
            RowDivider()
            SumRow("Left after expenses", "${rwf(m.received - m.expenses)} RWF", big = true)
            books.closedOn(month)?.let { SumRow("Closed on", dateText(it)) }
        }
        ListCard(
            listOf(
                Triple("See who paid", Lucide.Users, Routes.status(month)),
                Triple("See expenses", Lucide.Wallet, Routes.expenses(month)),
                Triple("Compare months", Lucide.ChartNoAxesColumn, Routes.COMPARE),
            ),
        ) { (title, icon, route) -> ListRow(title, icon = icon, onClick = { open(route) }, chevron = true) }
        Note(
            when {
                m.closed -> "Nothing dated in a closed month can be added, changed or reversed."
                m.month == next?.month -> "Check that every payment is in first. Closing locks this month, and it can't be opened again."
                next != null && m.month > next.month && m.month < books.current.month -> "Close ${next.label} first."
                else -> "This month isn't over yet, so it can't be closed."
            },
        )
    }
}
