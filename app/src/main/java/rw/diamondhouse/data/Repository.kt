package rw.diamondhouse.data

import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import rw.diamondhouse.data.db.AuditEntity
import rw.diamondhouse.data.db.DhDatabase
import rw.diamondhouse.data.db.PayMethod
import rw.diamondhouse.data.db.PaymentEntity
import rw.diamondhouse.domain.Books
import rw.diamondhouse.domain.Records
import rw.diamondhouse.domain.label
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

/** An entry the app refuses to save. The message is shown to the manager. */
class EntryRefused(message: String) : IllegalStateException(message)

class Repository(private val db: DhDatabase) {
    private val dao = db.dao()

    /** The date the app works to: the real date, or 19 January 2027 in sample mode. */
    fun today(): LocalDate = Seed.today ?: LocalDate.now()

    private val records: Flow<Records> = combine(
        combine(dao.rooms(), dao.tenants(), dao.agreements(), dao.agreementRooms(), dao.rentChanges()) { a, b, c, d, e ->
            Records(rooms = a, tenants = b, agreements = c, agreementRooms = d, rentChanges = e)
        },
        combine(dao.payments(), dao.expenses(), dao.repairs(), dao.closedMonths()) { p, x, r, c -> Records(payments = p, expenses = x, repairs = r, closedMonths = c) },
    ) { a, b -> a.copy(payments = b.payments, expenses = b.expenses, repairs = b.repairs, closedMonths = b.closedMonths) }

    /** Recomputed off the main thread whenever any table changes. */
    val books: Flow<Books> = records.map { Books.from(it, today()) }.flowOn(Dispatchers.Default)

    /** Debug builds fill an empty phone with the fictional sample data. Release builds do nothing. */
    suspend fun seedIfEmpty() {
        val seed = Seed.records() ?: return
        db.withTransaction {
            if (dao.tenantCount() > 0) return@withTransaction
            dao.insertRooms(seed.rooms)
            dao.insertTenants(seed.tenants)
            dao.insertAgreements(seed.agreements)
            dao.insertAgreementRooms(seed.agreementRooms)
            dao.insertRentChanges(seed.rentChanges)
            dao.insertPayments(seed.payments)
            dao.insertRepairs(seed.repairs)
            dao.insertExpenses(seed.expenses)
            dao.insertClosedMonths(seed.closedMonths)
        }
    }

    /** Records a payment and gives it the next receipt number. Returns the payment id. */
    suspend fun recordPayment(
        tenantId: Long, amount: Long, receivedOn: LocalDate, method: PayMethod,
        reference: String = "", applyFrom: YearMonth? = null,
    ): Long {
        if (amount <= 0) throw EntryRefused("Enter an amount above 0")
        if (receivedOn.isAfter(today())) throw EntryRefused("The date can't be in the future")
        return db.withTransaction {
            val month = YearMonth.from(receivedOn)
            refuseIfClosed(month)
            val tenant = dao.tenant(tenantId)?.takeIf { !it.archived } ?: throw EntryRefused("This tenant is archived")
            val id = dao.insertPayment(PaymentEntity(0, tenantId, amount, receivedOn, method, reference.trim(), applyFrom))
            dao.updatePayment(dao.payment(id)!!.copy(receiptNo = "DH-" + id.toString().padStart(4, '0')))
            dao.insertAudit(listOf(AuditEntity(at = today(), action = "Payment recorded", detail = "${tenant.name} · ${"%,d".format(Locale.US, amount)} RWF", paymentId = id)))
            id
        }
    }

    /** Reverses a payment. The receipt stays on record, but the money counts in no total. */
    suspend fun reversePayment(paymentId: Long, reason: String) {
        db.withTransaction {
            val p = dao.payment(paymentId) ?: throw EntryRefused("This payment no longer exists")
            if (p.reversed) return@withTransaction
            val month = YearMonth.from(p.receivedOn)
            refuseIfClosed(month)
            dao.updatePayment(p.copy(reversed = true, reversedOn = today(), reversalReason = reason.trim()))
            dao.insertAudit(listOf(AuditEntity(at = today(), action = "Payment reversed", detail = "${p.receiptNo} · ${reason.trim()}", paymentId = p.id)))
        }
    }

    private suspend fun refuseIfClosed(month: YearMonth) {
        if (dao.isClosed(month) > 0) throw EntryRefused("${month.label()} is closed, so it can't be changed")
    }
}
