package rw.diamondhouse.ui.screens

import rw.diamondhouse.ui.components.tactile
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
fun HomeScreen(books: Books, backup: BackupState, shown: YearMonth?, showNow: () -> Unit, choose: (YearMonth) -> Unit, open: (String) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val month = books.months.firstOrNull { it.month == shown } ?: books.current
    val past = month != books.current
    val rent = remember(books, month) { if (past) books.rentFor(month.month).filter { it.status != RentStatus.NoRent } else emptyList() }
    val paid = if (past) rent.count { it.status == RentStatus.Paid } else books.paidCount
    val total = if (past) rent.size else books.rentCount
    var alertsOpen by rememberSaveable { mutableStateOf(false) }
    val alerts = remember(books, backup) { alertsFor(books, backup) }
    if (alertsOpen) AlertsIsland(alerts, { alertsOpen = false }, open)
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
                Text("$paid of $total", style = MaterialTheme.typography.bodyMedium)
                Icon(Lucide.ChevronRight, null, tint = Dh.Muted, modifier = Modifier.size(18.dp))
            }
            Gauge(paid, total)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            Stat(Lucide.DoorClosed, books.vacant.size.toString(), "Vacant rooms", Modifier.weight(1f)) { open(Routes.rooms(vacantOnly = true)) }
            Stat(Lucide.Wrench, books.openRepairs.toString(), "Open repairs", Modifier.weight(1f)) { open(Routes.REPAIRS) }
        }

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

/** 36 of 45 as rounded pills, 15 per row, like the prototype's rent gauge. */
@Composable
fun Gauge(filled: Int, total: Int, perRow: Int = 15) {
    Column(Modifier.reveal(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        (0 until total).chunked(perRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                row.forEach { i ->
                    Box(
                        Modifier.weight(1f).height(13.dp).clip(CircleShape)
                            .background(if (i < filled) Dh.Primary else Dh.GaugeEmpty)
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
        val gap = 6.dp.toPx()
        val w = (size.width - gap * (values.size - 1)) / values.size
        values.forEachIndexed { i, v ->
            val h = size.height * (v / max)
            drawRoundRect(
                Color(0xFFCDCED4), Offset(i * (w + gap), size.height - h), Size(w, h),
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
 * The notifications, opening like a phone's top island: a small black pill at the top grows
 * wide and tall into a panel, then its words fade in. It shrinks back the same way.
 */
@Composable
private fun AlertsIsland(alerts: List<Alert>, close: () -> Unit, open: (String) -> Unit) {
    val grow = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val wind = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        // Anticipation: the pill tightens a little, then grows out.
        wind.animateTo(0.92f, tween(90, easing = EaseInOutCubic))
        launch { wind.animateTo(1f, spring(0.6f, 500f)) }
        grow.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 320f))
    }
    val shut: (String?) -> Unit = { route ->
        scope.launch {
            grow.animateTo(0f, tween(220, easing = EaseInOutCubic))
            close()
            route?.let(open)
        }
    }
    Dialog({ shut(null) }, DialogProperties(usePlatformDefaultWidth = false)) {
        DimBehind(0.45f)
        BoxWithConstraints(
            Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) { shut(null) }.padding(top = 10.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            val full = maxWidth - 28.dp
            val p = grow.value
            Box(
                Modifier
                    .width(130.dp + (full - 130.dp) * p)
                    .layout { m, c ->
                        val placed = m.measure(c)
                        val start = 38.dp.roundToPx()
                        val h = (start + (placed.height - start) * p).roundToInt().coerceAtLeast(0)
                        layout(placed.width, h) { placed.place(0, 0) }
                    }
                    .graphicsLayer { scaleX = wind.value; scaleY = wind.value; transformOrigin = TransformOrigin(0.5f, 0f) }
                    .clip(RoundedCornerShape(19.dp + 9.dp * p.coerceIn(0f, 1f)))
                    .background(Dh.Ink)
                    .clickable(remember { MutableInteractionSource() }, null) {},
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    Modifier.requiredWidth(full).graphicsLayer { alpha = ((p - 0.55f) / 0.45f).coerceIn(0f, 1f) }
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        if (alerts.isEmpty()) "All caught up" else "Needs attention",
                        style = MaterialTheme.typography.titleMedium, color = Color.White,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                    if (alerts.isEmpty()) IslandRow(Lucide.Check, "Nothing needs you right now", "Late rent, repairs and agreements show here", null)
                    alerts.forEach { a -> IslandRow(a.icon, a.title, a.detail) { shut(a.route) } }
                }
            }
        }
    }
}

@Composable
private fun IslandRow(icon: ImageVector, title: String, detail: String, onClick: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.pressable(onClick) else Modifier).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = Color.White)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.6f))
        }
        if (onClick != null) Icon(Lucide.ChevronRight, null, tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(18.dp))
    }
}
