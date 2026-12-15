package rw.diamondhouse.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import rw.diamondhouse.domain.Books
import rw.diamondhouse.domain.ImportRow
import rw.diamondhouse.domain.Rooms
import rw.diamondhouse.domain.label
import rw.diamondhouse.ui.ImportSource
import rw.diamondhouse.ui.Save
import rw.diamondhouse.ui.components.ButtonStyle
import rw.diamondhouse.ui.components.ChoiceRow
import rw.diamondhouse.ui.components.DateRow
import rw.diamondhouse.ui.components.DhCard
import rw.diamondhouse.ui.components.Glyph
import rw.diamondhouse.ui.components.ListCard
import rw.diamondhouse.ui.components.ListRow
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
import rw.diamondhouse.ui.components.rwf
import rw.diamondhouse.ui.icons.Lucide
import java.time.LocalDate
import java.time.YearMonth

private fun tenants(n: Int) = if (n == 1) "1 tenant" else "$n tenants"

private const val DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"

/**
 * What still has to be fixed in each row, in row order. Skipped rows need nothing.
 * [taken] maps rooms that are already rented to the tenant who has them.
 */
fun importProblems(rows: List<ImportRow>, taken: Map<String, String>): List<List<String>> {
    val users = rows.filterNot { it.skipped }.flatMap { r -> r.draft.roomCodes.map { Rooms.key(it) to r.number } }.groupBy({ it.first }, { it.second })
    val rented = taken.mapKeys { Rooms.key(it.key) }
    return rows.map { r ->
        if (r.skipped) return@map emptyList()
        val clashes = r.draft.roomCodes.flatMap { code ->
            listOfNotNull(
                users.getValue(Rooms.key(code)).firstOrNull { it != r.number }?.let { "Room $code is also on row $it" },
                rented[Rooms.key(code)]?.let { "Room $code is already rented by $it" },
            )
        }
        // What the file got wrong says more than "Enter the room", so that comes first.
        r.checks.ifEmpty { listOfNotNull(r.draft.problem()) } + clashes
    }
}

@Composable
fun ImportScreen(
    today: LocalDate,
    sample: Boolean,
    read: (ImportSource, onError: (String) -> Unit) -> Unit,
    save: Save,
    back: () -> Unit,
    started: () -> Unit,
) {
    val now = YearMonth.from(today)
    var monthText by rememberSaveable { mutableStateOf(now.toString()) }
    var endText by rememberSaveable { mutableStateOf(LocalDate.of(today.year + 1, 12, 31).toString()) }
    var companyFirst by rememberSaveable { mutableStateOf(true) }
    var emptying by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val month = YearMonth.parse(monthText)
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) read(ImportSource(uri, companyFirst, month.atDay(1), LocalDate.parse(endText))) { error = it }
    }
    SubPage(
        back,
        bottom = {
            error?.let { Note(it, error = true) }
            if (emptying) {
                Note("This removes the made-up tenants, rooms and payments for good.", error = true)
                PrimaryButton("Yes, start empty", { save({ error = it }, started) { importTenants(emptyList(), emptyList(), replaceSample = true) } }, style = ButtonStyle.Danger)
                PrimaryButton("Cancel", { emptying = false }, style = ButtonStyle.Alt)
            } else {
                // Some phones give a Word file the type of an unknown file, so those can be picked too. It is checked when read.
                PrimaryButton("Choose Word file", { error = null; pick.launch(arrayOf(DOCX, "application/octet-stream")) }, icon = Lucide.FileInput)
                if (sample) PrimaryButton("Start with an empty building", { emptying = true; error = null }, style = ButtonStyle.Alt)
            }
        },
    ) {
        ScreenTitle("Import tenants")
        DhCard(padding = PaddingValues(18.dp), spacing = 10.dp) {
            Glyph(Lucide.FileText)
            Text("Your payment list", style = MaterialTheme.typography.headlineSmall)
            Text(
                "A Word file with a table of rooms, names, phone numbers, amounts and pay-on dates. You check everything before it is saved.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        FormCard {
            ChoiceRow(Lucide.CalendarDays, "Rent starts", listOf(now.minusMonths(1), now, now.plusMonths(1)), month, { it.label() }, { monthText = it.toString() })
            RowDivider()
            DateRow(Lucide.CalendarX, "Agreements end", LocalDate.parse(endText)) { endText = it.toString() }
            RowDivider()
            ChoiceRow(Lucide.Building2, "Show tenants by", listOf(true, false), companyFirst, { if (it) "Company" else "Person" }, { companyFirst = it })
        }
        Note("The amounts are used as monthly rent. They are not counted as payments. The end date isn't in the file, so every agreement gets this one until you change it.")
        if (sample) Note("Importing replaces the made-up building, and the app moves to today's real date. Your file and tenants stay on this phone.")
    }
}

