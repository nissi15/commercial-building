package rw.diamondhouse.ui.screens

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
import rw.diamondhouse.ui.Routes
import rw.diamondhouse.ui.components.CircleButton
import rw.diamondhouse.ui.components.DhCard
import rw.diamondhouse.ui.components.Money
import rw.diamondhouse.ui.components.PrimaryButton
import rw.diamondhouse.ui.components.Tag
import rw.diamondhouse.ui.components.pressable
import rw.diamondhouse.ui.theme.Dh

@Composable
fun HomeScreen(books: Books, backup: BackupState, open: (String) -> Unit) {
    val month = books.current
    TabPage(header = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Diamond House", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
            CircleButton(Lucide.UserRound, "Manager account", { open(Routes.ACCOUNT) })
        }
    }) {
        DhCard(padding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 20.dp), spacing = 0.dp) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).pressable { open(Routes.soon("Statement period")) }, verticalAlignment = Alignment.CenterVertically) {
                    Text(month.label, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp))
                    Icon(Lucide.ChevronDown, null, modifier = Modifier.size(18.dp))
                }
                val (text, tone, icon) = backup.tag()
                // Only a label, unless the manager has to choose a building.
                Box(if (backup.asks) Modifier.pressable { open(Routes.BACKUP) } else Modifier) { Tag(text, tone, icon) }
            }
            Spacer(Modifier.height(22.dp))
            Money(month.received)
            Spacer(Modifier.height(6.dp))
            Text("Rent collected", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(22.dp))
            PrimaryButton("Record payment", { open(Routes.PICK) }, icon = Lucide.Plus, height = 50.dp)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            Stat(Lucide.DoorClosed, books.vacant.size.toString(), "Vacant rooms", Modifier.weight(1f)) { open(Routes.rooms(vacantOnly = true)) }
            Stat(Lucide.Wrench, books.openRepairs.toString(), "Open repairs", Modifier.weight(1f)) { open(Routes.soon("Maintenance")) }
        }

        DhCard(onClick = { open(Routes.STATUS) }) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Rent status", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text("${books.paidCount} of ${books.rentCount}", style = MaterialTheme.typography.bodyMedium)
                Icon(Lucide.ChevronRight, null, tint = Dh.Muted, modifier = Modifier.size(18.dp))
            }
            Gauge(books.paidCount, books.rentCount)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            ChartCard(Lucide.Clock, "Payments due", books.outstanding, Modifier.weight(1f), { open(Routes.DUE) }) {
                AreaLine(books.dueTrend)
            }
            ChartCard(Lucide.ChartNoAxesColumn, "Expenses", month.expenses, Modifier.weight(1f), { open(Routes.soon("Expenses")) }) {
                Bars(books.expensesIn(month.month).map { it.amount })
            }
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
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
    Canvas(Modifier.fillMaxWidth().height(52.dp)) {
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
private fun Bars(values: List<Long>) {
    if (values.isEmpty()) return
    Canvas(Modifier.fillMaxWidth().height(52.dp)) {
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
