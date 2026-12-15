package rw.diamondhouse.ui.screens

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
fun TenantScreen(books: Books, tenantId: Long, back: () -> Unit, open: (String) -> Unit) {
    val t = books.tenant(tenantId) ?: return
    val statement = books.statement(tenantId) ?: return
    val payments = books.paymentsOf(tenantId)
    SubPage(
        back, endSpace = 110.dp,
        action = { CircleButton(Lucide.Ellipsis, "Tenant details", { open(Routes.details(t.id)) }) },
    ) {
        DhCard(padding = PaddingValues(18.dp), spacing = 11.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tag("Room ${t.room}", icon = Lucide.DoorClosed)
                if (books.agreement(t.id)?.endedOn != null) LeaseTag(books, t)
            }
            Column {
                Text(t.name, style = MaterialTheme.typography.headlineLarge)
                Text("Monthly rent · ${rwf(t.monthlyRent)} RWF", style = MaterialTheme.typography.bodyMedium)
            }
            RowDivider()
            Column {
                Money(t.balance.coerceAtLeast(0))
                Text(if (t.balance > 0 && t.late) "Balance due · late" else "Balance due", style = MaterialTheme.typography.bodyMedium)
            }
            if (t.credit > 0) SumRow("Advance credit", "${rwf(t.credit)} RWF")
            PrimaryButton("Record payment", { open(Routes.pay(t.id)) }, icon = Lucide.Plus)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            Action(Lucide.MessageSquareMore, "Remind", Modifier.weight(1f)) { open(Routes.reminders(t.id)) }
            Action(Lucide.ReceiptText, "Receipts", Modifier.weight(1f)) { open(Routes.receipts(tenantId = t.id)) }
        }

        SectionLabel("Rent by month", "Statement") { open(Routes.statement(t.id)) }
        ListCard(statement.shownMonths(books).take(6), empty = "No rent yet") { MonthRow(books, tenantId, it) }

        SectionLabel("Payments", if (payments.size > 3) "View all" else null) { open(Routes.receipts(tenantId = t.id)) }
        ListCard(payments.take(3), empty = "No payments yet") { p -> PaymentLine(p, showTenant = false) { open(Routes.receipt(p.id)) } }

        ListCard(listOf("View agreement")) { ListRow(it, icon = Lucide.FileText, onClick = { open(Routes.agreement(t.id)) }, chevron = true) }
    }
}

/** Months so far and any paid ahead, newest first. */
private fun Statement.shownMonths(books: Books) =
    months.filter { it.month <= books.current.month || it.covered > 0 }.sortedByDescending { it.month }

@Composable
private fun Action(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    DhCard(modifier, onClick = onClick) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, null, modifier = Modifier.size(21.dp))
            Text(label, style = MaterialTheme.typography.bodyLarge)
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
