package rw.diamondhouse.ui.screens

import rw.diamondhouse.ui.components.tactile
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.tween
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import kotlinx.coroutines.launch
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import rw.diamondhouse.domain.LeaseState
import rw.diamondhouse.domain.TenantRow
import rw.diamondhouse.ui.Save
import rw.diamondhouse.ui.components.Segmented
import rw.diamondhouse.ui.components.StackedCard
import rw.diamondhouse.ui.components.pressable
import rw.diamondhouse.ui.components.reveal
import rw.diamondhouse.ui.theme.Dh
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import rw.diamondhouse.domain.Books
import rw.diamondhouse.domain.MonthLine
import rw.diamondhouse.domain.PaymentRow
import rw.diamondhouse.domain.RentStatus
import rw.diamondhouse.domain.Statement
import rw.diamondhouse.domain.label
import rw.diamondhouse.ui.Routes
import rw.diamondhouse.ui.components.CircleButton
import rw.diamondhouse.ui.components.DhCard
import rw.diamondhouse.ui.components.ListCard
import rw.diamondhouse.ui.components.ListRow
import rw.diamondhouse.ui.components.Money
import rw.diamondhouse.ui.components.PrimaryButton
import rw.diamondhouse.ui.components.RowDivider
import rw.diamondhouse.ui.components.ScreenTitle
import rw.diamondhouse.ui.components.SectionLabel
import rw.diamondhouse.ui.components.SubPage
import rw.diamondhouse.ui.components.SumRow
import rw.diamondhouse.ui.components.Tag
import rw.diamondhouse.ui.components.dateText
import rw.diamondhouse.ui.components.rwf
import rw.diamondhouse.ui.icons.Lucide

@Composable
fun TenantScreen(
    books: Books, startId: Long, save: Save, back: () -> Unit, open: (String) -> Unit,
    template: String = "", saveTemplate: (String) -> Unit = {},
) {
    // Swiping the card moves to the next or previous tenant in the Tenants list, without leaving the page.
    var tenantId by rememberSaveable { mutableLongStateOf(startId) }
    val t = books.tenant(tenantId) ?: books.tenant(startId) ?: return
    val statement = books.statement(tenantId) ?: return
    val payments = books.paymentsOf(tenantId)
    val context = LocalContext.current
    var agreement by rememberSaveable { mutableStateOf(false) }
    var reminding by rememberSaveable { mutableStateOf(false) }
    var showPayments by rememberSaveable { mutableStateOf(false) }
    SubPage(
        back, endSpace = 110.dp,
        action = { CircleButton(Lucide.Ellipsis, "Tenant details", { open(Routes.details(t.id)) }) },
    ) {
        val order = books.tenants
        val at = order.indexOfFirst { it.id == t.id }
        val before = order.getOrNull(at - 1)
        val after = order.getOrNull(at + 1)
        var forward by remember { mutableStateOf(true) }
        val go: (TenantRow?, Boolean) -> Unit = { to, ahead -> if (to != null) { forward = ahead; tenantId = to.id; showPayments = false } }
        AnimatedContent(
            t.id, label = "tenant card",
            transitionSpec = {
                val way = if (forward) 1 else -1
                (slideInHorizontally(tween(320, easing = EaseInOutCubic)) { it * way } + fadeIn(tween(240))) togetherWith
                    (slideOutHorizontally(tween(320, easing = EaseInOutCubic)) { -it * way } + fadeOut(tween(200)))
            },
        ) { id ->
            val shown = books.tenant(id) ?: t
            TenantCard(
                books, shown, "${order.indexOfFirst { it.id == id } + 1} of ${order.size}",
                canBack = before != null, canNext = after != null,
                previous = { go(before, false) }, next = { go(after, true) },
            )
        }

        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            RoundAction(Lucide.Plus, "Pay", main = true) { open(Routes.pay(t.id)) }
            RoundAction(Lucide.MessageSquareMore, "Remind") { reminding = true }
            if (t.phone.isNotBlank()) RoundAction(Lucide.Phone, "Call") {
                runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${t.phone}"))) }
            } else RoundAction(Lucide.ReceiptText, "Receipts") { open(Routes.receipts(tenantId = t.id)) }
            RoundAction(Lucide.FileText, "Agreement") { agreement = true }
        }

        YearStrip(books, tenantId, statement)

        Segmented(listOf("Months", "Payments"), if (showPayments) 1 else 0, { showPayments = it == 1 })
        if (showPayments) {
            ListCard(payments.take(6), empty = "No payments yet") { p -> PaymentLine(p, showTenant = false) { open(Routes.receipt(p.id)) } }
            if (payments.size > 6) ListCard(listOf("All receipts")) { ListRow(it, icon = Lucide.ReceiptText, onClick = { open(Routes.receipts(tenantId = t.id)) }, chevron = true) }
        } else {
            ListCard(statement.shownMonths(books).take(4), empty = "No rent yet") { MonthRow(books, tenantId, it) }
            ListCard(listOf("See full statement")) { ListRow(it, icon = Lucide.ScrollText, onClick = { open(Routes.statement(t.id)) }, chevron = true) }
        }
    }
    if (agreement) AgreementSheet(books, tenantId, save, { agreement = false }, open)
    if (reminding) ReminderSheet(books, listOf(tenantId), template, saveTemplate) { reminding = false }
}

