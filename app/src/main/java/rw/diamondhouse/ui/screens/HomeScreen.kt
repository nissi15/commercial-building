package rw.diamondhouse.ui.screens

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import java.time.LocalDate
import rw.diamondhouse.domain.TenantRow
import rw.diamondhouse.ui.components.FormSheet
import rw.diamondhouse.ui.components.ListCard
import rw.diamondhouse.ui.components.Glyph
import rw.diamondhouse.ui.components.CornerPanel
import rw.diamondhouse.ui.components.stagger
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import rw.diamondhouse.ui.components.ListRow
import rw.diamondhouse.ui.components.Note
import rw.diamondhouse.ui.components.dateText
import rw.diamondhouse.ui.components.tactile
import rw.diamondhouse.ui.components.cardGradient
import rw.diamondhouse.ui.components.layeredShadow
import rw.diamondhouse.ui.components.rwfShort
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import rw.diamondhouse.domain.LeaseState
import rw.diamondhouse.ui.components.DimBehind
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.rotate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.AnimatedVisibility
import rw.diamondhouse.ui.components.rwf
import rw.diamondhouse.ui.components.reveal
import rw.diamondhouse.ui.icons.Lucide
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import rw.diamondhouse.data.BackupState
import rw.diamondhouse.domain.Books
import rw.diamondhouse.domain.RentStatus
import rw.diamondhouse.ui.Routes
import rw.diamondhouse.ui.components.ButtonStyle
import rw.diamondhouse.ui.components.CircleButton
import rw.diamondhouse.ui.components.DhCard
import rw.diamondhouse.ui.components.Money
import rw.diamondhouse.ui.components.PrimaryButton
import rw.diamondhouse.ui.components.Tag
import rw.diamondhouse.ui.components.StackedCard
import rw.diamondhouse.ui.components.pressable
import rw.diamondhouse.ui.theme.Dh
import java.time.YearMonth

