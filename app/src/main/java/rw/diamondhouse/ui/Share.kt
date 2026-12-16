package rw.diamondhouse.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import rw.diamondhouse.data.db.Channel
import rw.diamondhouse.data.db.DocumentEntity
import rw.diamondhouse.domain.Books
import rw.diamondhouse.domain.PaymentRow
import rw.diamondhouse.domain.Reminder
import java.io.File
import java.io.IOException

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

/** Makes the receipt PDF and opens the share sheet with it. Returns false if it could not be made. */
fun Context.shareReceipt(books: Books, p: PaymentRow): Boolean {
    val uri = try {
        val file = File(File(cacheDir, "receipts").apply { mkdirs() }, "Receipt ${p.receiptNo}.pdf")
        ReceiptPdf(this, books, p).write(file)
        FileProvider.getUriForFile(this, "$packageName.files", file)
    } catch (_: IOException) {
        return false
    }
    val send = Intent(Intent.ACTION_SEND).setType("application/pdf")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_SUBJECT, "Receipt ${p.receiptNo}")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // The chooser only passes the permission on, and shows a preview, through the clip data.
    send.clipData = ClipData.newRawUri("Receipt ${p.receiptNo}", uri)
    return tryStart(Intent.createChooser(send, "Share receipt").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
}

private fun Context.sharedUri(d: DocumentEntity, file: File): Uri {
    val ending = file.extension.takeIf { it.isNotEmpty() && !d.name.endsWith(".$it", true) }?.let { ".$it" }.orEmpty()
    return FileProvider.getUriForFile(this, "$packageName.files", file, d.name.replace('/', '-') + ending)
}

/** Opens the file in another app. Returns false if no app on the phone can. */
fun Context.openDocument(d: DocumentEntity, file: File): Boolean = tryStart(
    Intent(Intent.ACTION_VIEW).setDataAndType(sharedUri(d, file), d.type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
)

fun Context.shareDocument(d: DocumentEntity, file: File): Boolean {
    val uri = sharedUri(d, file)
    val send = Intent(Intent.ACTION_SEND).setType(d.type).putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_SUBJECT, d.name)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(d.name, uri)
    return tryStart(Intent.createChooser(send, "Share document").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
}