/** The orange card. Drag it sideways to reach the next tenant; it stretches and springs back at either end. */
@Composable
private fun TenantCard(
    books: Books, t: TenantRow, place: String,
    canBack: Boolean, canNext: Boolean, previous: () -> Unit, next: () -> Unit,
) {
    val statement = books.statement(t.id) ?: return
    val shift = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val reach = with(LocalDensity.current) { 90.dp.toPx() }
    StackedCard(
        Dh.Accent, frame = true,
        padding = PaddingValues(start = 22.dp, end = 22.dp, top = 24.dp, bottom = 26.dp),
        modifier = Modifier
            .graphicsLayer {
                // Moves in an arc: the further it goes sideways, the more it dips and tilts.
                val reachFrac = shift.value / size.width
                translationX = shift.value
                translationY = reachFrac * reachFrac * 60.dp.toPx()
                rotationZ = shift.value / 90f
            }
            .draggable(
                rememberDraggableState { d ->
                    // Past the first or last tenant it only gives a little, like a rubber band.
                    val free = (d < 0 && canNext) || (d > 0 && canBack)
                    scope.launch { shift.snapTo(shift.value + if (free) d else d * 0.3f) }
                },
                Orientation.Horizontal,
                onDragStopped = {
                    when {
                        shift.value < -reach && canNext -> { shift.snapTo(0f); next() }
                        shift.value > reach && canBack -> { shift.snapTo(0f); previous() }
                        else -> shift.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 400f))
                    }
                },
            )
            .semantics {
                customActions = listOfNotNull(
                    CustomAccessibilityAction("Next tenant") { next(); true }.takeIf { canNext },
                    CustomAccessibilityAction("Previous tenant") { previous(); true }.takeIf { canBack },
                )
            },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t.name, style = MaterialTheme.typography.headlineSmall, color = Color.White, modifier = Modifier.weight(1f))
            Text(place, style = MaterialTheme.typography.labelSmall, color = Soft)
        }
        Text("Room ${t.room} · ${rwf(t.monthlyRent)} RWF a month", style = MaterialTheme.typography.bodyMedium, color = Soft)
        Spacer(Modifier.height(34.dp))
        Money(t.balance.coerceAtLeast(0), color = Color.White, unit = Soft)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill(balanceWord(books, t, statement))
            if (t.credit > 0) Pill("${rwf(t.credit)} paid ahead")
            if (books.agreement(t.id)?.endedOn != null) Pill(if (t.state == LeaseState.Ended) "Agreement ended" else "Agreement ending")
        }
    }
}

/** White, a little see-through, for small words on the orange card. */
private val Soft = Color.White.copy(alpha = 0.78f)

@Composable
private fun Pill(text: String) {
    Text(
        text, style = MaterialTheme.typography.labelSmall, color = Color.White,
        modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.2f)).padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

/** "Late · due 5 Jan", "Due 5 Feb" or "All paid", from the oldest month still owed. */
private fun balanceWord(books: Books, t: TenantRow, s: Statement): String {
    if (t.balance <= 0) return "All paid"
    val oldest = s.months.firstOrNull { it.owing > 0 && it.month <= books.current.month }
    val due = oldest?.let { books.dueDate(t.id, it.month) }?.let { dateText(it).substringBeforeLast(' ') }
    return when {
        due == null -> if (t.late) "Late" else "Owed"
        t.late -> "Late · due $due"
        else -> "Due $due"
    }
}

@Composable
private fun RoundAction(icon: ImageVector, label: String, main: Boolean = false, onClick: () -> Unit) {
    Column(
        Modifier.width(72.dp).tactile(onClick, 0.9f).semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(Modifier.size(56.dp).clip(CircleShape).background(if (main) Dh.Primary else Dh.Alt), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = if (main) Color.White else Dh.Primary, modifier = Modifier.size(21.dp))
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = Dh.Text)
    }
}

