package rw.diamondhouse.ui.screens

import rw.diamondhouse.ui.components.SlideToConfirm
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.MutableState
import rw.diamondhouse.ui.components.FormSheet
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import rw.diamondhouse.data.db.RentChangeEntity
import rw.diamondhouse.data.db.RentChangeKind
import rw.diamondhouse.domain.Books
import rw.diamondhouse.domain.LeaseState
import rw.diamondhouse.domain.TenantRow
import rw.diamondhouse.domain.label
import rw.diamondhouse.domain.toDomain
import rw.diamondhouse.ui.Routes
import rw.diamondhouse.ui.Save
import rw.diamondhouse.ui.components.AmountRow
import rw.diamondhouse.ui.components.ButtonStyle
import rw.diamondhouse.ui.components.ChoiceRow
import rw.diamondhouse.ui.components.DateRow
import rw.diamondhouse.ui.components.DhCard
import rw.diamondhouse.ui.components.ListCard
import rw.diamondhouse.ui.components.ListRow
import rw.diamondhouse.ui.components.Money
import rw.diamondhouse.ui.components.Note
import rw.diamondhouse.ui.components.PrimaryButton
import rw.diamondhouse.ui.components.RowDivider
import rw.diamondhouse.ui.components.ScreenTitle
import rw.diamondhouse.ui.components.SectionLabel
import rw.diamondhouse.ui.components.Segmented
import rw.diamondhouse.ui.components.SubPage
import rw.diamondhouse.ui.components.SumRow
import rw.diamondhouse.ui.components.Tag
import rw.diamondhouse.ui.components.TagTone
import rw.diamondhouse.ui.components.TextRow
import rw.diamondhouse.ui.components.dateText
import rw.diamondhouse.ui.components.rwf
import rw.diamondhouse.ui.icons.Lucide
import java.time.LocalDate
import java.time.YearMonth

private val LeaseState.title get() = when (this) {
    LeaseState.NotStarted -> "Not started"
    LeaseState.Active -> "Active"
    LeaseState.Paused -> "Paused"
    LeaseState.EndsSoon -> "Ends soon"
    LeaseState.Expired -> "Expired"
    LeaseState.Ended -> "Ended"
}
private val LeaseState.tone get() = when (this) {
    LeaseState.Active -> TagTone.Good
    LeaseState.NotStarted -> TagTone.Neutral
    else -> TagTone.Warn
}

/** Where an agreement stands. Once an end is set, it says when, so it is clear that ending it worked. */
@Composable
fun LeaseTag(books: Books, t: TenantRow) {
    val endedOn = books.agreement(t.id)?.endedOn
    if (endedOn == null || t.state == LeaseState.Ended) Tag(t.state.title, t.state.tone)
    else Tag(if (endedOn == books.today) "Ends today" else "Ends on ${dateText(endedOn).substringBeforeLast(' ')}", TagTone.Warn)
}

enum class AgreementSort(val label: String) { End("Ending first"), Name("Name A–Z"), Room("Room") }