@Composable
fun HomeScreen(
    books: Books, backup: BackupState, shown: YearMonth?, showNow: () -> Unit, choose: (YearMonth) -> Unit, open: (String) -> Unit,
    template: String = "", saveTemplate: (String) -> Unit = {},
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val month = books.months.firstOrNull { it.month == shown } ?: books.current
    val past = month != books.current
    val rent = remember(books, month) { if (past) books.rentFor(month.month).filter { it.status != RentStatus.NoRent } else emptyList() }
    val paid = if (past) rent.count { it.status == RentStatus.Paid } else books.paidCount
    val total = if (past) rent.size else books.rentCount
    // Past months are over, so whatever is unpaid there is late.
    val late = if (past) rent.count { it.status != RentStatus.Paid } else books.tenants.count { it.late && it.balance > 0 }
    var alertsOpen by rememberSaveable { mutableStateOf(false) }
    val alerts = remember(books, backup) { alertsFor(books, backup) }
    val week = remember(books) { dueThisWeek(books) }
    var weekOpen by rememberSaveable { mutableStateOf(false) }
    var remindIds by rememberSaveable { mutableStateOf<List<Long>?>(null) }
    if (weekOpen) DueWeekSheet(books, week, { weekOpen = false }, { remindIds = it; weekOpen = false }, open)
    if (alertsOpen) AlertsIsland(books, alerts, week, { alertsOpen = false }, open) { remindIds = listOf(it) }
    remindIds?.let { ids -> ReminderSheet(books, ids, template, saveTemplate) { remindIds = null } }
    TabPage(header = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Diamond House", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
            BellButton(alerts.isNotEmpty()) { alertsOpen = true }
        }
    }) {
        StackedCard(Dh.Primary, padding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).pressable { picking = !picking }, verticalAlignment = Alignment.CenterVertically) {
                    Text(month.label, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp), color = Color.White)
                    val turn by animateFloatAsState(if (picking) 180f else 0f, label = "chevron")
                    Icon(Lucide.ChevronDown, null, tint = Color.White, modifier = Modifier.size(18.dp).rotate(turn))
                }
                val (text, tone, icon) = backup.tag()
                // Only a label, unless the manager has to choose a building.
                Box(if (backup.asks) Modifier.pressable { open(Routes.BACKUP) } else Modifier) { Tag(text, tone, icon, onDark = true) }
            }
            AnimatedVisibility(
                picking,
                enter = expandVertically(tween(220, easing = EaseInOutCubic)) + fadeIn(tween(200)),
                exit = shrinkVertically(tween(160, easing = EaseInOutCubic)) + fadeOut(tween(150)),
            ) {
                Column(Modifier.padding(top = 12.dp)) {
                    books.months.reversed().forEach { m ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .background(if (m == month) Color.White.copy(alpha = 0.12f) else Color.Transparent)
                                .pressable { picking = false; choose(m.month) }.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(m.label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = Color.White)
                            Text(rwf(m.received), style = MaterialTheme.typography.bodyMedium, color = Dim)
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).pressable { picking = false; open(Routes.COMPARE) }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Lucide.ChartNoAxesColumn, null, tint = Dh.Accent, modifier = Modifier.size(18.dp))
                        Text("Compare months", style = MaterialTheme.typography.titleSmall, color = Dh.Accent)
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            Money(month.received, color = Color.White, unit = Dim)
            Spacer(Modifier.height(6.dp))
            Text("Rent collected", style = MaterialTheme.typography.bodyMedium, color = Dim)
            Spacer(Modifier.height(22.dp))
            if (past) PrimaryButton("Back to ${books.current.label}", showNow, icon = Lucide.Undo2, style = ButtonStyle.Ghost, height = 50.dp)
            else PrimaryButton("Record payment", { open(Routes.PICK) }, icon = Lucide.Plus, style = ButtonStyle.Light, height = 50.dp)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            ChartCard(Lucide.Clock, "Payments due", if (past) month.outstanding else books.outstanding, Modifier.weight(1f), { open(if (past) Routes.month(month.month) else Routes.DUE) }) {
                // An earlier month shows how the debt stood at each month's end.
                AreaLine(if (past) books.months.takeWhile { it.month <= month.month }.map { it.outstanding } else books.dueTrend)
            }
            ChartCard(Lucide.ChartNoAxesColumn, "Expenses", month.expenses, Modifier.weight(1f), { open(Routes.expenses(month.month)) }) {
                Bars(books.expensesIn(month.month).map { it.amount })
            }
        }

        DhCard(onClick = { open(Routes.status(month.month)) }) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Rent status", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                if (late > 0) Text("$late late · ", style = MaterialTheme.typography.labelMedium, color = Dh.Accent)
                Text("$paid of $total", style = MaterialTheme.typography.bodyMedium)
                Icon(Lucide.ChevronRight, null, tint = Dh.Muted, modifier = Modifier.size(18.dp))
            }
            Gauge(paid, total, late)
        }

        DueWeekCard(books, week, { weekOpen = true }) { remindIds = listOf(it) }

        DhCard(onClick = { open(Routes.reminders()) }, padding = PaddingValues(horizontal = 17.dp, vertical = 15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Lucide.Bell, null, modifier = Modifier.size(21.dp))
                Text("Reminders", style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp), modifier = Modifier.weight(1f).padding(start = 10.dp))
                Icon(Lucide.ChevronRight, null, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/** Quieter white text on the black card. */
private val Dim = Color.White.copy(alpha = 0.62f)

@Composable
fun Stat(icon: ImageVector, value: String, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    DhCard(modifier, onClick = onClick) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Icon(icon, null, modifier = Modifier.size(20.dp))
            Text(value, style = MaterialTheme.typography.headlineLarge)
            Text(label, style = MaterialTheme.typography.bodyMedium.copy(color = Dh.Text, fontSize = 15.sp))
        }
    }
}

@Composable
private fun ChartCard(icon: ImageVector, label: String, amount: Long, modifier: Modifier, onClick: () -> Unit, chart: @Composable () -> Unit) {
    DhCard(modifier, onClick = onClick, padding = PaddingValues(top = 15.dp, start = 15.dp, end = 15.dp, bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, modifier = Modifier.size(17.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(start = 6.dp))
        }
        Money(amount, size = 28.sp, short = true)
        Box(Modifier.fillMaxWidth().height(52.dp)) { chart() }
    }
}

