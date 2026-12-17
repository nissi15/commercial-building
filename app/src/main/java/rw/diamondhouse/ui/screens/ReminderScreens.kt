package rw.diamondhouse.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import rw.diamondhouse.ui.components.FormSheet
import rw.diamondhouse.ui.components.LocalToast
import rw.diamondhouse.ui.components.CrossfadeIcon
import rw.diamondhouse.ui.components.pulse
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import rw.diamondhouse.data.db.Channel
import rw.diamondhouse.domain.Books
import rw.diamondhouse.domain.Reminder
import rw.diamondhouse.domain.TenantRow
import rw.diamondhouse.ui.components.ButtonStyle
import rw.diamondhouse.ui.components.DhCard
import rw.diamondhouse.ui.components.ListCard
import rw.diamondhouse.ui.components.ListRow
import rw.diamondhouse.ui.components.Note
import rw.diamondhouse.ui.components.FocusDialog
import rw.diamondhouse.ui.components.PillButton
import rw.diamondhouse.ui.components.PrimaryButton
import rw.diamondhouse.ui.components.RowDivider
import rw.diamondhouse.ui.components.ScreenTitle
import rw.diamondhouse.ui.components.SectionLabel
import rw.diamondhouse.ui.components.Segmented
import rw.diamondhouse.ui.components.SubPage
import rw.diamondhouse.ui.components.SumRow
import rw.diamondhouse.ui.components.pressable
import rw.diamondhouse.ui.components.rwf
import rw.diamondhouse.ui.icons.Lucide
import rw.diamondhouse.ui.openMessage
import rw.diamondhouse.ui.theme.Dh


/** The apps to open for one tenant. */
private val Channel.ways get() = if (this == Channel.Both) listOf(Channel.WhatsApp, Channel.Sms) else listOf(this)

/** Shows each blank as [t]'s real details on grey, so the manager reads a message and not codes like {name}. */
private class FilledBlanks(private val t: TenantRow?) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val blanks = Reminder.blanks(text.text)
        // For each blank: where it was, and where its words are now.
        val shown = mutableListOf<IntRange>()
        val out = buildAnnotatedString {
            var from = 0
            blanks.forEach { b ->
                append(text.text.substring(from, b.first))
                val field = text.text.substring(b)
                val words = t?.let { Reminder.value(field, it) }?.ifEmpty { null } ?: Reminder.FIELDS.first { it.first == field }.second
                val start = length
                withStyle(SpanStyle(background = Dh.Alt, fontWeight = FontWeight(640))) { append(words) }
                shown += start until length
                from = b.last + 1
            }
            append(text.text.substring(from))
        }
        return TransformedText(out, object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = move(offset, blanks, shown)
            override fun transformedToOriginal(offset: Int) = move(offset, shown, blanks)
        })
    }

    /** Moves a cursor position from one text to the other. Inside a blank it goes to the end of it. */
    private fun move(offset: Int, from: List<IntRange>, to: List<IntRange>): Int {
        var shift = 0
        from.forEachIndexed { i, r ->
            if (offset <= r.first) return offset + shift
            if (offset <= r.last + 1) return to[i].last + 1
            shift = to[i].last - r.last
        }
        return offset + shift
    }
}

/**
 * Reminders for several tenants: choose them on this page, then write and send in a panel
 * that slides up over it. The manager presses send in WhatsApp or SMS, so this app never
 * claims a message was sent.
 */
@Composable
fun RemindersScreen(books: Books, tenantId: Long?, savedTemplate: String, saveTemplate: (String) -> Unit, leave: () -> Unit) {
    var ids by rememberSaveable { mutableStateOf(tenantId?.let { listOf(it) } ?: emptyList()) }
    var writing by rememberSaveable { mutableStateOf(tenantId != null) }
    ChooseStep(books, ids, { ids = it }, { it.channel }, leave) { writing = true }
    if (writing) ReminderSheet(books, ids, savedTemplate, saveTemplate) { writing = false; if (tenantId != null) leave() }
}

/**
 * One panel for the whole reminder: write the message once, then go through the tenants one by one,
 * opening each message in WhatsApp or SMS. Closes with a short message saying how many were opened.
 */