@Composable
fun AgreementsScreen(books: Books, archived: Boolean, save: Save, back: () -> Unit, open: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(if (archived) 3 else 0) }
    var sort by rememberSaveable { mutableStateOf(AgreementSort.End) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val shown = remember(books, query, filter, sort) {
        val order: Comparator<TenantRow> = when (sort) {
            AgreementSort.End -> compareBy<TenantRow> { books.agreement(it.id)?.lastDay }.thenBy { it.name.lowercase() }
            AgreementSort.Name -> TenantSort.Name.order
            AgreementSort.Room -> TenantSort.Room.order
        }
        books.tenants.filter { t ->
            t.matches(query) && when (filter) {
                // Somebody who is leaving has nothing to renew.
                1 -> (t.state == LeaseState.EndsSoon && books.agreement(t.id)?.endedOn == null) || t.state == LeaseState.Expired
                2 -> books.agreement(t.id)?.endedOn != null
                else -> true
            }
        }.sortedWith(order)
    }
    SubPage(back) {
        ScreenTitle("Agreements")
        SearchField(query, { query = it }, "Search by tenant or room")
        Segmented(listOf("All", "To renew", "Ended", "Archived"), filter, { filter = it; error = null })
        if (filter == 3) {
            error?.let { Note(it, error = true) }
            ListCard(books.archived.filter { it.name.contains(query.trim(), true) }, empty = "No archived tenants") { t ->
                ListRow(t.name, "Tap to bring back", Lucide.ArchiveRestore, onClick = { save({ error = it }, {}) { restoreTenant(t.id) } })
            }
        } else {
            CountAndSort(shown.size, "agreement", AgreementSort.entries, sort, { it.label }, { sort = it })
            ListCard(shown, empty = if (filter == 1) "Nothing to renew" else "No agreements") { t ->
                val end = books.agreement(t.id)?.lastDay?.let(::dateText).orEmpty()
                ListRow(t.name, "${t.room} · ${if (t.state == LeaseState.Ended || t.state == LeaseState.Expired) "ended" else "ends"} $end", Lucide.FileText, onClick = { open(Routes.agreement(t.id)) }) {
                    LeaseTag(books, t)
                }
            }
        }
    }
}

private fun RentChangeEntity.title(): String = when (kind) {
    RentChangeKind.NewRent -> "Rent ${rwf(amount)}"
    RentChangeKind.Discount -> "${rwf(amount)} off"
    RentChangeKind.Waive -> "No rent"
    RentChangeKind.Pause -> "Rent paused"
    RentChangeKind.Resume -> "Rent started again"
}

@Composable
fun AgreementScreen(books: Books, tenantId: Long, save: Save, back: () -> Unit, open: (String) -> Unit) {
    val t = books.tenant(tenantId) ?: return
    books.agreement(tenantId) ?: return
    val error = rememberSaveable { mutableStateOf<String?>(null) }
    SubPage(back, bottom = { AgreementButtons(books, tenantId, save, open, error) }) {
        ScreenTitle("Agreement", t.name)
        AgreementDetails(books, tenantId, save, open, error)
    }
}

/** The agreement, sliding up over the tenant page. */
@Composable
fun AgreementSheet(books: Books, tenantId: Long, save: Save, close: () -> Unit, open: (String) -> Unit) {
    val error = rememberSaveable { mutableStateOf<String?>(null) }
    val leave: (String) -> Unit = { close(); open(it) }
    FormSheet("Agreement", close) {
        AgreementDetails(books, tenantId, save, leave, error)
        AgreementButtons(books, tenantId, save, leave, error)
    }
}

@Composable
private fun AgreementButtons(books: Books, tenantId: Long, save: Save, open: (String) -> Unit, error: MutableState<String?>) {
    val t = books.tenant(tenantId) ?: return
    val a = books.agreement(tenantId) ?: return
    val gone = t.state == LeaseState.Ended
    val owes = t.balance > 0
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        error.value?.let { Note(it, error = true) }
        if (gone && owes) PrimaryButton("Record payment", { open(Routes.pay(tenantId)) }, icon = Lucide.Plus)
        if (gone && !owes && t.credit == 0L) PrimaryButton("Archive tenant", { open(Routes.archive(tenantId)) }, icon = Lucide.Archive)
        PrimaryButton("Renew agreement", { open(Routes.renew(tenantId)) }, icon = Lucide.CalendarDays, style = if (gone) ButtonStyle.Alt else ButtonStyle.Primary)
        if (a.endedOn != null && !gone) PrimaryButton("Undo ending", { error.value = null; save({ error.value = it }, {}) { undoEnding(tenantId) } }, icon = Lucide.Undo2, style = ButtonStyle.Alt)
    }
}