/** 36 of 45 as rounded pills, 15 per row, like the prototype's rent gauge. The [late] ones come next, in orange. */
@Composable
fun Gauge(filled: Int, total: Int, late: Int = 0, perRow: Int = 15) {
    Column(Modifier.reveal(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        (0 until total).chunked(perRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                row.forEach { i ->
                    Box(
                        Modifier.weight(1f).height(13.dp).clip(CircleShape)
                            .background(if (i < filled) Dh.Primary else if (i < filled + late) Dh.Accent else Dh.GaugeEmpty)
                    )
                }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun AreaLine(values: List<Long>) {
    if (values.size < 2) return
    Canvas(Modifier.fillMaxWidth().height(52.dp).reveal(150)) {
        val max = values.max().coerceAtLeast(1).toFloat()
        val step = size.width / (values.size - 1)
        val points = values.mapIndexed { i, v -> Offset(i * step, size.height * (1f - v / max * 0.85f)) }
        val line = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                val a = points[i - 1]; val b = points[i]; val mid = (a.x + b.x) / 2
                cubicTo(mid, a.y, mid, b.y, b.x, b.y)
            }
        }
        val fill = Path().apply { addPath(line); lineTo(size.width, size.height); lineTo(0f, size.height); close() }
        drawPath(fill, Brush.verticalGradient(listOf(Color(0xFF9A9AA2), Color(0x00FFFFFF))))
        drawPath(line, Dh.Primary, style = Stroke(width = 1.6.dp.toPx()))
    }
}

@Composable
fun Bars(values: List<Long>) {
    if (values.isEmpty()) return
    Canvas(Modifier.fillMaxWidth().height(52.dp).reveal(250)) {
        val max = values.max().coerceAtLeast(1).toFloat()
        // The biggest spend stands out in orange.
        val top = values.indexOf(values.max())
        val gap = 6.dp.toPx()
        val w = (size.width - gap * (values.size - 1)) / values.size
        values.forEachIndexed { i, v ->
            val h = size.height * (v / max)
            drawRoundRect(
                if (i == top) Dh.Accent else Color(0xFFCDCED4), Offset(i * (w + gap), size.height - h), Size(w, h),
                CornerRadius(2.dp.toPx()),
            )
        }
    }
}

private class Alert(val icon: ImageVector, val title: String, val detail: String, val route: String)

/** What needs the manager: late rent, agreements running out, open repairs, a sync question. */
private fun alertsFor(books: Books, backup: BackupState): List<Alert> = buildList {
    val late = books.tenants.filter { it.late && it.balance > 0 }
    if (late.isNotEmpty()) add(Alert(
        Lucide.Clock, if (late.size == 1) "${late[0].name} is late" else "${late.size} tenants are late",
        "${rwf(late.sumOf { it.balance })} RWF to collect", Routes.DUE,
    ))
    val ending = books.tenants.filter { it.state == LeaseState.EndsSoon || it.state == LeaseState.Expired }
    if (ending.isNotEmpty()) add(Alert(
        Lucide.CalendarX, if (ending.size == 1) "${ending[0].name}'s agreement is ending" else "${ending.size} agreements are ending",
        "Renew or end them", Routes.agreements(),
    ))
    if (books.openRepairs > 0) add(Alert(
        Lucide.Wrench, if (books.openRepairs == 1) "1 repair is open" else "${books.openRepairs} repairs are open", "Maintenance", Routes.REPAIRS,
    ))
    if (backup.asks) add(Alert(Lucide.CircleAlert, "Sync needs you", "Choose which building to keep", Routes.BACKUP))
}

/** The bell. An orange dot when something needs the manager, and a short ring when the page opens. */
@Composable
private fun BellButton(dot: Boolean, onClick: () -> Unit) {
    val swing = remember { Animatable(0f) }
    LaunchedEffect(dot) {
        if (dot) {
            delay(500)
            // A small tilt the other way first, then the ring.
            for (angle in listOf(-5f, 16f, -13f, 9f, -6f, 3f, 0f)) swing.animateTo(angle, tween(85))
        }
    }
    Box(Modifier.tactile(onClick, 0.9f).size(44.dp).clip(CircleShape).background(Dh.Circle), contentAlignment = Alignment.Center) {
        Icon(
            Lucide.Bell, "Notifications", tint = Dh.Primary,
            modifier = Modifier.size(19.dp).graphicsLayer { rotationZ = swing.value; transformOrigin = TransformOrigin(0.5f, 0.1f) },
        )
        if (dot) Box(
            Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 11.dp).size(9.dp)
                .clip(CircleShape).background(Dh.Circle).padding(1.5.dp).clip(CircleShape).background(Dh.Accent),
        )
    }
}

/**
 * The bell's panel. It grows out of the bell in the top right corner, like the reference video.
 * New things come first (rent due soon, with a quick Remind, then what needs the manager), then how
 * this month's rent is going, then the latest payments. The more there is, the taller it grows,
 * up to nearly the whole screen, and then it scrolls.
 */
@Composable
private fun AlertsIsland(
    books: Books, alerts: List<Alert>, week: List<Due>, close: () -> Unit, open: (String) -> Unit, remind: (Long) -> Unit,
) {
    val today = books.today
    val soon = week.filter { it.on <= today.plusDays(2) }.distinctBy { it.tenant.id }.take(3)
    val fresh = alerts.size + soon.size
    CornerPanel(
        "Notifications", close,
        subtitle = if (fresh == 0) "All caught up" else null,
        eyebrow = if (fresh == 0) null else "$fresh new",
    ) { shut ->
        if (fresh == 0) DhCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Glyph(Lucide.Check, 52.dp)
                Text("Nothing needs you right now", style = MaterialTheme.typography.titleMedium)
                Text("Late rent, repairs and agreements show here", style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            }
        }
        soon.forEachIndexed { i, d ->
            Column(Modifier.stagger(i)) {
                DhCard(Modifier.fillMaxWidth(), onClick = { shut { open(Routes.tenant(d.tenant.id)) } }, padding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Glyph(Lucide.CalendarDays, 44.dp)
                        Column(Modifier.weight(1f)) {
                            Text(d.tenant.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Due ${dayWord(today, d.on).substringBefore(" ·").lowercase().replaceFirstChar { it.uppercase() }} · ${rwf(d.amount)} RWF", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            "Remind", style = MaterialTheme.typography.labelLarge, color = Color.White,
                            modifier = Modifier.tactile({ shut { remind(d.tenant.id) } }).clip(CircleShape).background(Dh.Ink)
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                        )
                    }
                }
            }
        }
        if (alerts.isNotEmpty()) {
            Text("Needs attention", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
            ListCard(alerts) { a -> ListRow(a.title, a.detail, a.icon, onClick = { shut { open(a.route) } }, chevron = true) }
        }
        val m = books.current
        if (m.expected > 0) DhCard(Modifier.fillMaxWidth(), onClick = { shut { open(Routes.DUE) } }, padding = PaddingValues(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Glyph(Lucide.Wallet, 44.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (m.percent >= 50) "Over halfway for ${m.label.substringBefore(' ')}" else "${m.label.substringBefore(' ')} rent so far", style = MaterialTheme.typography.titleSmall)
                    Text("${books.paidCount} of ${books.rentCount} paid · ${rwf(m.received)} of ${rwf(m.expected)} RWF", style = MaterialTheme.typography.bodySmall)
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Dh.GaugeEmpty)) {
                        Box(Modifier.fillMaxWidth((m.percent / 100f).coerceIn(0f, 1f)).height(6.dp).clip(CircleShape).background(Dh.Ink))
                    }
                }
            }
        }
        val recent = books.payments.filter { !it.reversed }.sortedByDescending { it.receivedOn }.take(6)
        if (recent.isNotEmpty()) {
            Text("Earlier", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
            ListCard(recent) { p ->
                ListRow(p.tenant, "${agoWord(today, p.receivedOn)} · Room ${p.room}", Lucide.ArrowDownLeft, onClick = { shut { open(Routes.receipt(p.id)) } }) {
                    Text("+${rwf(p.amount)}", style = MaterialTheme.typography.titleSmall, color = Dh.Synced)
                }
            }
        }
    }
}

