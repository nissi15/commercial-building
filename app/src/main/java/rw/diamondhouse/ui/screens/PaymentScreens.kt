package rw.diamondhouse.ui.screens

import rw.diamondhouse.ui.components.SlideToConfirm
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import rw.diamondhouse.data.db.PayMethod
import rw.diamondhouse.domain.Books
import rw.diamondhouse.domain.PaymentRow
import rw.diamondhouse.domain.label
import rw.diamondhouse.ui.PaymentDraft
import rw.diamondhouse.ui.Routes
import rw.diamondhouse.ui.components.ButtonStyle
import rw.diamondhouse.ui.components.ChoiceRow
import rw.diamondhouse.ui.components.CircleButton
import rw.diamondhouse.ui.components.DhCard
import rw.diamondhouse.ui.components.FieldRow
import rw.diamondhouse.ui.components.FieldValue
import rw.diamondhouse.ui.components.GroupedDigits
import rw.diamondhouse.ui.components.Money
import rw.diamondhouse.ui.components.Note
import rw.diamondhouse.ui.components.PillButton
import rw.diamondhouse.ui.components.PrimaryButton
import rw.diamondhouse.ui.components.RowDivider
import rw.diamondhouse.ui.components.ScreenTitle
import rw.diamondhouse.ui.components.SubPage
import rw.diamondhouse.ui.components.SumRow
import rw.diamondhouse.ui.components.Tag
import rw.diamondhouse.ui.components.TagTone
import rw.diamondhouse.ui.components.TicketShape
import rw.diamondhouse.ui.components.dateText
import rw.diamondhouse.ui.components.rwf
import rw.diamondhouse.ui.icons.Doodles
import rw.diamondhouse.ui.components.HoldToConfirm
import rw.diamondhouse.ui.icons.Lucide
import rw.diamondhouse.ui.shareReceipt
import rw.diamondhouse.ui.theme.Dh
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

@Composable
fun PickTenantScreen(books: Books, back: () -> Unit, open: (String) -> Unit) {
    SubPage(back, action = { CircleButton(Lucide.Plus, "Add tenant", { open(Routes.newTenant()) }) }) {
        ScreenTitle("Choose tenant", "Record a payment")
        TenantBrowser(books) { open(Routes.pay(it.id)) }
    }
}

@Composable
fun PayScreen(
    books: Books,
    tenantId: Long,
    back: () -> Unit,
    save: (PaymentDraft, onError: (String) -> Unit) -> Unit,
) {
    val t = books.tenant(tenantId) ?: return
    // Starts with what is owed, or a month's rent if nothing is.
    var digits by rememberSaveable { mutableStateOf((t.balance.takeIf { it > 0 } ?: t.monthlyRent).toString()) }
    var method by rememberSaveable { mutableStateOf(PayMethod.MoMo) }
    var dateIso by rememberSaveable { mutableStateOf(books.today.toString()) }
    var applyIso by rememberSaveable { mutableStateOf("") }
    var reference by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var pickDate by rememberSaveable { mutableStateOf(false) }

    val amount = digits.toLongOrNull() ?: 0
    val date = LocalDate.parse(dateIso)
    val applyFrom = applyIso.takeIf { it.isNotEmpty() }?.let(YearMonth::parse)
    val preview = remember(books, amount, dateIso, applyIso) { books.preview(tenantId, amount, date, applyFrom) }

    SubPage(
        back,
        bottom = {
            error?.let { Note(it, error = true) }
            HoldToConfirm("Hold to save payment", {
                error = null
                if (amount <= 0) error = "Enter the amount received"
                else save(PaymentDraft(tenantId, amount, date, method, reference, applyFrom)) { error = it }
            })
        },
    ) {
        ScreenTitle("Record payment", "${t.name} · ${t.room}")

        DhCard(padding = PaddingValues(18.dp), spacing = 0.dp) {
            Text("Amount received", style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.padding(top = 10.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                val style = MaterialTheme.typography.displayLarge
                Box {
                    if (digits.isEmpty()) Text("0", style = style, color = Dh.Muted)
                    BasicTextField(
                        digits,
                        { typed -> digits = typed.filter(Char::isDigit).trimStart('0').take(9); error = null },
                        Modifier.width(IntrinsicSize.Min).widthIn(min = 28.dp).semantics { contentDescription = "Amount received" },
                        textStyle = style, singleLine = true, cursorBrush = SolidColor(Dh.Accent),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        visualTransformation = GroupedDigits,
                    )
                }
                Text("RWF", Modifier.padding(start = 10.dp), style = MaterialTheme.typography.bodyLarge, color = Dh.Muted)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PayMethod.entries.forEach { m ->
                    val icon = when (m) {
                        PayMethod.Cash -> Lucide.Coins
                        PayMethod.MoMo -> Lucide.Smartphone
                        PayMethod.Bank -> Lucide.Landmark
                    }
                    PillButton(m.name, { method = m }, Modifier.weight(1f), icon, on = m == method)
                }
            }
        }

        DhCard(padding = PaddingValues(horizontal = 17.dp, vertical = 3.dp), spacing = 0.dp) {
            FieldRow(Lucide.CalendarDays, "Date", onClick = { pickDate = true }) { FieldValue(dateText(date)) }
            RowDivider()
            ChoiceRow(
                Lucide.Layers, "Apply to", listOf<YearMonth?>(null) + books.applyChoices(tenantId), applyFrom,
                { it?.label() ?: "Oldest unpaid" }, { applyIso = it?.toString() ?: "" },
            )
            RowDivider()
            FieldRow(Lucide.Tag, "Reference") {
                if (reference.isEmpty()) Text("Optional", style = MaterialTheme.typography.bodyLarge, color = Dh.Muted)
                BasicTextField(
                    reference, { reference = it.take(40) },
                    Modifier.fillMaxWidth().semantics { contentDescription = "Reference" },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.End), singleLine = true,
                )
            }
        }

        if (preview != null) {
            DhCard(padding = PaddingValues(horizontal = 18.dp, vertical = 14.dp), spacing = 8.dp) {
                SumRow("Balance due", "${rwf(preview.dueBefore)} RWF")
                if (preview.parts.size > 1) preview.parts.forEach { SumRow(it.label, "${rwf(it.amount)} RWF") }
                RowDivider()
                SumRow("After payment", "${rwf(preview.dueAfter)} RWF", big = true)
                if (preview.creditAfter > 0) SumRow("Advance credit", "${rwf(preview.creditAfter)} RWF")
            }
            if (preview.creditAfter > 0) Note("Money paid ahead stays as credit and covers the coming months.")
        }
        Image(Doodles.Receipt, null, Modifier.padding(start = 4.dp, top = 6.dp).size(64.dp))
    }

    if (pickDate) PaymentDateDialog(books, date, { pickDate = false }) { dateIso = it.toString(); error = null; pickDate = false }
}

