package rw.diamondhouse.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import rw.diamondhouse.data.db.Channel
import rw.diamondhouse.domain.Books
import rw.diamondhouse.domain.LeaseState
import rw.diamondhouse.domain.TenantDraft
import rw.diamondhouse.domain.label
import rw.diamondhouse.ui.Routes
import rw.diamondhouse.ui.Save
import rw.diamondhouse.ui.components.AmountRow
import rw.diamondhouse.ui.components.ButtonStyle
import rw.diamondhouse.ui.components.ChoiceRow
import rw.diamondhouse.ui.components.DateRow
import rw.diamondhouse.ui.components.DhCard
import rw.diamondhouse.ui.components.ListCard
import rw.diamondhouse.ui.components.ListRow
import rw.diamondhouse.ui.components.Note
import rw.diamondhouse.ui.components.PillButton
import rw.diamondhouse.ui.components.PrimaryButton
import rw.diamondhouse.ui.components.RowDivider
import rw.diamondhouse.ui.components.ScreenTitle
import rw.diamondhouse.ui.components.SectionLabel
import rw.diamondhouse.ui.components.SubPage
import rw.diamondhouse.ui.components.SumRow
import rw.diamondhouse.ui.components.TextRow
import rw.diamondhouse.ui.components.rwf
import rw.diamondhouse.ui.icons.Lucide
import java.time.LocalDate
import java.time.YearMonth

val Channel.title get() = if (this == Channel.Sms) "SMS" else "WhatsApp"

/** A blank form: rent from the 1st of this month until the end of next year. */
fun newDraft(today: LocalDate, room: String = "") =
    TenantDraft(rooms = room, start = today.withDayOfMonth(1), end = LocalDate.of(today.year + 1, 12, 31))

/**
 * The fields for one tenant, used when adding, editing and checking an imported row.
 * [withRent] is off when editing: rent and the end date change on their own screens, so past months keep their rent.
 */
@Composable
fun TenantFields(d: TenantDraft, change: (TenantDraft) -> Unit, vacant: List<String>, withRent: Boolean) {
    SectionLabel("Business and contact")
    FormCard {
        TextRow(Lucide.Building2, "Business", d.name, { change(d.copy(name = it)) }, "Name on receipts")
        RowDivider()
        TextRow(Lucide.UserRound, "Contact", d.contact, { change(d.copy(contact = it)) }, "Full name")
        RowDivider()
        TextRow(Lucide.Phone, "Phone", d.phone, { change(d.copy(phone = it)) }, "078…", KeyboardType.Phone)
        RowDivider()
        TextRow(Lucide.Phone, "Second phone", d.otherPhone, { change(d.copy(otherPhone = it)) }, "Optional", KeyboardType.Phone)
        RowDivider()
        TextRow(Lucide.Hash, "TIN", d.tin, { change(d.copy(tin = it)) }, "Optional", KeyboardType.Number)
        RowDivider()
        ChoiceRow(Lucide.MessageCircle, "Reminders", Channel.entries, d.channel, { it.title }, { change(d.copy(channel = it)) })
    }
    SectionLabel("Lease")
    FormCard {
        TextRow(Lucide.DoorClosed, "Rooms", d.rooms, { change(d.copy(rooms = it)) }, "A1, A2")
        if (withRent) {
            RowDivider()
            AmountRow(Lucide.Banknote, "Monthly rent", d.rent) { change(d.copy(rent = it)) }
        }
        RowDivider()
        TextRow(
            Lucide.Calendar, "Due day", d.dueDay?.toString().orEmpty(),
            { typed -> change(d.copy(dueDay = typed.filter(Char::isDigit).take(2).toIntOrNull())) }, "1 to 31", KeyboardType.Number,
        )
        RowDivider()
        DateRow(Lucide.CalendarCheck, "Starts", d.start) { change(d.copy(start = it)) }
        if (withRent) {
            RowDivider()
            DateRow(Lucide.CalendarX, "Ends", d.end) { change(d.copy(end = it)) }
        }
    }
    val free = vacant - d.roomCodes.toSet()
    if (free.isNotEmpty()) {
        Text("Vacant rooms", style = MaterialTheme.typography.bodyMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(free) { code -> PillButton(code, { change(d.copy(rooms = (d.roomCodes + code).joinToString(", "))) }, icon = Lucide.Plus) }
        }
    }
    SectionLabel("Before ${YearMonth.from(d.start).label()}")
    FormCard {
        AmountRow(Lucide.Clock, "Already owed", d.openingDebt) { change(d.copy(openingDebt = it ?: 0)) }
        RowDivider()
        AmountRow(Lucide.Coins, "Already paid ahead", d.openingCredit) { change(d.copy(openingCredit = it ?: 0)) }
    }
    Note("Leave these at 0 if the tenant owed nothing and had paid nothing ahead when the app started.")
}