/** "Today", "Yesterday", a weekday within the week, else the date. */
private fun agoWord(today: LocalDate, d: LocalDate): String = when {
    d == today -> "Today"
    d == today.minusDays(1) -> "Yesterday"
    d.isAfter(today.minusDays(7)) -> d.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.UK)
    else -> dateText(d).substringBeforeLast(' ')
}

/** Rent coming due: a tenant, the day it is due, and what is still to pay for that month. */
private class Due(val tenant: TenantRow, val on: LocalDate, val amount: Long)

/** Unpaid rent falling due from today to six days on. Rent already late is not here; the bell and Payments due cover it. */
private fun dueThisWeek(books: Books): List<Due> {
    val first = books.today
    val last = first.plusDays(6)
    val months = listOf(YearMonth.from(first), YearMonth.from(last)).distinct()
    return books.tenants.flatMap { t ->
        val lines = books.statement(t.id)?.months?.associateBy { it.month } ?: emptyMap()
        months.mapNotNull { m ->
            val day = books.dueDate(t.id, m) ?: return@mapNotNull null
            val owing = lines[m]?.owing ?: 0
            if (owing > 0 && !day.isBefore(first) && !day.isAfter(last)) Due(t, day, owing) else null
        }
    }.sortedWith(compareBy<Due> { it.on }.thenByDescending { it.amount })
}

