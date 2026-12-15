package rw.diamondhouse.ui

import android.net.Uri
import java.time.YearMonth

/** Every place the app can go. Screens call `open(Routes.receipt(45))`. */
object Routes {
    const val HOME = "home"
    const val TENANTS = "tenants"
    const val MONEY = "money"
    const val MORE = "more"

    const val PICK = "pick"
    const val DUE = "due"
    const val STATUS = "status"

    // Patterns, as registered in the NavHost.
    const val PAY = "pay/{id}"
    const val SAVED = "saved/{id}"
    const val RECEIPT = "receipt/{id}"
    const val REVERSE = "reverse/{id}"
    const val TENANT = "tenant/{id}"
    const val STATEMENT = "statement/{id}"
    const val RECEIPTS = "receipts?tenant={tenant}&month={month}"
    const val REMINDERS = "reminders?tenant={tenant}"
    const val SOON = "screen/{title}"

    fun pay(tenantId: Long) = "pay/$tenantId"
    fun saved(paymentId: Long) = "saved/$paymentId"
    fun receipt(paymentId: Long) = "receipt/$paymentId"
    fun reverse(paymentId: Long) = "reverse/$paymentId"
    fun tenant(id: Long) = "tenant/$id"
    fun statement(tenantId: Long) = "statement/$tenantId"
    fun receipts(tenantId: Long? = null, month: YearMonth? = null) =
        "receipts?tenant=${tenantId ?: -1}&month=${month ?: ""}"
    fun reminders(tenantId: Long? = null) = "reminders?tenant=${tenantId ?: -1}"
    /** A screen that is not built yet. */
    fun soon(title: String) = "screen/" + Uri.encode(title)
}
