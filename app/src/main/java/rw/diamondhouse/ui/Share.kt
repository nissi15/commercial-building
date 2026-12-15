package rw.diamondhouse.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import rw.diamondhouse.data.db.Channel
import rw.diamondhouse.domain.Books
import rw.diamondhouse.domain.PaymentRow
import rw.diamondhouse.domain.Reminder
import rw.diamondhouse.ui.components.dateText
import rw.diamondhouse.ui.components.rwf

private val whatsAppPackages = listOf("com.whatsapp", "com.whatsapp.w4b")

private fun Context.tryStart(intent: Intent): Boolean = try {
    startActivity(intent); true
} catch (_: ActivityNotFoundException) {
    false
}

/**
 * Opens WhatsApp or the SMS app with [message] filled in. The manager presses send there.
 * With no usable [phone], the other app asks who to send it to. Returns false if it isn't installed.
 */
fun Context.openMessage(channel: Channel, phone: String, message: String): Boolean {
    val number = Reminder.internationalNumber(phone)
    if (channel == Channel.Sms) {
        return tryStart(
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + (number?.let { "+$it" } ?: ""))).putExtra("sms_body", message),
        )
    }
    return whatsAppPackages.any { app ->
        val intent = if (number != null) Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$number?text=" + Uri.encode(message)))
        else Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, message)
        tryStart(intent.setPackage(app))
    }
}

fun Context.shareText(text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    tryStart(Intent.createChooser(send, "Share receipt"))
}

/** The receipt as a message. */
fun receiptText(books: Books, p: PaymentRow): String = buildList {
    add("Diamond House")
    add("Receipt ${p.receiptNo}" + if (p.reversed) " · REVERSED" else "")
    add("")
    add("${p.tenant} · Room ${p.room}")
    add("Amount: ${rwf(p.amount)} RWF")
    add("Date: ${dateText(p.receivedOn)}")
    add("Method: ${p.method}")
    if (p.reference.isNotEmpty()) add("Reference: ${p.reference}")
    val parts = books.paidTowards(p.id)
    if (parts.size == 1) add("Applied to: ${parts[0].label}")
    else parts.forEach { add("${it.label}: ${rwf(it.amount)} RWF") }
    books.tenant(p.tenantId)?.let { add("Balance due: ${rwf(it.balance.coerceAtLeast(0))} RWF") }
}.joinToString("\n")