@Composable
private fun ColumnScope.AgreementDetails(books: Books, tenantId: Long, save: Save, open: (String) -> Unit, errorState: MutableState<String?>) {
    val t = books.tenant(tenantId) ?: return
    val a = books.agreement(tenantId) ?: return
    val changes = books.rentChanges(tenantId)
    var removing by rememberSaveable { mutableStateOf<Long?>(null) }
    var error by errorState
    val gone = t.state == LeaseState.Ended
    val owes = t.balance > 0
    val undo: () -> Unit = { error = null; save({ error = it }, {}) { undoEnding(tenantId) } }
    run {
        DhCard(padding = PaddingValues(18.dp), spacing = 8.dp) {
            Row { LeaseTag(books, t) }
            Column {
                Money(t.monthlyRent)
                Text("Monthly rent · ${t.room}", style = MaterialTheme.typography.bodyMedium)
            }
            RowDivider()
            SumRow("Starts", dateText(a.start))
            SumRow(if (a.endedOn != null) "Last day" else "Ends", dateText(a.lastDay))
            SumRow("Rent due", "${ordinal(a.dueDay)} of the month")
            if (a.endedOn != null) {
                SumRow("Balance due", "${rwf(t.balance.coerceAtLeast(0))} RWF")
                if (t.credit > 0) SumRow("Paid ahead", "${rwf(t.credit)} RWF")
            }
        }
        if (a.endedOn != null) Note(
            when {
                !gone -> "The room becomes vacant the day after the last day. You can undo this if it was a mistake."
                owes -> "The room is vacant. ${t.name} stays in the Due list until this is paid."
                t.credit > 0 -> "The room is vacant. ${rwf(t.credit)} RWF was paid ahead and should be given back."
                else -> "The room is vacant and everything is settled. Archive the tenant to take them off your list. Receipts are kept."
            },
        )
        if (t.state == LeaseState.Expired) Note("This agreement has passed its end date, so no new rent is being added. Renew it or end it.", error = true)
        val actions = listOfNotNull(
            Triple("Change or pause rent", Lucide.SlidersHorizontal, Routes.changeRent(tenantId)).takeIf { t.state != LeaseState.Ended },
            Triple("End agreement", Lucide.CalendarX, Routes.endAgreement(tenantId)).takeIf { a.endedOn == null },
        )
        if (gone) ListCard(listOf("Undo ending")) { ListRow(it, "Ended by mistake", Lucide.Undo2, onClick = undo) }
        if (actions.isNotEmpty()) ListCard(actions) { (title, icon, route) -> ListRow(title, icon = icon, onClick = { open(route) }, chevron = true) }

        if (changes.isNotEmpty()) {
            SectionLabel("Rent changes")
            ListCard(changes) { c ->
                val locked = books.lastClosed?.let { it >= c.month } ?: false
                Column {
                    ListRow(
                        c.title(), "${c.month.label()} · ${c.reason}", if (locked) Lucide.Lock else Lucide.SlidersHorizontal,
                        onClick = if (locked) null else ({ removing = if (removing == c.id) null else c.id; error = null }),
                    )
                    if (removing == c.id) PrimaryButton(
                        "Remove this change", { removing = null; save({ error = it }, {}) { removeRentChange(c.id) } },
                        Modifier.padding(bottom = 12.dp), icon = Lucide.Undo2, style = ButtonStyle.Danger,
                    )
                }
            }
            Note("Tap a change to remove it. Changes in a closed month are locked.")
        }
    }
}

private enum class Change(val title: String, val kind: RentChangeKind, val from: Boolean, val needsAmount: Boolean) {
    NewRent("New monthly rent", RentChangeKind.NewRent, true, true),
    Discount("Discount for one month", RentChangeKind.Discount, false, true),
    Waive("No rent for one month", RentChangeKind.Waive, false, false),
    Pause("Pause rent", RentChangeKind.Pause, true, false),
    Resume("Start rent again", RentChangeKind.Resume, true, false),
}

