package rw.diamondhouse.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import rw.diamondhouse.domain.Books
import rw.diamondhouse.domain.MonthSummary
import rw.diamondhouse.domain.PaymentRow
import rw.diamondhouse.ui.Routes
import rw.diamondhouse.ui.components.CircleButton
import rw.diamondhouse.ui.components.DhCard
import rw.diamondhouse.ui.components.ListCard
import rw.diamondhouse.ui.components.ListRow
import rw.diamondhouse.ui.components.Money
import rw.diamondhouse.ui.components.SectionLabel
import rw.diamondhouse.ui.components.dateText
import rw.diamondhouse.ui.components.pressable
import rw.diamondhouse.ui.components.reveal
import rw.diamondhouse.ui.components.rwf
import rw.diamondhouse.ui.components.rwfShort
import rw.diamondhouse.ui.icons.Doodles
import rw.diamondhouse.ui.icons.Lucide
import rw.diamondhouse.ui.theme.Dh

/**
 * One month's money. The bars at the top pick the month; under them, what was kept,
 * how much of the rent came in, what is unpaid and spent, how it was paid, and the payments by day.
 */
@Composable
fun MoneyScreen(books: Books, open: (String) -> Unit) {
    val months = books.months.takeLast(12)
    var picked by rememberSaveable { mutableIntStateOf(months.lastIndex) }
    val month = months[picked.coerceIn(0, months.lastIndex)]
    val payments = books.paymentsIn(month.month)

    TabPage {
        Row(Modifier.fillMaxWidth().padding(top = 6.dp).zIndex(1f), verticalAlignment = Alignment.Top) {
            Text("Money", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f).padding(top = 4.dp))
            Image(Doodles.Cloud, null, Modifier.padding(end = 6.dp).size(80.dp, 56.dp).offset(y = 4.dp))
            CircleButton(Lucide.ReceiptText, "All receipts", { open(Routes.receipts()) })
        }

        MonthBars(months, months.indexOf(month)) { picked = it }

        Kept(month)

        Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            Figure(Lucide.Clock, "Unpaid", month.outstanding, Modifier.weight(1f)) { open(Routes.DUE) }
            Figure(Lucide.Wallet, "Expenses", month.expenses, Modifier.weight(1f)) { open(Routes.expenses(month.month)) }
        }

        if (month.closed) {
            ListCard(listOf(month)) { m ->
                ListRow(
                    "${m.label} is closed", "${m.payments} payments · ${rwf(m.received)} RWF",
                    Lucide.CalendarCheck, onClick = { open(Routes.month(m.month)) }, chevron = true,
                )
            }
        } else if (month.month < books.current.month) ListCard(listOf(month)) { m ->
            ListRow("Close ${m.label}", "Check the totals and lock the month", Lucide.CalendarCheck, onClick = { open(Routes.month(m.month)) }, chevron = true)
        }

        SectionLabel("Recent payments", "View all") { open(Routes.receipts(month = month.month)) }
        ListCard(payments.sortedByDescending { it.receivedOn }.take(5), empty = "No payments yet") { p ->
            PaymentLine(p, brief = true) { open(Routes.receipt(p.id)) }
        }
    }
}

/**
 * A year of candles, latest real month near the right and the next months after it.
 * Each candle's track is the month's rent; it fills up to the share of that rent that was paid,
 * so a month paid in full is a full candle. Past months are black, this month is orange and the
 * months still to come are only a grey track. Tap a past or current month to pick it.
 */
@Composable
private fun MonthBars(months: List<MonthSummary>, picked: Int, onPick: (Int) -> Unit) {
    val shown = months.takeLast(9)
    val skip = months.size - shown.size
    val ahead = (1..(12 - shown.size)).map { shown.last().month.plusMonths(it.toLong()) }
    DhCard(padding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp), spacing = 8.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Rent collected", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(months[picked].label, style = MaterialTheme.typography.labelMedium)
        }
        Row(Modifier.fillMaxWidth().height(118.dp).reveal(), verticalAlignment = Alignment.Bottom) {
            shown.forEachIndexed { j, m ->
                val i = j + skip
                val on = i == picked
                val now = j == shown.lastIndex
                val paid = when {
                    m.expected > 0 -> (m.covered.toFloat() / m.expected).coerceIn(0f, 1f)
                    m.received > 0 -> 1f
                    else -> 0f
                }
                val share by animateFloatAsState(paid, tween(450, easing = EaseInOutCubic), label = "candle")
                Candle(
                    m.short.take(1), share, if (now) Dh.Accent else Dh.Primary, on,
                    Modifier.weight(1f).pressable { onPick(i) }
                        .semantics { selected = on; role = Role.Tab; contentDescription = "${m.label}, ${(paid * 100).toInt()}% of the rent paid" },
                )
            }
            ahead.forEach { m ->
                Candle(m.month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.UK).take(1), 0f, Dh.Primary, false, Modifier.weight(1f))
            }
        }
    }
}

/** One month: a grey track, filled from the bottom by [share], with the month's letter under it. */
@Composable
private fun Candle(letter: String, share: Float, color: Color, on: Boolean, modifier: Modifier) {
    Column(modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
        Box(
            Modifier.weight(1f).width(16.dp).clip(CircleShape).background(Dh.GaugeEmpty),
            contentAlignment = Alignment.BottomCenter,
        ) {
            if (share > 0f) Box(Modifier.fillMaxWidth().fillMaxHeight(share.coerceAtLeast(0.1f)).clip(CircleShape).background(color))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            letter, textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal),
            color = if (on) Dh.Ink else Dh.Muted,
        )
        // A small dot under the month that is picked.
        Box(Modifier.padding(top = 3.dp).size(4.dp).clip(CircleShape).background(if (on) Dh.Ink else Color.Transparent))
    }
}

/** What was kept (rent in minus expenses), and a bar for how much of the month's rent came in. */
@Composable
private fun Kept(month: MonthSummary) {
    val kept = month.received - month.expenses
    val share = if (month.expected > 0) (month.received.toFloat() / month.expected).coerceIn(0f, 1f) else 0f
    val filled by animateFloatAsState(share, tween(600, easing = EaseInOutCubic), label = "collected")
    DhCard(padding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 18.dp), spacing = 0.dp) {
        Text(if (kept >= 0) "Kept" else "Spent more than collected", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(4.dp))
        Money(kotlin.math.abs(kept), size = 34.sp, color = if (kept >= 0) Dh.Ink else Dh.Danger)
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(Dh.GaugeEmpty)) {
                Box(Modifier.fillMaxWidth(filled).fillMaxHeight().clip(CircleShape).background(Dh.Primary))
            }
            Text(
                "${(share * 100).toInt()}% collected", style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(start = 10.dp).semantics { contentDescription = "${(share * 100).toInt()}% of ${rwf(month.expected)} RWF rent collected" },
            )
        }
    }
}

/** Unpaid or Expenses, as a card like Home's. */
@Composable
private fun Figure(icon: ImageVector, label: String, amount: Long, modifier: Modifier, onClick: () -> Unit) {
    DhCard(modifier, onClick = onClick, padding = PaddingValues(15.dp), spacing = 6.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, modifier = Modifier.size(17.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(start = 6.dp).weight(1f))
            Icon(Lucide.ChevronRight, null, tint = Dh.Muted, modifier = Modifier.size(16.dp))
        }
        Money(amount, size = 28.sp, short = true)
    }
}