/** The last 12 months as pills, oldest on the left: black paid, red late, orange due now, grey no rent. */
@Composable
private fun YearStrip(books: Books, tenantId: Long, s: Statement) {
    val now = books.current.month
    val months = (11 downTo 0).map { now.minusMonths(it.toLong()) }
    val lines = s.months.associateBy { it.month }
    val charged = months.mapNotNull { lines[it] }.filter { it.status != RentStatus.NoRent }
    DhCard(padding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Last 12 months", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text("${charged.count { it.status == RentStatus.Paid }} of ${charged.size} paid", style = MaterialTheme.typography.bodyMedium)
        }
        Row(Modifier.fillMaxWidth().reveal(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            months.forEach { m ->
                val line = lines[m]
                val due = books.dueDate(tenantId, m)
                val colour = when {
                    line == null || line.status == RentStatus.NoRent -> Dh.GaugeEmpty
                    line.status == RentStatus.Paid -> Dh.Primary
                    due != null && books.today.isAfter(due) -> Dh.Danger
                    else -> Dh.Accent
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.fillMaxWidth().height(16.dp).clip(CircleShape).background(colour))
                    Text(m.month.name.take(1), style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp))
                }
            }
        }
    }
}

/** One month's rent: what is left to pay, or what was paid. */
@Composable
private fun MonthRow(books: Books, tenantId: Long, line: MonthLine) {
    val due = books.dueDate(tenantId, line.month)
    val ahead = line.month > books.current.month
    val late = line.owing > 0 && due != null && books.today.isAfter(due)
    val (amount, word) = when {
        ahead -> line.covered to "Paid ahead"
        line.status == RentStatus.NoRent -> 0L to "No rent"
        line.status == RentStatus.Paid -> line.charged to "Paid"
        late -> line.owing to "Late"
        line.status == RentStatus.Partial -> line.owing to "Part paid"
        else -> line.owing to "Due"
    }
    ListRow(line.month.label(), due?.let { "Due ${dateText(it)}" }, if (line.owing == 0L) Lucide.Check else Lucide.CalendarDays) {
        Column(horizontalAlignment = Alignment.End) {
            Text(rwf(amount), style = MaterialTheme.typography.titleSmall)
            Text(word, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** A payment in a list. A reversed one is struck through. [brief] leaves out the year and receipt number. */
@Composable
fun PaymentLine(p: PaymentRow, showTenant: Boolean = true, brief: Boolean = false, onClick: () -> Unit) {
    val date = dateText(p.receivedOn)
    ListRow(
        if (showTenant) p.tenant else if (p.reversed) "Payment reversed" else "Payment received",
        "${if (brief) date.substringBeforeLast(' ') else date} · ${p.method}",
        if (p.reversed) Lucide.Undo2 else Lucide.ArrowDownLeft, onClick = onClick,
    ) {
        Column(horizontalAlignment = Alignment.End) {
            Text(
                rwf(p.amount),
                style = MaterialTheme.typography.titleSmall.copy(textDecoration = if (p.reversed) TextDecoration.LineThrough else null),
            )
            val under = if (p.reversed && showTenant) "Reversed" else if (brief) null else p.receiptNo
            if (under != null) Text(under, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun StatementScreen(books: Books, tenantId: Long, back: () -> Unit, open: (String) -> Unit) {
    val t = books.tenant(tenantId) ?: return
    val s = books.statement(tenantId) ?: return
    SubPage(back, bottom = { PrimaryButton("Record payment", { open(Routes.pay(t.id)) }, icon = Lucide.Plus) }) {
        ScreenTitle("Statement", "${t.name} · ${t.room}")
        DhCard(padding = PaddingValues(horizontal = 18.dp, vertical = 14.dp), spacing = 8.dp) {
            if (s.openingDebt > 0) SumRow("Opening debt", "${rwf(s.openingDebt)} RWF")
            if (s.openingCredit > 0) SumRow("Opening credit", "${rwf(s.openingCredit)} RWF")
            SumRow("Rent up to ${books.current.label}", "${rwf(s.charged)} RWF")
            SumRow("Payments", "${rwf(s.paid)} RWF")
            RowDivider()
            SumRow("Amount due", "${rwf(s.due)} RWF", big = true)
            if (s.credit > 0) SumRow("Advance credit", "${rwf(s.credit)} RWF")
        }
        SectionLabel("Rent by month")
        ListCard(s.shownMonths(books), empty = "No rent yet") { MonthRow(books, tenantId, it) }
        SectionLabel("Payments")
        ListCard(books.paymentsOf(tenantId), empty = "No payments yet") { p -> PaymentLine(p, showTenant = false) { open(Routes.receipt(p.id)) } }
    }
}

/** Months so far and any paid ahead, newest first. */
private fun Statement.shownMonths(books: Books) =
    months.filter { it.month <= books.current.month || it.covered > 0 }.sortedByDescending { it.month }
