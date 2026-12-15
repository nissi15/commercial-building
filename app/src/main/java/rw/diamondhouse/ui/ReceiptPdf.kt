package rw.diamondhouse.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import rw.diamondhouse.R
import rw.diamondhouse.domain.Books
import rw.diamondhouse.domain.PaymentRow
import rw.diamondhouse.ui.components.dateText
import rw.diamondhouse.ui.components.rwf
import rw.diamondhouse.ui.theme.Dh
import java.io.File
import kotlin.math.ceil

/** Draws a receipt on one page as wide as A5. The page grows if a payment covered many months. Sizes are in points. */
class ReceiptPdf(context: Context, private val books: Books, private val p: PaymentRow) {
    private val inter = ResourcesCompat.getFont(context, R.font.inter)
    private val tenant = books.tenant(p.tenantId)

    private fun text(size: Float, weight: Int, color: Color) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = inter
        fontVariationSettings = "'wght' $weight"
        textSize = size
        this.color = color.toArgb()
    }

    private val rows: List<Pair<String, String>> = buildList {
        add("Tenant" to p.tenant)
        add("Room" to p.room)
        add("Date received" to dateText(p.receivedOn))
        add("Payment method" to p.method)
        if (p.reference.isNotEmpty()) add("Reference" to p.reference)
        val parts = books.paidTowards(p.id)
        when {
            p.reversed -> add("Applied to" to "Nothing (reversed)")
            parts.size == 1 -> add("Applied to" to parts[0].label)
            else -> parts.forEach { add(it.label to "${rwf(it.amount)} RWF") }
        }
        if (p.reversed && p.reversalReason.isNotEmpty()) add("Reason" to p.reversalReason)
    }

    /** Draws everything and returns the height used. Without a canvas it only measures. */
    fun draw(canvas: Canvas?): Float {
        val right = WIDTH - MARGIN
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f; color = Dh.Muted.copy(alpha = 0.45f).toArgb() }
        var y = MARGIN + 18f

        // Heading, with the diamond from the app.
        canvas?.run {
            save(); rotate(45f, MARGIN + 9f, y - 6f)
            drawRoundRect(MARGIN + 3f, y - 12f, MARGIN + 15f, y, 2f, 2f, Paint(line).apply { strokeWidth = 1.6f; color = Dh.Ink.toArgb() })
            restore()
            drawText("Diamond House", MARGIN + 26f, y, text(18f, 740, Dh.Ink))
            val tag = if (p.reversed) "REVERSED" else "PAID"
            val ink = text(10f, 700, if (p.reversed) Dh.Warn else Dh.Good)
            val w = ink.measureText(tag) + 20f
            drawRoundRect(right - w, y - 16f, right, y + 4f, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = (if (p.reversed) Dh.WarnBg else Dh.GoodBg).toArgb() })
            drawText(tag, right - w + 10f, y - 2.4f, ink)
        }
        y += 44f
        canvas?.drawText("Receipt ${p.receiptNo}", MARGIN, y, text(12f, 450, Dh.Muted))
        y += 40f
        canvas?.run {
            val big = text(34f, 770, Dh.Ink)
            drawText(rwf(p.amount), MARGIN, y, big)
            drawText("RWF", MARGIN + big.measureText(rwf(p.amount)) + 8f, y, text(14f, 600, Dh.Muted))
        }
        y += 24f
        canvas?.drawLine(MARGIN, y, right, y, Paint(line).apply { pathEffect = DashPathEffect(floatArrayOf(4f, 3f), 0f) })
        y += 16f
        rows.forEach { (label, value) -> y = row(canvas, label, value, y, 12f, 600) }
        y += 4f
        canvas?.drawLine(MARGIN, y, right, y, line)
        y += 14f
        val owed = tenant?.balance?.coerceAtLeast(0) ?: 0
        y = row(canvas, "Balance on ${dateText(books.today)}", "${rwf(owed)} RWF", y, 14f, 740)
        val credit = tenant?.credit ?: 0
        if (credit > 0) y = row(canvas, "Paid in advance", "${rwf(credit)} RWF", y, 12f, 600)
        return y + MARGIN
    }

    /** One label and value. A long value wraps instead of running over the label. */
    private fun row(canvas: Canvas?, label: String, value: String, top: Float, size: Float, weight: Int): Float {
        val paint = text(size, weight, Dh.Text)
        val width = (WIDTH - 2 * MARGIN) * 0.56f
        val layout = StaticLayout.Builder.obtain(value, 0, value.length, paint, width.toInt())
            .setAlignment(Layout.Alignment.ALIGN_OPPOSITE).setIncludePad(false).build()
        canvas?.run {
            drawText(label, MARGIN, top + layout.getLineBaseline(0), text(12f, 450, Dh.Muted))
            save(); translate(WIDTH - MARGIN - width.toInt(), top); layout.draw(this); restore()
        }
        return top + layout.height + 11f
    }

    val height: Int get() = maxOf(MIN_HEIGHT, ceil(draw(null)).toInt())

    fun write(file: File) {
        val pdf = PdfDocument()
        try {
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(WIDTH.toInt(), height, 1).create())
            draw(page.canvas)
            pdf.finishPage(page)
            file.outputStream().use(pdf::writeTo)
        } finally {
            pdf.close()
        }
    }

    companion object {
        const val WIDTH = 420f
        const val MIN_HEIGHT = 420
        private const val MARGIN = 36f
    }
}
