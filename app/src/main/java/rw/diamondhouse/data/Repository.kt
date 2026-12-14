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
import java.time.LocalDate
import java.time.YearMonth

/** Thrown when an entry would change a month that has been closed. */
class ClosedMonthException(month: YearMonth) : IllegalStateException("$month is closed")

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
        require(amount > 0) { "Amount must be more than 0" }
        return db.withTransaction {
            val month = YearMonth.from(receivedOn)
            if (dao.isClosed(month) > 0) throw ClosedMonthException(month)
            val tenant = requireNotNull(dao.tenant(tenantId)) { "No tenant $tenantId" }
            val id = dao.insertPayment(PaymentEntity(0, tenantId, amount, receivedOn, method, reference.trim(), applyFrom))
            dao.updatePayment(dao.payment(id)!!.copy(receiptNo = "DH-" + id.toString().padStart(4, '0')))
            dao.insertAudit(listOf(AuditEntity(at = today(), action = "Payment recorded", detail = "${tenant.name} · $amount RWF", paymentId = id)))
            id
        }
    }

    /** Reverses a payment. The receipt stays on record, but the money counts in no total. */
    suspend fun reversePayment(paymentId: Long, reason: String) {
        db.withTransaction {
            val p = requireNotNull(dao.payment(paymentId)) { "No payment $paymentId" }
            if (p.reversed) return@withTransaction
            val month = YearMonth.from(p.receivedOn)
            if (dao.isClosed(month) > 0) throw ClosedMonthException(month)
            dao.updatePayment(p.copy(reversed = true, reversedOn = today(), reversalReason = reason.trim()))
            dao.insertAudit(listOf(AuditEntity(at = today(), action = "Payment reversed", detail = "${p.receiptNo} · ${reason.trim()}", paymentId = p.id)))
        }
    }
}
