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
    const val NEW_TENANT = "newTenant?room={room}"
    const val DETAILS = "details/{id}"
    const val EDIT_TENANT = "editTenant/{id}"
    const val ARCHIVE = "archive/{id}"
    const val AGREEMENTS = "agreements"
    const val AGREEMENT = "agreement/{id}"
    const val CHANGE_RENT = "changeRent/{id}"
    const val RENEW = "renew/{id}"
    const val END_AGREEMENT = "endAgreement/{id}"
    const val AGREEMENT_ENDED = "agreementEnded/{id}"
    const val ROOMS = "rooms?vacant={vacant}"
    const val ROOM = "room/{code}"
    const val NEW_ROOM = "newRoom"
    const val MONTH = "month/{month}"
    const val IMPORT = "import"
    const val ACCOUNT = "account"
    const val SIGN_IN = "signIn"
    const val BACKUP = "backup"
    const val RESTORE = "restore/{id}"
    const val IMPORT_REVIEW = "importReview"

    fun pay(tenantId: Long) = "pay/$tenantId"
    fun saved(paymentId: Long) = "saved/$paymentId"
    fun receipt(paymentId: Long) = "receipt/$paymentId"
    fun reverse(paymentId: Long) = "reverse/$paymentId"
    fun tenant(id: Long) = "tenant/$id"
    fun statement(tenantId: Long) = "statement/$tenantId"
    fun receipts(tenantId: Long? = null, month: YearMonth? = null) =
        "receipts?tenant=${tenantId ?: -1}&month=${month ?: ""}"
    fun reminders(tenantId: Long? = null) = "reminders?tenant=${tenantId ?: -1}"
    fun newTenant(room: String = "") = "newTenant?room=" + Uri.encode(room)
    fun details(id: Long) = "details/$id"
    fun editTenant(id: Long) = "editTenant/$id"
    fun archive(id: Long) = "archive/$id"
    fun agreement(tenantId: Long) = "agreement/$tenantId"
    fun changeRent(tenantId: Long) = "changeRent/$tenantId"
    fun renew(tenantId: Long) = "renew/$tenantId"
    fun endAgreement(tenantId: Long) = "endAgreement/$tenantId"
    fun agreementEnded(tenantId: Long) = "agreementEnded/$tenantId"
    fun rooms(vacantOnly: Boolean = false) = "rooms?vacant=$vacantOnly"
    fun room(code: String) = "room/" + Uri.encode(code)
    fun month(month: YearMonth) = "month/$month"
    fun restore(revision: Long) = "restore/$revision"
    /** A screen that is not built yet. */
    fun soon(title: String) = "screen/" + Uri.encode(title)
}