@Composable
fun ReminderSheet(books: Books, ids: List<Long>, savedTemplate: String, saveTemplate: (String) -> Unit, close: () -> Unit) {
    val context = LocalContext.current
    val toast = LocalToast.current
    val chosen = remember(books, ids) { ids.mapNotNull { books.tenant(it) } }
    var template by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(savedTemplate, TextRange(savedTemplate.length)))
    }
    // -1 while writing, then the tenant being sent to.
    var at by rememberSaveable { mutableIntStateOf(-1) }
    var switched by rememberSaveable { mutableStateOf(emptyMap<Long, Channel>()) }
    var opened by rememberSaveable { mutableStateOf(emptyList<Pair<Long, Channel>>()) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    fun channel(t: TenantRow) = switched[t.id] ?: t.channel
    if (chosen.isEmpty()) { close(); return }

    FormSheet(if (at < 0) "Reminder" else if (chosen.size == 1) chosen[0].name else "${at + 1} of ${chosen.size}", close) { done ->
        if (at < 0) {
            Text(
                if (chosen.size == 1) "To ${chosen[0].name} · Room ${chosen[0].room}" else "To ${chosen.size} tenants, each with their own details",
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 4.dp),
            )
            DhCard(padding = PaddingValues(18.dp)) {
                BasicTextField(
                    template,
                    { typed ->
                        template = if (typed.text == template.text) typed else {
                            val (text, cursor) = Reminder.edit(template.text, typed.text, typed.selection.end)
                            if (text == typed.text) typed else TextFieldValue(text, TextRange(cursor))
                        }
                        error = null
                    },
                    Modifier.fillMaxWidth().heightIn(min = 72.dp).semantics { contentDescription = "Reminder text" },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 26.sp),
                    visualTransformation = remember(chosen.firstOrNull()) { FilledBlanks(chosen.firstOrNull()) },
                )
                RowDivider()
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Reminder.FIELDS.forEach { (f, label) ->
                        PillButton(label, {
                            val start = template.selection.min
                            template = TextFieldValue(template.text.replaceRange(start, template.selection.max, f), TextRange(start + f.length))
                        }, icon = Lucide.Plus)
                    }
                }
            }
            error?.let { Note(it, error = true) }
            PrimaryButton(if (chosen.size == 1) "Next" else "Start sending", {
                if (template.text.isBlank()) error = "Write a message first"
                else { error = null; saveTemplate(template.text); opened = emptyList(); at = 0 }
            }, icon = Lucide.ArrowRight)
        } else chosen.getOrNull(at)?.let { t ->
            val via = channel(t)
            val message = Reminder.fill(template.text, t)
            val last = at + 1 >= chosen.size
            val next: () -> Unit = {
                error = null
                if (!last) at++ else {
                    val count = opened.distinctBy { it.first }.size
                    toast(if (chosen.size == 1) (if (count == 1) "Reminder opened" else "Reminder skipped") else "$count of ${chosen.size} reminders opened")
                    done()
                }
            }
            val openIn: (Channel) -> Unit = { way ->
                if (context.openMessage(way, t.phone, message)) {
                    error = null
                    if (t.id to way !in opened) opened = opened + (t.id to way)
                } else error = if (way == Channel.Sms) "No SMS app found on this phone." else "WhatsApp isn't installed. Try SMS."
            }
            val (sent, waiting) = via.ways.partition { t.id to it in opened }
            DhCard(padding = PaddingValues(18.dp), spacing = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Room ${t.room}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text("${rwf(t.balance.coerceAtLeast(0))} RWF", style = MaterialTheme.typography.titleSmall)
                }
                Segmented(Channel.entries.map { it.title }, via.ordinal, { switched = switched + (t.id to Channel.entries[it]); error = null })
                Text(
                    message,
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Dh.Canvas).padding(16.dp),
                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp),
                )
            }
            if (Reminder.internationalNumber(t.phone) == null) Note("No phone number is saved for ${t.name}. You'll choose who to send it to.")
            error?.let { Note(it, error = true) }
            val onward = if (last) "Finish" else "Next tenant"
            waiting.forEach { PrimaryButton("Open ${it.title}", { openIn(it) }, icon = Lucide.MessageSquare) }
            if (waiting.isEmpty()) PrimaryButton(onward, next, icon = Lucide.ArrowRight)
            sent.forEach { PrimaryButton("Open ${it.title} again", { openIn(it) }, style = ButtonStyle.Alt) }
            if (waiting.isNotEmpty()) PrimaryButton(if (sent.isEmpty()) (if (last) "Skip" else "Skip tenant") else onward, next, style = ButtonStyle.Alt)
        }
    }
}

@Composable
private fun ChooseStep(
    books: Books,
    ids: List<Long>,
    setIds: (List<Long>) -> Unit,
    channel: (TenantRow) -> Channel,
    back: () -> Unit,
    next: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var sort by rememberSaveable { mutableStateOf(TenantSort.Balance) }
    var tried by rememberSaveable { mutableStateOf(false) }
    val shown = remember(books, query, filter, sort) {
        books.tenants.filter { (filter == 1 || it.balance > 0) && it.matches(query) }.sortedWith(sort.order)
    }
    SubPage(
        back,
        bottom = {
            if (tried && ids.isEmpty()) Note("Choose at least one tenant", error = true)
            SumRow("Combined balance", "${rwf(books.tenants.filter { it.id in ids }.sumOf { it.balance.coerceAtLeast(0) })} RWF")
            PrimaryButton("Prepare messages", { if (ids.isEmpty()) tried = true else next() }, icon = Lucide.ArrowRight)
        },
    ) {
        ScreenTitle("Reminders", books.current.label)
        SearchField(query, { query = it }, "Search tenant or room")
        Segmented(listOf("Due", "All"), filter, { filter = it })
        CountAndSort(shown.size, "tenant", TenantSort.entries, sort, { it.label }, { sort = it })
        SectionLabel("${ids.size} selected", if (ids.isEmpty()) "Select all" else "Clear") {
            setIds(if (ids.isEmpty()) shown.map { it.id } else emptyList())
        }
        ListCard(shown) { t ->
            val on = t.id in ids
            Row(
                Modifier.fillMaxWidth().pressable { setIds(if (on) ids - t.id else ids + t.id) }
                    .semantics { selected = on; role = Role.Checkbox }.padding(vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                Box(
                    Modifier.pulse(on).size(24.dp).clip(CircleShape).background(if (on) Dh.Accent else Color.Transparent)
                        .border(1.5.dp, if (on) Dh.Accent else Color(0xFFB9BAC1), CircleShape),
                    contentAlignment = Alignment.Center,
                ) { CrossfadeIcon(if (on) Lucide.Check else null, Color.White, Modifier.size(14.dp)) }
                Column(Modifier.weight(1f)) {
                    Text(t.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    Text(
                        "${t.room} · ${channel(t).title}" + if (sort == TenantSort.DueDate) " · due ${ordinal(t.dueDay)}" else "",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    )
                }
                Text(rwf(t.balance.coerceAtLeast(0)), style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}