private fun dayWord(today: LocalDate, d: LocalDate) = when (d) {
    today -> "Today"
    today.plusDays(1) -> "Tomorrow · ${d.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.UK)} ${dateText(d).substringBeforeLast(' ')}"
    else -> "${d.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.UK)} ${dateText(d).substringBeforeLast(' ')}"
}

/** The week ahead on Home: how many are due, how many today, and a bar for each of the next seven days. */
@Composable
private fun DueWeekCard(books: Books, week: List<Due>, onClick: () -> Unit, remind: (Long) -> Unit) {
    val today = books.today
    val days = (0..6).map { today.plusDays(it.toLong()) }
    val dim = Color.White.copy(alpha = 0.55f)
    val shape = RoundedCornerShape(24.dp)
    val people = week.map { it.tenant.id }.distinct().size
    Column(
        Modifier.fillMaxWidth().layeredShadow(shape, 1.2f).clip(shape).background(cardGradient(Dh.Primary))
            .tactile(onClick, 0.98f).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Lucide.CalendarDays, null, tint = Color.White, modifier = Modifier.size(18.dp))
            Text("Due this week", style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.padding(start = 7.dp).weight(1f))
            Icon(Lucide.ChevronRight, null, tint = dim, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(10.dp))
        if (week.isEmpty()) {
            Text("Nobody due this week", style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text("Rent still to come shows here a week ahead", style = MaterialTheme.typography.bodyMedium, color = dim)
        } else Row(verticalAlignment = Alignment.Bottom) {
            Text(rwf(week.sumOf { it.amount }), style = MaterialTheme.typography.headlineLarge, color = Color.White)
            Text(
                " RWF · $people ${if (people == 1) "tenant" else "tenants"}",
                style = MaterialTheme.typography.bodyMedium, color = dim, modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().reveal(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            days.forEachIndexed { i, d ->
                val sum = week.filter { it.on == d }.sumOf { it.amount }
                val isToday = i == 0
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        d.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.UK).uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = if (isToday) Dh.Accent else dim,
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp))
                            .background(if (isToday) Dh.Accent else if (sum > 0) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f))
                            .border(1.dp, if (isToday) Dh.Accent else Color.White.copy(alpha = if (sum > 0) 0.35f else 0.14f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("${d.dayOfMonth}", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (sum > 0) rwfShort(sum) else "0",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = if (sum > 0) Color.White else Color.White.copy(alpha = 0.35f),
                    )
                }
            }
        }
        val first = week.minByOrNull { it.on }
        if (first != null) {
            val same = week.filter { it.on == first.on }.map { it.tenant.id }.distinct().size - 1
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.08f))
                    .padding(start = 10.dp, end = 8.dp, top = 9.dp, bottom = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(34.dp).clip(CircleShape).background(Dh.Accent), contentAlignment = Alignment.Center) {
                    Text(initials(first.tenant.name), style = MaterialTheme.typography.labelMedium, color = Color.White)
                }
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(
                        "Next: ${first.tenant.name}" + if (same > 0) " +$same" else "",
                        style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    val whenWord = when (first.on) {
                        today -> "Today"
                        today.plusDays(1) -> "Tomorrow"
                        else -> first.on.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.UK)
                    }
                    Text("$whenWord · Room ${first.tenant.room} · ${rwfShort(first.amount)}", style = MaterialTheme.typography.bodySmall, color = dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    "Remind", style = MaterialTheme.typography.labelMedium, color = Dh.Primary,
                    modifier = Modifier.padding(start = 8.dp).tactile({ remind(first.tenant.id) }).clip(CircleShape)
                        .background(Color.White).padding(horizontal = 13.dp, vertical = 8.dp),
                )
            }
        }
    }
}