@Composable
fun ChangeRentScreen(books: Books, tenantId: Long, save: Save, back: () -> Unit) {
    val t = books.tenant(tenantId) ?: return
    val first = books.firstMonth(tenantId) ?: return
    val last = books.lastMonth(tenantId) ?: return
    // Closed months can't change, and planning more than half a year ahead is rarely needed.
    val months = remember(books) {
        val from = maxOf(first, books.lastClosed?.plusMonths(1) ?: first)
        generateSequence(from) { it.plusMonths(1) }.takeWhile { it <= minOf(last, maxOf(books.current.month, first).plusMonths(6)) }.toList()
    }
    if (months.isEmpty()) {
        SubPage(back) {
            ScreenTitle("Change rent", t.name)
            Note("This agreement has no open months left. Renew it first.")
        }
        return
    }
    var what by rememberSaveable { mutableStateOf(Change.NewRent) }
    var monthText by rememberSaveable { mutableStateOf((books.current.month.takeIf { it in months } ?: months.first()).toString()) }
    var amount by rememberSaveable { mutableStateOf<Long?>(null) }
    var reason by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val month = YearMonth.parse(monthText)
    val change = RentChangeEntity(0, tenantId, month, what.kind, if (what.needsAmount) amount ?: 0 else 0, reason)
    val ready = !what.needsAmount || (amount ?: 0) > 0
    SubPage(
        back,
        bottom = {
            error?.let { Note(it, error = true) }
            PrimaryButton("Save change", {
                error = null
                save({ error = it }, back) { changeRent(tenantId, month, what.kind, amount ?: 0, reason) }
            }, icon = Lucide.Check)
        },
    ) {
        ScreenTitle("Change rent", "${t.name} · ${t.room}")
        FormCard {
            ChoiceRow(Lucide.SlidersHorizontal, "Change", Change.entries, what, { it.title }, { what = it; error = null })
            RowDivider()
            ChoiceRow(Lucide.CalendarDays, if (what.from) "From" else "Month", months, month, { it.label() }, { monthText = it.toString(); error = null })
            if (what.needsAmount) {
                RowDivider()
                AmountRow(Lucide.Banknote, if (what == Change.NewRent) "New rent" else "Discount", amount) { amount = it; error = null }
            }
            RowDivider()
            TextRow(Lucide.Pencil, "Reason", reason, { reason = it.take(80); error = null }, "Required")
        }
        DhCard(padding = PaddingValues(horizontal = 18.dp, vertical = 14.dp), spacing = 8.dp) {
            SumRow("Rent in ${month.label()}", "${rwf(books.rentAt(tenantId, month))} RWF")
            SumRow("Balance due now", "${rwf(t.balance.coerceAtLeast(0))} RWF")
            RowDivider()
            SumRow("After this change", if (ready) "${rwf(books.dueAfterChange(change.toDomain()))} RWF" else "—", big = true)
        }
        Note(if (what.from) "This carries on in the months after. Payments are kept, and any extra money becomes credit." else "Only this month changes. Payments are kept, and any extra money becomes credit.")
    }
}

