package rw.diamondhouse.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import rw.diamondhouse.domain.Books
import rw.diamondhouse.domain.MonthSummary
import java.time.format.DateTimeFormatter
import rw.diamondhouse.ui.components.CircleButton
import rw.diamondhouse.ui.components.DhCard
import rw.diamondhouse.ui.components.ListCard
import rw.diamondhouse.ui.components.ListRow
import rw.diamondhouse.ui.components.Money
import rw.diamondhouse.ui.components.MonthPicker
import rw.diamondhouse.ui.components.pressable
import rw.diamondhouse.ui.components.rwf
import rw.diamondhouse.ui.components.rwfShort
import rw.diamondhouse.ui.icons.Doodles
import rw.diamondhouse.ui.icons.Lucide
import rw.diamondhouse.ui.theme.Dh

@Composable
fun MoneyScreen(books: Books, open: (String) -> Unit) {
    val months = books.months
    var picked by rememberSaveable { mutableIntStateOf(months.lastIndex) }
    val month = months[picked.coerceIn(0, months.lastIndex)]

    TabPage {
        Row(Modifier.fillMaxWidth().padding(top = 6.dp).zIndex(1f), verticalAlignment = Alignment.Top) {
            Text("Money", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f).padding(top = 4.dp))
            Image(Doodles.Cloud, null, Modifier.padding(end = 6.dp).size(80.dp, 56.dp).offset(y = 4.dp))
            CircleButton(Lucide.ReceiptText, "All receipts", { open("All receipts") })
        }

        MonthPicker(months.map { it.short + " " + it.month.year }, months.indexOf(month), { picked = it })

        CollectionChart(months, months.indexOf(month)) { picked = it }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MiniStat(Lucide.Clock, "Outstanding", rwfShort(month.outstanding), Modifier.weight(1f)) { open("Payments due") }
            MiniStat(Lucide.Wallet, "Expenses", rwfShort(month.expenses), Modifier.weight(1f)) { open("Expenses") }
            MiniStat(Lucide.ReceiptText, "Payments", month.payments.toString(), Modifier.weight(1f)) { open("Payment history") }
        }

        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Recent payments", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text("View all", style = MaterialTheme.typography.labelMedium, modifier = Modifier.pressable { open("Payment history") })
        }
        if (month.closed) {
            ListCard(listOf(month)) { m ->
                ListRow(
                    "${m.label} is closed", "${m.payments} payments · ${rwf(m.received)} RWF",
                    Lucide.CalendarCheck, onClick = { open("Closed statement") }, chevron = true,
                )
            }
        } else {
            ListCard(books.paymentsIn(month.month).take(3)) { p ->
                ListRow(p.tenant, "${p.receivedOn.format(dayMonthYear)} · ${p.method}", Lucide.ArrowDownLeft, onClick = { open("Receipt") }) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(rwf(p.amount), style = MaterialTheme.typography.titleSmall)
                        Text(p.receiptNo, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

/**
 * Collected (black) against expected rent (dashed line) for each month.
 * The chosen month is solid black, the others grey. Tap a bar to choose its month.
 */
@Composable
private fun CollectionChart(months: List<MonthSummary>, picked: Int, onPick: (Int) -> Unit) {
    val month = months[picked]
    val percent = month.percent
    DhCard(padding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 16.dp), spacing = 0.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Rent collected", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Legend()
        }
        Spacer(Modifier.height(6.dp))
        Money(month.received, size = 30.sp)
        Spacer(Modifier.height(2.dp))
        Text(
            "$percent% of ${rwf(month.expected)} RWF expected",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
        )
        Spacer(Modifier.height(18.dp))

        val max = months.maxOf { maxOf(it.received, it.expected) }.coerceAtLeast(1).toFloat() * 1.05f
        Canvas(
            Modifier.fillMaxWidth().height(130.dp)
                .semantics { contentDescription = "Rent collected per month, last ${months.size} months" }
                .pointerInput(months.size) {
                    detectTapGestures { tap -> onPick((tap.x / (size.width / months.size)).toInt().coerceIn(0, months.lastIndex)) }
                },
        ) {
            val slot = size.width / months.size
            val barW = slot * 0.46f
            val expectedY = size.height * (1f - month.expected / max)
            months.forEachIndexed { i, m ->
                val h = size.height * (m.received / max)
                drawRoundRect(
                    if (i == picked) Dh.Primary else Color(0xFFD5D6DB),
                    Offset(i * slot + (slot - barW) / 2, size.height - h), Size(barW, h),
                    CornerRadius(7.dp.toPx()),
                )
            }
            drawLine(
                Dh.Muted, Offset(0f, expectedY), Offset(size.width, expectedY),
                strokeWidth = 1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            months.forEachIndexed { i, m ->
                Text(
                    m.short, Modifier.weight(1f).pressable { onPick(i) }, textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (i == picked) Dh.Ink else Dh.Muted,
                )
            }
        }
    }
}

@Composable
private fun Legend() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(Dh.Primary))
        Text("Collected", style = MaterialTheme.typography.labelSmall, color = Dh.Muted)
        Spacer(Modifier.size(4.dp))
        Box(Modifier.size(width = 12.dp, height = 1.5.dp).background(Dh.Muted))
        Text("Expected", style = MaterialTheme.typography.labelSmall, color = Dh.Muted)
    }
}

@Composable
private fun MiniStat(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    DhCard(modifier, onClick = onClick, padding = PaddingValues(14.dp), spacing = 6.dp) {
        androidx.compose.material3.Icon(icon, null, tint = Dh.Primary, modifier = Modifier.size(18.dp))
        Text(value, style = MaterialTheme.typography.headlineSmall)
        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp))
    }
}

private val dayMonthYear: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.UK)