/** Only days a payment can be dated: not in the future, and not in a closed month. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaymentDateDialog(books: Books, date: LocalDate, dismiss: () -> Unit, choose: (LocalDate) -> Unit) {
    fun day(millis: Long) = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
    val state = rememberDatePickerState(
        initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        yearRange = books.months.first().month.year..books.today.year,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val d = day(utcTimeMillis)
                return !d.isAfter(books.today) && !books.isClosed(YearMonth.from(d))
            }
        },
    )
    DatePickerDialog(
        onDismissRequest = dismiss,
        confirmButton = { TextButton({ state.selectedDateMillis?.let { choose(day(it)) } ?: dismiss() }) { Text("OK") } },
        dismissButton = { TextButton(dismiss) { Text("Cancel") } },
    ) {
        val closed = books.months.map { it.month }.filter(books::isClosed).maxOrNull()
        DatePicker(
            state, showModeToggle = false,
            title = {
                Text(
                    if (closed == null) "Days after today can't be chosen."
                    else "${closed.label()} is closed. Choose a later day, up to today.",
                    Modifier.padding(start = 24.dp, end = 24.dp, top = 18.dp), style = MaterialTheme.typography.bodyMedium,
                )
            },
        )
    }
}

/** Where the money went: one line for one month, or an amount per month. */
@Composable
private fun PaidTowardsRows(books: Books, p: PaymentRow) {
    val parts = books.paidTowards(p.id)
    when {
        p.reversed -> SumRow("Applied to", "Nothing (reversed)")
        parts.size == 1 -> SumRow("Applied to", parts[0].label)
        else -> parts.forEach { SumRow(it.label, "${rwf(it.amount)} RWF") }
    }
}

@Composable
fun SavedScreen(books: Books, paymentId: Long, done: () -> Unit, open: (String) -> Unit) {
    BackHandler(onBack = done)
    val p = books.payment(paymentId) ?: return
    val t = books.tenant(p.tenantId)
    SubPage(
        done,
        bottom = {
            PrimaryButton("View receipt", { open(Routes.receipt(p.id)) }, icon = Lucide.ReceiptText)
            PrimaryButton("Done", done, style = ButtonStyle.Alt)
        },
    ) {
        Spacer(Modifier.height(36.dp))
        DhCard(Modifier.fillMaxWidth(), padding = PaddingValues(horizontal = 18.dp, vertical = 26.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(42.dp).clip(CircleShape).background(Dh.GoodBg), contentAlignment = Alignment.Center) {
                    Icon(Lucide.Check, null, tint = Dh.Good, modifier = Modifier.size(20.dp))
                }
                Text("Payment saved", style = MaterialTheme.typography.headlineLarge)
                Money(p.amount)
                Text("${p.tenant} · ${p.room}", style = MaterialTheme.typography.bodyMedium)
                Tag(p.receiptNo)
            }
        }
        DhCard(padding = PaddingValues(horizontal = 18.dp, vertical = 14.dp), spacing = 8.dp) {
            PaidTowardsRows(books, p)
            SumRow("Method", p.method)
            SumRow("Remaining balance", "${rwf(t?.balance?.coerceAtLeast(0) ?: 0)} RWF")
            SumRow("Advance credit", "${rwf(t?.credit ?: 0)} RWF")
        }
    }
}

