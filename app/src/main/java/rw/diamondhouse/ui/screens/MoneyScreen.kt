package rw.diamondhouse.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import rw.diamondhouse.domain.Books
import rw.diamondhouse.domain.MonthSummary
import rw.diamondhouse.ui.Routes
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
            CircleButton(Lucide.ReceiptText, "All receipts", { open(Routes.receipts()) })
        }

        MonthPicker(months.map { it.short + " " + it.month.year }, months.indexOf(month), { picked = it })

        CollectionChart(months, months.indexOf(month)) { picked = it }

        DhCard(Modifier.edgeToEdge(), padding = PaddingValues(0.dp), shape = RectangleShape) {
            Row(Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
                Half(Lucide.Clock, "Unpaid", rwfShort(month.outstanding), Modifier.weight(1f)) { open(Routes.DUE) }
                Box(Modifier.fillMaxHeight().padding(vertical = 16.dp).width(1.dp).background(Dh.Divider))
                Half(Lucide.Wallet, "Expenses", rwfShort(month.expenses), Modifier.weight(1f)) { open(Routes.expenses(month.month)) }
            }
        }

        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Recent payments", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text("View all", style = MaterialTheme.typography.labelMedium, modifier = Modifier.pressable { open(Routes.receipts(month = month.month)) })
        }
        if (month.closed) {
            ListCard(listOf(month)) { m ->
                ListRow(
                    "${m.label} is closed", "${m.payments} payments · ${rwf(m.received)} RWF",
                    Lucide.CalendarCheck, onClick = { open(Routes.month(m.month)) }, chevron = true,
                )
            }
        } else {
            if (month.month < books.current.month) ListCard(listOf(month)) { m ->
                ListRow("Close ${m.label}", "Check the totals and lock the month", Lucide.CalendarCheck, onClick = { open(Routes.month(m.month)) }, chevron = true)
            }
            ListCard(books.paymentsIn(month.month).take(3), empty = "No payments yet") { p -> PaymentLine(p, brief = true) { open(Routes.receipt(p.id)) } }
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
        Text("Rent collected", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(6.dp))
        Money(month.received, size = 30.sp)
        Spacer(Modifier.height(2.dp))
        // The dashes match the line across the chart, so it needs no legend.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(2) { Box(Modifier.size(width = 6.dp, height = 1.5.dp).background(Dh.Muted)) }
            Text(
                "$percent% of ${rwfShort(month.expected)} expected", Modifier.padding(start = 4.dp),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            )
        }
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

/** One side of the Unpaid / Expenses card. */
@Composable
private fun Half(icon: ImageVector, label: String, value: String, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.pressable(onClick).padding(start = 34.dp, end = 14.dp, top = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, null, tint = Dh.Muted, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
        Text(value, style = MaterialTheme.typography.headlineLarge)
    }
}