@Composable
fun RenewScreen(books: Books, tenantId: Long, save: Save, back: () -> Unit) {
    val t = books.tenant(tenantId) ?: return
    val a = books.agreement(tenantId) ?: return
    val next = YearMonth.from(a.lastDay).plusMonths(1)
    // If it ran out some months ago, the manager says which month rent starts again.
    val choices = remember(books) {
        val from = maxOf(next, books.lastClosed?.plusMonths(1) ?: next)
        generateSequence(from) { it.plusMonths(1) }.takeWhile { it <= maxOf(from, books.current.month) }.toList()
    }
    var endText by rememberSaveable { mutableStateOf(maxOf(a.lastDay.plusYears(1), books.today.withDayOfYear(1).plusYears(1).minusDays(1)).toString()) }
    var fromText by rememberSaveable { mutableStateOf((if (t.state == LeaseState.Ended) choices.last() else choices.first()).toString()) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val from = YearMonth.parse(fromText)
    SubPage(
        back,
        bottom = {
            error?.let { Note(it, error = true) }
            PrimaryButton("Renew agreement", {
                error = null
                save({ error = it }, back) { renew(tenantId, LocalDate.parse(endText), from) }
            }, icon = Lucide.CalendarCheck)
        },
    ) {
        ScreenTitle("Renew agreement", t.name)
        DhCard(padding = PaddingValues(horizontal = 18.dp, vertical = 14.dp), spacing = 4.dp) {
            SumRow("Current end date", dateText(a.lastDay))
            SumRow("Monthly rent", "${rwf(t.monthlyRent)} RWF")
        }
        FormCard {
            DateRow(Lucide.CalendarDays, "New end date", LocalDate.parse(endText)) { endText = it.toString(); error = null }
            if (choices.size > 1 || from > next) {
                RowDivider()
                ChoiceRow(Lucide.Banknote, "Rent from", choices, from, { it.label() }, { fromText = it.toString(); error = null })
            }
        }
        Note(
            if (choices.size > 1) "This agreement ended some time ago. No rent is charged for the months before \"Rent from\"."
            else "The rent stays the same. To change it, use Change rent after renewing.",
        )
    }
}

@Composable
fun EndAgreementScreen(books: Books, tenantId: Long, save: Save, back: () -> Unit, ended: () -> Unit) {
    val t = books.tenant(tenantId) ?: return
    val a = books.agreement(tenantId) ?: return
    var dayText by rememberSaveable { mutableStateOf(minOf(books.today, a.end).toString()) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val day = LocalDate.parse(dayText)
    val (due, credit) = books.afterEnding(tenantId, day)
    SubPage(
        back, focus = confirming,
        bottom = {
            error?.let { Note(it, error = true) }
            if (confirming) {
                Note("End the agreement with ${t.name} on ${dateText(day)}?", error = true)
                SlideToConfirm(
                    "Slide to end it", { error = null; confirming = false; save({ error = it }, ended) { endAgreement(tenantId, day) } },
                    icon = Lucide.CalendarX, danger = true,
                )
                PrimaryButton("Cancel", { confirming = false }, style = ButtonStyle.Alt)
            } else {
                PrimaryButton("End agreement", { error = null; confirming = true }, icon = Lucide.CalendarX, style = ButtonStyle.Danger)
                PrimaryButton("Cancel", back, style = ButtonStyle.Alt)
            }
        },
    ) {
        ScreenTitle("End agreement", "${t.name} · ${t.room}")
        FormCard { DateRow(Lucide.CalendarDays, "Last day", day) { dayText = it.toString(); error = null; confirming = false } }
        DhCard(padding = PaddingValues(horizontal = 18.dp, vertical = 14.dp), spacing = 4.dp) {
            SumRow("Was ending", dateText(a.lastDay))
            SumRow("Balance due", "${rwf(due)} RWF")
            SumRow("Paid ahead", "${rwf(credit)} RWF")
        }
        Note("${YearMonth.from(day).label()} is still charged in full. No rent is added after it, and the room is free from the next day. What is owed and all receipts are kept.")
    }
}

/** Shown once, right after ending: what happened, and what is left to settle. */
@Composable
fun AgreementEndedScreen(books: Books, tenantId: Long, back: () -> Unit, open: (String) -> Unit) {
    val t = books.tenant(tenantId) ?: return
    val a = books.agreement(tenantId) ?: return
    val (due, credit) = books.afterEnding(tenantId, a.lastDay)
    SubPage(
        back,
        bottom = {
            if (due > 0) PrimaryButton("Record payment", { open(Routes.pay(tenantId)) }, icon = Lucide.Plus)
            PrimaryButton("Done", back, style = if (due > 0) ButtonStyle.Alt else ButtonStyle.Primary)
        },
    ) {
        ScreenTitle("Agreement ended", "${t.name} · ${t.room}")
        DhCard(padding = PaddingValues(18.dp), spacing = 8.dp) {
            Row { LeaseTag(books, t) }
            SumRow("Last day", dateText(a.lastDay))
            SumRow("Room ${t.room}", if (a.lastDay < books.today) "Vacant now" else "Vacant from ${dateText(a.lastDay.plusDays(1))}")
            RowDivider()
            SumRow("Balance due", "${rwf(due)} RWF", big = true)
            if (credit > 0) SumRow("Give back", "${rwf(credit)} RWF", big = true)
        }
        Note(
            when {
                due > 0 -> "${t.name} stays in the Due list until this is paid. You can still send reminders."
                credit > 0 -> "This was paid ahead for months after the last day."
                else -> "Everything is settled."
            },
        )
    }
}