@Composable
fun ReceiptScreen(books: Books, paymentId: Long, back: () -> Unit, open: (String) -> Unit) {
    val p = books.payment(paymentId) ?: return
    val context = LocalContext.current
    val canReverse = !p.reversed && !p.closed
    var failed by remember { mutableStateOf(false) }
    val reverse = { open(Routes.reverse(p.id)) }
    SubPage(
        back,
        action = { if (canReverse) CircleButton(Lucide.Undo2, "Reverse this payment", reverse) },
        bottom = {
            if (failed) Note("The PDF could not be made. Check that the phone has free space.", error = true)
            PrimaryButton("Share receipt", { failed = !context.shareReceipt(books, p) }, icon = Lucide.ArrowUpRight)
            if (canReverse) PrimaryButton("Reverse payment", reverse, icon = Lucide.Undo2, style = ButtonStyle.Alt)
        },
    ) {
        ScreenTitle("Receipt")
        DhCard(padding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 26.dp), spacing = 8.dp, shape = TicketShape) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Lucide.Diamond, null, modifier = Modifier.size(19.dp))
                Text("Diamond House", Modifier.weight(1f).padding(start = 7.dp), style = MaterialTheme.typography.titleMedium)
                if (p.reversed) Tag("Reversed", TagTone.Warn) else Tag("Paid", TagTone.Good)
            }
            Text("${p.receiptNo} · ${dateText(p.receivedOn)}", style = MaterialTheme.typography.bodyMedium)
            Money(p.amount)
            Canvas(Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp)) {
                drawLine(
                    Dh.Muted.copy(alpha = 0.5f), Offset.Zero, Offset(size.width, 0f), 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
                )
            }
            SumRow("Tenant", p.tenant)
            SumRow("Room", p.room)
            SumRow("Payment method", p.method)
            PaidTowardsRows(books, p)
            SumRow("Reference", p.reference.ifEmpty { "—" })
            if (p.reversed && p.reversalReason.isNotEmpty()) SumRow("Reason", p.reversalReason)
            RowDivider()
            SumRow("Current balance", "${rwf(books.tenant(p.tenantId)?.balance?.coerceAtLeast(0) ?: 0)} RWF")
        }
        Note(
            when {
                p.reversed -> "This payment was reversed. The receipt is kept, but it counts in no total."
                p.closed -> "This receipt is in a closed month, so it can't be reversed."
                else -> "Reversing keeps the receipt and puts the balance back."
            },
        )
    }
}

private val reversalReasons = listOf("Wrong tenant", "Duplicate", "Incorrect amount", "Other")

@Composable
fun ReverseScreen(books: Books, paymentId: Long, back: () -> Unit, reverse: (String, onError: (String) -> Unit) -> Unit) {
    val p = books.payment(paymentId) ?: return
    var reason by rememberSaveable { mutableIntStateOf(0) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    SubPage(
        back,
        bottom = {
            error?.let { Note(it, error = true) }
            SlideToConfirm("Slide to reverse", { error = null; reverse(reversalReasons[reason]) { error = it } }, icon = Lucide.Undo2, danger = true)
            PrimaryButton("Cancel", back, style = ButtonStyle.Alt)
        },
    ) {
        ScreenTitle("Reverse payment", p.receiptNo)
        DhCard(padding = PaddingValues(horizontal = 18.dp, vertical = 14.dp), spacing = 8.dp) {
            SumRow("Tenant", p.tenant)
            SumRow("Payment", "${rwf(p.amount)} RWF")
            SumRow("Current balance", "${rwf(books.tenant(p.tenantId)?.balance?.coerceAtLeast(0) ?: 0)} RWF")
            RowDivider()
            SumRow("After reversal", "${rwf(books.dueAfterReversal(p.id))} RWF", big = true)
        }
        DhCard(padding = PaddingValues(horizontal = 17.dp, vertical = 3.dp)) {
            ChoiceRow(Lucide.Undo2, "Reason", reversalReasons.indices.toList(), reason, { reversalReasons[it] }, { reason = it })
        }
        Note("This corrects your records and keeps the original receipt. It does not send any money back.")
    }
}
