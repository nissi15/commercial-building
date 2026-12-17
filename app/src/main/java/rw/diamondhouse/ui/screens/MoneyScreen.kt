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

        if (payments.isNotEmpty()) PaidWith(payments)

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

        SectionLabel("Payments", "View all") { open(Routes.receipts(month = month.month)) }
        if (payments.isEmpty()) ListCard(emptyList<PaymentRow>(), empty = "No payments yet") {}
        // Grouped by day, newest first: "Today", "Yesterday", then "15 Jan".
        payments.sortedByDescending { it.receivedOn }.take(8).groupBy { it.receivedOn }.forEach { (day, list) ->
            Text(
                when (day) {
                    books.today -> "Today"
                    books.today.minusDays(1) -> "Yesterday"
                    else -> dateText(day).substringBeforeLast(' ')
                },
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 4.dp, top = 2.dp),
            )
            ListCard(list) { p -> PaymentLine(p, brief = true) { open(Routes.receipt(p.id)) } }
        }
    }
}

/** Up to 12 thin bars, latest on the right. Tap one to pick its month; the picked one is black. */
@Composable
private fun MonthBars(months: List<MonthSummary>, picked: Int, onPick: (Int) -> Unit) {
    val slots = maxOf(months.size, 6)
    val max = months.maxOf { maxOf(it.received, it.expected) }.coerceAtLeast(1).toFloat()
    DhCard(padding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp), spacing = 8.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Rent collected", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(months[picked].label, style = MaterialTheme.typography.labelMedium)
        }
        Row(Modifier.fillMaxWidth().height(118.dp).reveal(), verticalAlignment = Alignment.Bottom) {
            repeat(slots - months.size) { Spacer(Modifier.weight(1f)) }
            months.forEachIndexed { i, m ->
                val on = i == picked
                val share by animateFloatAsState((m.received / max).coerceIn(0.04f, 1f), tween(450, easing = EaseInOutCubic), label = "bar")
                Column(
                    Modifier.weight(1f).fillMaxHeight().pressable { onPick(i) }
                        .semantics { selected = on; role = Role.Tab; contentDescription = "${m.label}, ${rwf(m.received)} RWF" },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom,
                ) {
                    Box(
                        Modifier.fillMaxHeight(share * 0.82f).width(16.dp)
                            .clip(CircleShape).background(if (on) Dh.Primary else Color(0xFFD5D6DB)),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        m.short.take(1), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = if (on) Dh.Ink else Dh.Muted,
                    )
                }
            }
        }
    }
}

/** Rent collected minus expenses, and how much of the month's rent has come in. */
@Composable
private fun Kept(month: MonthSummary) {
    val kept = month.received - month.expenses
    val share = if (month.expected > 0) (month.received.toFloat() / month.expected).coerceIn(0f, 1f) else 0f
    val filled by animateFloatAsState(share, tween(600, easing = EaseInOutCubic), label = "collected")
    DhCard(padding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 18.dp), spacing = 0.dp) {
        Text(if (kept >= 0) "Kept in ${month.label}" else "Spent more than collected", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(6.dp))
        Money(kotlin.math.abs(kept), size = 34.sp, color = if (kept >= 0) Dh.Ink else Dh.Danger)
        Text(
            "${rwfShort(month.received)} collected · ${rwfShort(month.expenses)} spent",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), modifier = Modifier.padding(top = 2.dp),
        )
        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Dh.GaugeEmpty)) {
            Box(Modifier.fillMaxWidth(filled).fillMaxHeight().clip(CircleShape).background(Dh.Primary))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "${(share * 100).toInt()}% of ${rwfShort(month.expected)} rent collected",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
        )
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

private val methodShades = listOf(Dh.Primary, Color(0xFF8E8E96), Color(0xFFD5D6DB), Color(0xFFEDEDF0))

/** One bar split by payment method, biggest first, with the amounts under it. */
@Composable
private fun PaidWith(payments: List<PaymentRow>) {
    val byMethod = payments.groupBy { it.method }.mapValues { (_, l) -> l.sumOf { it.amount } }
        .entries.sortedByDescending { it.value }
    val total = byMethod.sumOf { it.value }.coerceAtLeast(1).toFloat()
    DhCard(padding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 14.dp), spacing = 12.dp) {
        Text("How it was paid", style = MaterialTheme.typography.bodyMedium)
        Row(Modifier.fillMaxWidth().height(12.dp).reveal(100), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            byMethod.forEachIndexed { i, (_, amount) ->
                Box(Modifier.weight((amount / total).coerceAtLeast(0.02f)).fillMaxHeight().clip(CircleShape).background(methodShades[i % methodShades.size]))
            }
        }
        byMethod.forEachIndexed { i, (method, amount) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(methodShades[i % methodShades.size]))
                Text(method, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 9.dp).weight(1f))
                Text("${(amount / total * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = 12.dp))
                Text(rwf(amount), style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}