@Composable
fun FormCard(content: @Composable () -> Unit) =
    DhCard(padding = PaddingValues(horizontal = 17.dp, vertical = 3.dp), spacing = 0.dp) { content() }

@Composable
fun NewTenantScreen(books: Books, room: String, save: Save, back: () -> Unit, added: (Long) -> Unit) {
    var d by rememberSaveable { mutableStateOf(newDraft(books.today, room)) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    SubPage(
        back,
        bottom = {
            error?.let { Note(it, error = true) }
            PrimaryButton("Add tenant", {
                error = d.problem()
                var id = 0L
                if (error == null) save({ error = it }, { added(id) }) { id = addTenant(d) }
            }, icon = Lucide.Check)
        },
    ) {
        ScreenTitle("New tenant")
        TenantFields(d, { d = it; error = null }, books.vacant, withRent = true)
    }
}

@Composable
fun EditTenantScreen(books: Books, tenantId: Long, save: Save, back: () -> Unit) {
    val t = books.details(tenantId) ?: return
    val a = books.agreement(tenantId) ?: return
    var d by rememberSaveable {
        mutableStateOf(
            TenantDraft(
                t.name, t.contactName, t.phone, t.otherPhone, t.tin, t.channel, books.roomsOf(tenantId).joinToString(", "),
                a.monthlyRent, a.dueDay, a.start, a.end, a.openingDebt, a.openingCredit,
            ),
        )
    }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    SubPage(
        back,
        bottom = {
            error?.let { Note(it, error = true) }
            PrimaryButton("Save changes", {
                error = d.problem()
                if (error == null) save({ error = it }, back) { editTenant(tenantId, d) }
            }, icon = Lucide.Check)
        },
    ) {
        ScreenTitle("Edit tenant")
        TenantFields(d, { d = it; error = null }, books.vacant, withRent = false)
    }
}

@Composable
fun TenantDetailsScreen(books: Books, tenantId: Long, back: () -> Unit, open: (String) -> Unit) {
    val t = books.details(tenantId) ?: return
    SubPage(back) {
        ScreenTitle("Tenant details", t.name)
        DhCard(padding = PaddingValues(horizontal = 18.dp, vertical = 14.dp), spacing = 4.dp) {
            SumRow("Room", books.roomsOf(tenantId).joinToString(", "))
            SumRow("Contact", t.contactName.ifEmpty { "—" })
            SumRow("Phone", t.phone.ifEmpty { "—" })
            if (t.otherPhone.isNotEmpty()) SumRow("Second phone", t.otherPhone)
            SumRow("TIN", t.tin.ifEmpty { "—" })
            SumRow("Reminders", t.channel.title)
        }
        ListCard(
            listOf(
                Triple("Edit tenant", Lucide.Pencil, Routes.editTenant(tenantId)),
                Triple("Change rent", Lucide.SlidersHorizontal, Routes.changeRent(tenantId)),
                Triple("Agreement", Lucide.FileText, Routes.agreement(tenantId)),
                Triple("Statement", Lucide.BookOpen, Routes.statement(tenantId)),
                Triple("Archive tenant", Lucide.Archive, Routes.archive(tenantId)),
            ),
        ) { (title, icon, route) -> ListRow(title, icon = icon, onClick = { open(route) }, chevron = true) }
    }
}

@Composable
fun ArchiveScreen(books: Books, tenantId: Long, save: Save, back: () -> Unit, done: () -> Unit) {
    val t = books.details(tenantId) ?: return
    val state = books.tenant(tenantId)?.state
    val (due, credit) = books.afterEnding(tenantId, books.today)
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    SubPage(
        back,
        bottom = {
            error?.let { Note(it, error = true) }
            PrimaryButton("Archive tenant", { error = null; save({ error = it }, done) { archiveTenant(tenantId) } }, icon = Lucide.Archive)
            PrimaryButton("Cancel", back, style = ButtonStyle.Alt)
        },
    ) {
        ScreenTitle("Archive tenant", t.name)
        DhCard(padding = PaddingValues(horizontal = 18.dp, vertical = 14.dp), spacing = 4.dp) {
            SumRow("Room", books.roomsOf(tenantId).joinToString(", "))
            SumRow("Still owed", "${rwf(due)} RWF")
            SumRow("Paid ahead", "${rwf(credit)} RWF")
        }
        Note(
            "Use this when a tenant has left and everything is settled. " +
                (if (state == LeaseState.Ended) "" else "Their agreement ends today and the room becomes free. ") +
                "Their receipts are kept, and you can bring them back from Agreements.",
        )
    }
}