@Composable
fun ImportReviewScreen(
    books: Books,
    rows: List<ImportRow>,
    sample: Boolean,
    change: (ImportRow) -> Unit,
    save: Save,
    leave: () -> Unit,
    imported: () -> Unit,
) {
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    // The sample building is about to go, so its rooms can't clash.
    val taken = remember(books, sample) { if (sample) emptyMap() else books.roomRows.filter { it.tenant != null }.associate { it.code to it.tenant!!.name } }
    val problems = remember(rows, taken) { importProblems(rows, taken) }
    val groups = rows.indices.groupBy { if (rows[it].skipped) 2 else if (problems[it].isEmpty()) 1 else 0 }
    val toCheck = groups[0].orEmpty()
    val ready = groups[1].orEmpty()
    val out = groups[2].orEmpty()

    val row = editing?.let { n -> rows.firstOrNull { it.number == n } }
    if (row != null) {
        // Only clashes are shown here: the form itself checks the rest.
        val others = rows.filter { it.number != row.number && !it.skipped }
        val used = others.flatMap { r -> r.draft.roomCodes.map { it to "is also on row ${r.number}" } }.toMap() + taken.mapValues { "is already rented by ${it.value}" }
        // Rooms nobody has: those left out of the list, and the vacant ones already in the app.
        val free = (rows.filter { it.skipped }.flatMap { it.draft.roomCodes } + if (sample) emptyList() else books.vacant)
            .distinctBy(Rooms::key).filter { room -> used.keys.none { Rooms.key(it) == Rooms.key(room) } }
        ImportRowScreen(row, taken, others, RoomChoices(free, used), { editing = null }) { change(it); editing = null }
        return
    }
    // Going back would throw away the rows already checked, so ask once.
    val back: () -> Unit = { if (confirming) confirming = false else if (leaving) leave() else leaving = true }
    BackHandler(onBack = back)
    SubPage(
        back,
        bottom = {
            error?.let { Note(it, error = true) }
            if (leaving && !confirming) Note("Going back again forgets what you checked.", error = true)
            if (confirming) {
                PrimaryButton("Yes, import ${tenants(ready.size)}", {
                    error = null
                    val vacant = rows.filter { it.skipped }.flatMap { it.draft.roomCodes }
                    save({ error = it }, imported) { importTenants(ready.map { rows[it].draft }, vacant, replaceSample = sample) }
                }, icon = Lucide.Check)
                PrimaryButton("Cancel", { confirming = false }, style = ButtonStyle.Alt)
            } else if (toCheck.isNotEmpty()) {
                PrimaryButton("Check ${if (toCheck.size == 1) "1 row" else "${toCheck.size} rows"} first", {
                    leaving = false
                    error = null
                    filter = 0
                    editing = rows[toCheck.first()].number
                }, icon = Lucide.ArrowRight)
            } else PrimaryButton("Import ${tenants(ready.size)}", {
                leaving = false
                if (ready.isEmpty()) error = "There is nobody to import" else { error = null; confirming = true }
            }, icon = Lucide.FileInput)
        },
    ) {
        if (confirming) {
            ScreenTitle("Import ${tenants(ready.size)}?")
            DhCard(padding = PaddingValues(horizontal = 18.dp, vertical = 14.dp), spacing = 4.dp) {
                SumRow("Tenants", ready.size.toString())
                SumRow("Rooms", (rows.flatMap { it.draft.roomCodes }.distinct().size).toString())
                SumRow("Rent each month", "${rwf(ready.sumOf { rows[it].draft.rent ?: 0 })} RWF")
                SumRow("Old debt", "${rwf(ready.sumOf { rows[it].draft.openingDebt })} RWF")
                SumRow("Rent starts", YearMonth.from(rows.first().draft.start).label())
            }
            if (sample) Note("The made-up tenants, rooms and payments are removed for good.", error = true)
            Note("Nobody is marked as paid. Record this month's payments after importing.")
            return@SubPage
        }
        ScreenTitle("Check the list", "${rows.size} rows in the file")
        DhCard(padding = PaddingValues(18.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Text("${ready.size} of ${ready.size + toCheck.size} ready", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                if (toCheck.isEmpty()) Tag("All checked", TagTone.Good) else Tag("${toCheck.size} to check", TagTone.Warn)
            }
            Gauge(ready.size, ready.size + toCheck.size)
        }
        Segmented(listOf("To check", "Ready", "Left out"), filter, { filter = it })
        val shown = groups[filter].orEmpty()
        ListCard(shown, empty = listOf("Nothing left to check", "Nobody is ready yet", "Nobody is left out")[filter]) { i ->
            val r = rows[i]
            ListRow(
                r.draft.name.ifEmpty { "Row ${r.number}" },
                problems[i].firstOrNull()?.let { if (problems[i].size > 1) "$it · and ${problems[i].size - 1} more" else it } ?: listOfNotNull(r.draft.rooms.ifEmpty { null }, r.draft.dueDay?.let { "due ${ordinal(it)}" }).joinToString(" · "),
                listOf(Lucide.CircleAlert, Lucide.Check, Lucide.DoorOpen)[filter],
                onClick = { editing = r.number; leaving = false; error = null }, chevron = filter != 1,
            ) { if (filter == 1) Text(rwf(r.draft.rent ?: 0), style = MaterialTheme.typography.titleSmall) }
        }
        if (filter == 2 && out.isNotEmpty()) Note("These rooms are added as vacant. Tap one to bring it back.")
        Note("The file doesn't say who owes money from before. Tap a tenant to add old debt.")
    }
}

/** One row: what the file said, next to what will be saved. */
@Composable
private fun ImportRowScreen(
    row: ImportRow, taken: Map<String, String>, others: List<ImportRow>, rooms: RoomChoices,
    back: () -> Unit, done: (ImportRow) -> Unit,
) {
    var d by rememberSaveable { mutableStateOf(row.draft) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(onBack = back)
    SubPage(
        back, middle = "Row ${row.number}",
        bottom = {
            error?.let { Note(it, error = true) }
            PrimaryButton("This is correct", {
                val tidy = d.copy(rooms = Rooms.split(d.rooms).joinToString(", "))
                val checked = row.copy(draft = tidy, checks = emptyList(), skipped = false)
                error = importProblems(others + checked, taken).last().firstOrNull()
                if (error == null) done(checked)
            }, icon = Lucide.Check)
            if (!row.skipped) PrimaryButton("Leave out", { done(row.copy(draft = d.copy(newRoom = ""), skipped = true)) }, style = ButtonStyle.Alt)
        },
    ) {
        ScreenTitle(d.name.ifEmpty { "Check entry" })
        if (row.checks.isNotEmpty()) DhCard(Modifier.fillMaxWidth(), padding = PaddingValues(18.dp), spacing = 8.dp) {
            row.checks.forEach { Row { Tag(it, TagTone.Warn, Lucide.CircleAlert) } }
        }
        SectionLabel("In the file")
        DhCard(padding = PaddingValues(horizontal = 18.dp, vertical = 12.dp), spacing = 0.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) { row.source.forEach { (title, value) -> SumRow(title, value) } }
        }
        TenantFields(d, { d = it; error = null }, rooms, withRent = true)
    }
}
