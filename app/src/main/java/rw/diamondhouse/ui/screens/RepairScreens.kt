package rw.diamondhouse.ui.screens

import rw.diamondhouse.ui.components.FormSheet
import rw.diamondhouse.ui.components.LocalToast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import rw.diamondhouse.data.db.Priority
import rw.diamondhouse.data.db.RepairEntity
import rw.diamondhouse.data.db.RepairStatus
import rw.diamondhouse.domain.Books
import rw.diamondhouse.domain.Rooms
import rw.diamondhouse.ui.Routes
import rw.diamondhouse.ui.Save
import rw.diamondhouse.ui.components.AmountRow
import rw.diamondhouse.ui.components.ButtonStyle
import rw.diamondhouse.ui.components.ChoiceRow
import rw.diamondhouse.ui.components.CircleButton
import rw.diamondhouse.ui.components.DhCard
import rw.diamondhouse.ui.components.ListCard
import rw.diamondhouse.ui.components.ListRow
import rw.diamondhouse.ui.components.LongTextRow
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

private val RepairStatus.label get() = when (this) {
    RepairStatus.Open -> "Open"
    RepairStatus.InProgress -> "In progress"
    RepairStatus.Complete -> "Complete"
}

private enum class RepairSort(val label: String, val order: Comparator<RepairEntity>?) {
    /** The order [Books.repairs] is already in. */
    Urgent("Most urgent", null),
    Newest("Newest first", compareByDescending<RepairEntity> { it.reportedOn }.thenByDescending { it.id }),
    Oldest("Oldest first", compareBy<RepairEntity> { it.reportedOn }.thenBy { it.id }),
    Location("Location", compareBy<RepairEntity, String>(Rooms.order) { it.area }.thenByDescending { it.reportedOn }),
}

@Composable
fun RepairsScreen(books: Books, save: Save, back: () -> Unit, open: (String) -> Unit) {
    var adding by rememberSaveable { mutableStateOf(false) }
    if (adding) RepairSheet(books, 0, "", save) { adding = false }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var sort by rememberSaveable { mutableStateOf(RepairSort.Urgent) }
    val found = books.repairs.filter { filter == 0 || (filter == 2) == (it.status == RepairStatus.Complete) }
    val shown = sort.order?.let { found.sortedWith(it) } ?: found
    SubPage(
        back, action = { CircleButton(Lucide.Plus, "New repair", { adding = true }) },
        bottom = { PrimaryButton("Report a repair", { adding = true }, icon = Lucide.Plus) },
    ) {
        ScreenTitle("Maintenance")
        Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            Stat(Lucide.Wrench, books.openRepairs.toString(), "Open repairs", Modifier.weight(1f)) { filter = 1 }
            Stat(Lucide.CircleCheck, (books.repairs.size - books.openRepairs).toString(), "Completed", Modifier.weight(1f)) { filter = 2 }
        }
        Segmented(listOf("All", "Open", "Complete"), filter, { filter = it })
        CountAndSort(shown.size, "repair", RepairSort.entries, sort, { it.label }, { sort = it })
        ListCard(shown, empty = if (books.repairs.isEmpty()) "No repairs yet" else "No repairs here") { r ->
            val urgent = r.priority != Priority.Normal && r.status != RepairStatus.Complete
            ListRow(r.title, if (urgent) "${r.area} · ${r.priority}" else r.area, Lucide.Wrench, onClick = { open(Routes.repair(r.id)) }) {
                Text(r.status.label, style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

@Composable
fun RepairScreen(books: Books, id: Long, save: Save, back: () -> Unit, open: (String) -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    if (editing) RepairSheet(books, id, "", save) { editing = false }
    val r = books.repair(id) ?: return
    val cost = books.costOf(id)
    var typed by rememberSaveable { mutableStateOf<Long?>(null) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val done = r.status == RepairStatus.Complete
    val toast = LocalToast.current
    SubPage(
        back, action = { CircleButton(Lucide.Pencil, "Edit repair", { editing = true }) },
        bottom = {
            error?.let { Note(it, error = true) }
            if (done) PrimaryButton("Open it again", { save({ error = it }, { toast("Repair opened again") }) { reopenRepair(id) } }, icon = Lucide.Undo2, style = ButtonStyle.Alt)
            else {
                PrimaryButton("Mark complete", { error = null; save({ error = it }, { typed = null; toast("Repair complete") }) { completeRepair(id, typed ?: 0) } }, icon = Lucide.Check)
                if (r.status == RepairStatus.Open) PrimaryButton("Start repair", { save({ error = it }, { toast("Repair started") }) { startRepair(id) } }, icon = Lucide.Wrench, style = ButtonStyle.Alt)
            }
        },
    ) {
        ScreenTitle("Repair details")
        DhCard(Modifier.fillMaxWidth(), padding = PaddingValues(18.dp), spacing = 8.dp) {
            Row { Tag(r.status.label, if (done) TagTone.Good else TagTone.Warn) }
            Text(r.title, style = MaterialTheme.typography.headlineSmall)
            if (r.detail.isNotEmpty()) Text(r.detail, style = MaterialTheme.typography.bodyLarge)
            RowDivider()
            SumRow("Priority", r.priority.name)
            SumRow("Location", r.area)
            SumRow("Reported", dateText(r.reportedOn))
            r.completedOn?.let { SumRow("Completed", dateText(it)) }
        }
        when {
            cost != null -> ListCard(listOf(cost)) { e ->
                ListRow("Cost", "${rwf(e.amount)} RWF", Lucide.Wallet, onClick = { open(Routes.expense(e.id)) }, chevron = true)
            }
            !done -> {
                FormCard { AmountRow(Lucide.Banknote, "Final cost", typed) { typed = it; error = null } }
                Note("Optional. Marking it complete adds the cost to your expenses.")
            }
        }
    }
}

/** Reports a repair, or changes what one says when [id] is above 0. Slides up over the page. */
@Composable
fun RepairSheet(books: Books, id: Long, room: String, save: Save, close: () -> Unit) {
    val old = books.repair(id)
    if (id > 0 && old == null) return
    var title by rememberSaveable { mutableStateOf(old?.title.orEmpty()) }
    var area by rememberSaveable { mutableStateOf(old?.area ?: room.ifEmpty { SHARED_AREAS }) }
    var priority by rememberSaveable { mutableStateOf(old?.priority ?: Priority.Normal) }
    var detail by rememberSaveable { mutableStateOf(old?.detail.orEmpty()) }
    val toast = LocalToast.current
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    FormSheet(if (old == null) "Report a repair" else "Edit repair", close) { done ->
        FormCard {
            TextRow(Lucide.Wrench, "Issue", title, { title = it.take(80); error = null }, "What needs fixing?")
            RowDivider()
            ChoiceRow(Lucide.DoorOpen, "Location", areas(books, area), area, { it }) { area = it }
            RowDivider()
            ChoiceRow(Lucide.Flag, "Priority", Priority.entries, priority, { it.name }) { priority = it }
            RowDivider()
            LongTextRow("Details", detail, { detail = it.take(1000) }, "Describe the problem")
        }
        error?.let { Note(it, error = true) }
        PrimaryButton("Save repair", {
            error = null
            save({ error = it }, { toast(if (old == null) "Repair reported" else "Repair saved"); done() }) { saveRepair(id.coerceAtLeast(0), title, area, priority, detail) }
        }, icon = Lucide.Check)
    }
}