private fun initials(name: String): String =
    name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1).uppercase() }.ifEmpty { "?" }

/** The week, slid up: a row of days to pick from, and the tenants due on each, with Remind beside each one. */
@Composable
private fun DueWeekSheet(books: Books, week: List<Due>, close: () -> Unit, remind: (List<Long>) -> Unit, open: (String) -> Unit) {
    val today = books.today
    val days = (0..6).map { today.plusDays(it.toLong()) }
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val shown = picked?.let { p -> week.filter { it.on.toString() == p } } ?: week
    FormSheet("Due this week", close) {
        Text(
            "${week.map { it.tenant.id }.distinct().size} tenants · ${rwf(week.sumOf { it.amount })} RWF",
            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 4.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            days.forEach { d ->
                val on = picked == d.toString()
                val any = week.any { it.on == d }
                Column(
                    Modifier.weight(1f).tactile({ picked = if (on) null else d.toString() }, 0.92f).clip(RoundedCornerShape(14.dp))
                        .background(if (on) Dh.Primary else Color.White).padding(vertical = 8.dp)
                        .semantics { selected = on; contentDescription = dateText(d) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(d.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.UK), style = MaterialTheme.typography.labelSmall, color = if (on) Color.White.copy(alpha = 0.7f) else Dh.Muted)
                    Text("${d.dayOfMonth}", style = MaterialTheme.typography.titleSmall, color = if (on) Color.White else Dh.Ink)
                    Box(Modifier.padding(top = 3.dp).size(5.dp).clip(CircleShape).background(if (any) Dh.Accent else Color.Transparent))
                }
            }
        }
        if (shown.isEmpty()) Note(if (picked == null) "Nobody has rent due in the next seven days." else "Nobody is due that day.")
        shown.groupBy { it.on }.forEach { (day, list) ->
            Text(dayWord(today, day), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
            ListCard(list) { due ->
                ListRow(due.tenant.name, "Room ${due.tenant.room}", Lucide.Building2, onClick = { close(); open(Routes.tenant(due.tenant.id)) }) {
                    Text(rwf(due.amount), style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Remind", style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(start = 10.dp).tactile({ remind(listOf(due.tenant.id)) }).clip(CircleShape)
                            .background(Dh.Chip).padding(horizontal = 11.dp, vertical = 7.dp),
                    )
                }
            }
        }
        if (shown.isNotEmpty()) {
            val ids = shown.map { it.tenant.id }.distinct()
            PrimaryButton(if (ids.size == 1) "Remind ${shown[0].tenant.name}" else "Remind all ${ids.size}", { remind(ids) }, icon = Lucide.MessageCircle)
        }
    }
}
