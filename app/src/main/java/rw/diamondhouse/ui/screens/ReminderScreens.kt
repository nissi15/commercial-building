package rw.diamondhouse.ui.screens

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

private enum class Step { Choose, Write, Preview, Done }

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
 * Choose tenants, check the wording, then open each message in WhatsApp or SMS.
 * The manager presses send in that app, so this app never claims a message was sent.
 */
@Composable
fun RemindersScreen(books: Books, tenantId: Long?, savedTemplate: String, saveTemplate: (String) -> Unit, leave: () -> Unit) {
    val context = LocalContext.current
    var step by rememberSaveable { mutableStateOf(if (tenantId == null) Step.Choose else Step.Write) }
    var ids by rememberSaveable { mutableStateOf(tenantId?.let { listOf(it) } ?: emptyList()) }
    // Tenants whose channel was switched, for this round only.
    var switched by rememberSaveable { mutableStateOf(emptyMap<Long, Channel>()) }
    var template by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(savedTemplate, TextRange(savedTemplate.length)))
    }
    var at by rememberSaveable { mutableIntStateOf(0) }
    // Messages opened so far: the tenant, and in which app.
    var opened by rememberSaveable { mutableStateOf(emptyList<Pair<Long, Channel>>()) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    val chosen = remember(books, ids) { ids.mapNotNull { books.tenant(it) } }
    fun channel(t: TenantRow) = switched[t.id] ?: t.channel
    fun switch(t: TenantRow, to: Channel) {
        switched = switched + (t.id to to)
        error = null
    }

    val back: () -> Unit = {
        error = null
        when (step) {
            Step.Choose, Step.Done -> leave()
            Step.Write -> if (tenantId == null) step = Step.Choose else leave()
            Step.Preview -> if (at > 0) at-- else step = Step.Write
        }
    }
    BackHandler(onBack = back)

    when (step) {
        Step.Choose -> ChooseStep(books, ids, { ids = it }, ::channel, back) { step = Step.Write }

        Step.Write -> SubPage(
            back,
            bottom = {
                error?.let { Note(it, error = true) }
                PrimaryButton("Preview messages", {
                    if (template.text.isBlank()) error = "Write a message first"
                    else {
                        error = null
                        saveTemplate(template.text)
                        at = 0
                        opened = emptyList()
                        step = Step.Preview
                    }
                }, icon = Lucide.MessageCircle)
            },
        ) {
            ScreenTitle("Reminder message", if (chosen.size == 1) "1 private message" else "${chosen.size} private messages")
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
                Text("Add to the message", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Reminder.FIELDS.forEach { (f, label) ->
                        PillButton(label, {
                            val start = template.selection.min
                            template = TextFieldValue(
                                template.text.replaceRange(start, template.selection.max, f), TextRange(start + f.length),
                            )
                        }, icon = Lucide.Plus)
                    }
                }
            }
            Note(
                if (chosen.size > 1) "Shown for ${chosen[0].name}. The grey words change to each tenant's own details."
                else "The grey words are filled in by the app.",
            )
            SectionLabel("Recipients", if (tenantId == null) "Edit" else null) { step = Step.Choose }
            ListCard(chosen) { t ->
                ListRow(t.name, t.room, Lucide.UserRound, onClick = { switch(t, Channel.entries[(channel(t).ordinal + 1) % Channel.entries.size]) }) {
                    Text(channel(t).title, style = MaterialTheme.typography.titleSmall)
                }
            }
            Note("Tap a tenant to switch between WhatsApp, SMS and both.")
        }

        Step.Preview -> chosen.getOrNull(at)?.let { t ->
            val via = channel(t)
            val message = Reminder.fill(template.text, t)
            val next: () -> Unit = {
                error = null
                if (at + 1 < chosen.size) at++ else step = Step.Done
            }
            val openIn: (Channel) -> Unit = { way ->
                if (context.openMessage(way, t.phone, message)) {
                    error = null
                    if (t.id to way !in opened) opened = opened + (t.id to way)
                } else error = if (way == Channel.Sms) "No SMS app found on this phone." else "WhatsApp isn't installed. Try SMS."
            }
            val (done, waiting) = via.ways.partition { t.id to it in opened }
            SubPage(
                back, middle = "${at + 1} of ${chosen.size}",
                bottom = {
                    error?.let { Note(it, error = true) }
                    val onward = if (at + 1 < chosen.size) "Next tenant" else "Finish"
                    waiting.forEach { PrimaryButton("Open ${it.title}", { openIn(it) }, icon = Lucide.MessageSquare) }
                    if (waiting.isEmpty()) PrimaryButton(onward, next, icon = Lucide.ArrowRight)
                    done.forEach { PrimaryButton("Open ${it.title} again", { openIn(it) }, style = ButtonStyle.Alt) }
                    if (waiting.isNotEmpty()) PrimaryButton(if (done.isEmpty()) "Skip tenant" else onward, next, style = ButtonStyle.Alt)
                },
            ) {
                ScreenTitle("Message preview")
                DhCard(padding = PaddingValues(18.dp), spacing = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(t.name, style = MaterialTheme.typography.titleSmall)
                            Text("Room ${t.room}", style = MaterialTheme.typography.bodySmall)
                        }
                        Text("${rwf(t.balance.coerceAtLeast(0))} RWF", style = MaterialTheme.typography.titleSmall)
                    }
                    Segmented(Channel.entries.map { it.title }, via.ordinal, { switch(t, Channel.entries[it]) })
                    Text(
                        message,
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Dh.Canvas).padding(16.dp),
                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp),
                    )
                }
                Note(
                    if (Reminder.internationalNumber(t.phone) == null) "No phone number is saved for ${t.name}. You'll choose who to send it to."
                    else if (via == Channel.Both) "Open one, press send, then come back here for the other."
                    else "${via.title} opens with this message ready. You press send.",
                )
            }
        }

        Step.Done -> SubPage(back, bottom = { PrimaryButton("Done", leave) }) {
            Spacer(Modifier.height(36.dp))
            DhCard(padding = PaddingValues(26.dp)) {
                Column(
                    Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.size(42.dp).clip(CircleShape).background(Dh.GoodBg), contentAlignment = Alignment.Center) {
                        Icon(Lucide.Check, null, tint = Dh.Good, modifier = Modifier.size(20.dp))
                    }
                    Text("Reminders done", style = MaterialTheme.typography.headlineLarge)
                    Text("${opened.distinctBy { it.first }.size} of ${chosen.size} opened", style = MaterialTheme.typography.bodyMedium)
                }
            }
            Note("Opened means the message was ready to send. Check WhatsApp or SMS to see what was sent.")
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
