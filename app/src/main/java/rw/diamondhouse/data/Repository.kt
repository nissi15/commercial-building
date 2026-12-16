package rw.diamondhouse.data

import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import rw.diamondhouse.data.db.AgreementEntity
import rw.diamondhouse.data.db.AgreementRoomEntity
import rw.diamondhouse.data.db.AuditEntity
import rw.diamondhouse.data.db.ClosedMonthEntity
import rw.diamondhouse.data.db.DhDatabase
import rw.diamondhouse.data.db.DocumentEntity
import rw.diamondhouse.data.db.DocumentKind
import rw.diamondhouse.data.db.ExpenseEntity
import rw.diamondhouse.data.db.PayMethod
import rw.diamondhouse.data.db.PaymentEntity
import rw.diamondhouse.data.db.Priority
import rw.diamondhouse.data.db.RentChangeEntity
import rw.diamondhouse.data.db.RentChangeKind
import rw.diamondhouse.data.db.RepairEntity
import rw.diamondhouse.data.db.RepairStatus
import rw.diamondhouse.data.db.RoomEntity
import rw.diamondhouse.data.db.TenantEntity
import rw.diamondhouse.domain.Books
import rw.diamondhouse.domain.Records
import rw.diamondhouse.domain.Rooms
import rw.diamondhouse.domain.TenantDraft
import rw.diamondhouse.domain.label
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

/** An entry the app refuses to save. The message is shown to the manager. */
class EntryRefused(message: String) : IllegalStateException(message)

@OptIn(ExperimentalCoroutinesApi::class)
class Repository(private val db: DhDatabase, private val settings: Settings) {
    private val dao = db.dao()

    /** The date the app works to: the real date, or 19 January 2027 in sample mode. */
    fun today(): LocalDate = Seed.today?.takeIf { settings.sampleMode.value } ?: LocalDate.now()

    private val records: Flow<Records> = combine(
        combine(dao.rooms(), dao.tenants(), dao.agreements(), dao.agreementRooms(), dao.rentChanges()) { a, b, c, d, e ->
            Records(rooms = a, tenants = b, agreements = c, agreementRooms = d, rentChanges = e)
        },
        combine(dao.payments(), dao.expenses(), dao.repairs(), dao.closedMonths()) { p, x, r, c -> Records(payments = p, expenses = x, repairs = r, closedMonths = c) },
        combine(dao.audit(), dao.documents()) { a, d -> Records(audit = a, documents = d) },
    ) { a, b, c ->
        a.copy(payments = b.payments, expenses = b.expenses, repairs = b.repairs, closedMonths = b.closedMonths, audit = c.audit, documents = c.documents)
    }

    /** Recomputed off the main thread whenever any table changes. */
    val books: Flow<Books> = combine(records, dates()) { r, day -> Books.from(r, day) }.flowOn(Dispatchers.Default)

    /** The date, and again whenever it changes: an app left open overnight must move on to the new day. */
    private fun dates(): Flow<LocalDate> = settings.sampleMode.flatMapLatest {
        flow { while (true) { emit(today()); delay(60_000) } }
    }.distinctUntilChanged()

    /** Debug builds fill an empty phone with the fictional sample data. Release builds do nothing. */
    suspend fun seedIfEmpty() {
        if (!settings.sampleMode.value) return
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

    // --- Online backup ---

    /** Emits after every change to any table. */
    val changes: Flow<Unit> = records.map { }

    suspend fun copyOut(): BuildingCopy = db.copyOut()

    /** Puts a copy from the online backup in place of everything on this phone. */
    suspend fun replaceWith(json: String) {
        val sample = settings.sampleMode.value
        try {
            db.withTransaction {
                db.copyIn(json)
                if (sample) settings.setSampleMode(false)
            }
        } catch (e: Throwable) {
            // Nothing was saved, so the sample building is still there.
            if (sample) settings.setSampleMode(true)
            throw e
        }
    }

    // --- Tenants and rooms ---

    suspend fun addTenant(d: TenantDraft): Long = db.withTransaction { insert(d) }

    /**
     * Adds every tenant in one go, or none at all. [vacantRooms] are added without a tenant.
     * With [replaceSample] the made-up building is removed first and the app moves to the real date.
     */
    suspend fun importTenants(tenants: List<TenantDraft>, vacantRooms: List<String>, replaceSample: Boolean) {
        if (replaceSample) check(settings.sampleMode.value) { "Only the sample building can be replaced" }
        try {
            db.withTransaction {
                if (replaceSample) {
                    db.eraseBuilding()
                    settings.setSampleMode(false)
                }
                tenants.forEach { insert(it, audit = false) }
                addMissingRooms(vacantRooms)
                note(if (tenants.isEmpty()) "Building started" else "Tenants imported", "${tenants.size} tenants")
            }
        } catch (e: Throwable) {
            // Nothing was saved, so the sample building is still there.
            if (replaceSample) settings.setSampleMode(true)
            throw e
        }
    }

    private suspend fun insert(d: TenantDraft, audit: Boolean = true): Long {
        d.problem()?.let { throw EntryRefused(it) }
        refuseIfClosedSince(YearMonth.from(d.start))
        val rooms = asWritten(d.roomCodes)
        refuseIfTaken(rooms, except = 0, from = maxOf(d.start, today()))
        val id = dao.insertTenant(
            TenantEntity(0, d.name.trim(), d.contact.trim(), d.phone.trim(), d.channel, tin = d.tin.trim(), otherPhone = d.otherPhone.trim()),
        )
        val agreement = dao.insertAgreement(
            AgreementEntity(0, id, d.rent!!, d.dueDay!!, d.start, d.end, openingDebt = d.openingDebt, openingCredit = d.openingCredit),
        )
        addMissingRooms(rooms)
        dao.insertAgreementRooms(rooms.map { AgreementRoomEntity(agreement, it) })
        if (audit) note("Tenant added", "${d.name.trim()} · ${rooms.joinToString(", ")}")
        return id
    }

    /** Saves contact details, rooms, due day, start date and opening balance. Rent has its own screen. */
    suspend fun editTenant(tenantId: Long, d: TenantDraft) {
        d.problem()?.let { throw EntryRefused(it) }
        db.withTransaction {
            val tenant = dao.tenant(tenantId) ?: throw EntryRefused("This tenant no longer exists")
            val a = agreement(tenantId)
            if (d.start != a.start || d.openingDebt != a.openingDebt || d.openingCredit != a.openingCredit) {
                refuseIfClosedSince(YearMonth.from(minOf(d.start, a.start)))
            }
            val old = dao.roomsOf(a.id)
            val rooms = asWritten(d.roomCodes)
            if (a.endedOn == null || a.endedOn >= today()) refuseIfTaken(rooms - old.toSet(), tenantId, today())
            dao.updateTenant(
                tenant.copy(
                    name = d.name.trim(), contactName = d.contact.trim(), phone = d.phone.trim(), otherPhone = d.otherPhone.trim(),
                    tin = d.tin.trim(), channel = d.channel,
                ),
            )
            dao.updateAgreement(a.copy(dueDay = d.dueDay!!, start = d.start, openingDebt = d.openingDebt, openingCredit = d.openingCredit))
            if (old.toSet() != rooms.toSet()) {
                addMissingRooms(rooms)
                dao.clearRoomsOf(a.id)
                dao.insertAgreementRooms(rooms.map { AgreementRoomEntity(a.id, it) })
            }
            note("Tenant edited", d.name.trim())
        }
    }

    /** Hides a tenant who has left. Receipts stay. Ends the agreement today if it is still running. */
    suspend fun archiveTenant(tenantId: Long) {
        val (due, credit) = books.first().afterEnding(tenantId, today())
        if (due > 0) throw EntryRefused("This tenant still owes ${money(due)} RWF")
        if (credit > 0) throw EntryRefused("This tenant has ${money(credit)} RWF paid ahead. Settle it first")
        db.withTransaction {
            val tenant = dao.tenant(tenantId) ?: return@withTransaction
            val a = agreement(tenantId)
            if (a.endedOn == null || a.endedOn > today()) dao.updateAgreement(a.copy(endedOn = today()))
            dao.updateTenant(tenant.copy(archived = true))
            note("Tenant archived", tenant.name)
        }
    }

    suspend fun restoreTenant(tenantId: Long) = db.withTransaction {
        val tenant = dao.tenant(tenantId) ?: return@withTransaction
        dao.updateTenant(tenant.copy(archived = false))
        note("Tenant restored", tenant.name)
    }

    suspend fun addRoom(code: String) {
        val typed = Rooms.tidy(code)
        if (typed.isEmpty()) throw EntryRefused("Enter the room")
        if (',' in typed || ';' in typed) throw EntryRefused("Add one room at a time")
        db.withTransaction {
            val known = dao.roomCodes()
            val room = Rooms.asWritten(typed, known)
            if (room in known) throw EntryRefused("Room $room already exists")
            dao.insertRooms(listOf(RoomEntity(room)))
            note("Room added", room)
        }
    }

    /** Only a room no tenant has, now or before, so it can undo a typing mistake but not erase history. */
    suspend fun removeRoom(code: String) = db.withTransaction {
        if (dao.roomUses(code) > 0) throw EntryRefused("Room $code has been rented, so it stays in the records")
        dao.deleteRoom(code)
        note("Room removed", code)
    }

    // --- Agreements ---

    suspend fun changeRent(tenantId: Long, month: YearMonth, kind: RentChangeKind, amount: Long, reason: String) {
        if (reason.isBlank()) throw EntryRefused("Enter a reason")
        val b = books.first()
        db.withTransaction {
            val a = agreement(tenantId)
            if (month < YearMonth.from(a.start) || month > YearMonth.from(a.lastDay)) throw EntryRefused("The agreement doesn't cover ${month.label()}")
            refuseIfClosedSince(month)
            val rent = b.rentAt(tenantId, month)
            when (kind) {
                RentChangeKind.NewRent -> if (amount <= 0) throw EntryRefused("Enter the new rent")
                RentChangeKind.Discount -> if (amount <= 0 || amount > rent) throw EntryRefused("Enter a discount up to ${money(rent)} RWF")
                RentChangeKind.Pause -> if (b.isPaused(tenantId, month)) throw EntryRefused("Rent is already paused in ${month.label()}")
                RentChangeKind.Resume -> if (!b.isPaused(tenantId, month)) throw EntryRefused("Rent isn't paused in ${month.label()}")
                RentChangeKind.Waive -> Unit
            }
            val kept = if (kind == RentChangeKind.NewRent || kind == RentChangeKind.Discount) amount else 0
            dao.insertRentChanges(listOf(RentChangeEntity(0, tenantId, month, kind, kept, reason.trim())))
            note("Rent changed", "${dao.tenant(tenantId)?.name} · ${month.label()} · ${reason.trim()}")
        }
    }

    suspend fun removeRentChange(id: Long) = db.withTransaction {
        val change = dao.rentChange(id) ?: return@withTransaction
        refuseIfClosedSince(change.month)
        dao.deleteRentChange(id)
        note("Rent change removed", "${dao.tenant(change.tenantId)?.name} · ${change.month.label()} · ${change.reason}")
    }

    /**
     * Moves the end date. If the agreement had already run out, rent starts again in [rentFrom],
     * and the months between are kept free of rent.
     */
    suspend fun renew(tenantId: Long, end: LocalDate, rentFrom: YearMonth) = db.withTransaction {
        val a = agreement(tenantId)
        if (end <= a.lastDay) throw EntryRefused("Choose a date after the current end date")
        val next = YearMonth.from(a.lastDay).plusMonths(1)
        if (rentFrom > next && rentFrom > YearMonth.from(end)) throw EntryRefused("The new end date is before rent starts again")
        refuseIfClosedSince(maxOf(rentFrom, next))
        refuseIfTaken(dao.roomsOf(a.id), tenantId, today())
        dao.updateAgreement(a.copy(end = end, endedOn = null))
        if (rentFrom > next) {
            dao.insertRentChanges(
                listOf(
                    RentChangeEntity(0, tenantId, next, RentChangeKind.Pause, reason = "No agreement"),
                    RentChangeEntity(0, tenantId, rentFrom, RentChangeKind.Resume, reason = "Agreement renewed"),
                ),
            )
        }
        note("Agreement renewed", "${dao.tenant(tenantId)?.name} · was ${a.lastDay}, now $end")
    }

    /** The last day's month is still charged in full. Nothing is charged after it. */
    suspend fun endAgreement(tenantId: Long, lastDay: LocalDate) = db.withTransaction {
        val a = agreement(tenantId)
        if (lastDay < a.start) throw EntryRefused("The last day is before the agreement started")
        if (lastDay > a.end) throw EntryRefused("The last day is after the agreement's end date")
        refuseIfClosedSince(YearMonth.from(lastDay).plusMonths(1))
        dao.updateAgreement(a.copy(endedOn = lastDay))
        note("Agreement ended", "${dao.tenant(tenantId)?.name} · last day $lastDay")
    }

    /** Puts back the end date an agreement had before it was ended. Rent carries on from the month after the last day. */
    suspend fun undoEnding(tenantId: Long) = db.withTransaction {
        val a = agreement(tenantId)
        val lastDay = a.endedOn ?: return@withTransaction
        refuseIfClosedSince(YearMonth.from(lastDay).plusMonths(1))
        refuseIfTaken(dao.roomsOf(a.id), tenantId, today())
        dao.updateAgreement(a.copy(endedOn = null))
        note("Ending undone", "${dao.tenant(tenantId)?.name} · ends ${a.end}")
    }

    // --- Expenses ---

    /** Adds an expense, or changes the one with this [ExpenseEntity.id]. Its link to a repair is kept. */
    suspend fun saveExpense(e: ExpenseEntity) {
        if (e.name.isBlank()) throw EntryRefused("Enter what it was for")
        if (e.amount <= 0) throw EntryRefused("Enter an amount above 0")
        if (e.spentOn > today()) throw EntryRefused("The date can't be in the future")
        db.withTransaction {
            refuseIfLocked(YearMonth.from(e.spentOn))
            val tidy = e.copy(name = e.name.trim(), reference = e.reference.trim())
            if (e.id == 0L) dao.insertExpenses(listOf(tidy)) else {
                val old = dao.expense(e.id) ?: throw EntryRefused("This expense no longer exists")
                refuseIfLocked(YearMonth.from(old.spentOn))
                dao.updateExpense(tidy.copy(repairId = old.repairId))
                if (old.amount != e.amount) {
                    note("Expense changed", "${tidy.name} · was ${money(old.amount)}, now ${money(e.amount)} RWF")
                    return@withTransaction
                }
            }
            note(if (e.id == 0L) "Expense added" else "Expense changed", "${tidy.name} · ${money(e.amount)} RWF")
        }
    }

    /** For one entered by mistake. What it was stays in Activity history. */
    suspend fun removeExpense(id: Long) = db.withTransaction {
        val e = dao.expense(id) ?: return@withTransaction
        refuseIfLocked(YearMonth.from(e.spentOn))
        dao.deleteExpense(id)
        note("Expense removed", "${e.name} · ${money(e.amount)} RWF · ${e.spentOn}")
    }

    // --- Maintenance ---

    /** Adds a repair, or changes what it says. Its progress is kept. */
    suspend fun saveRepair(id: Long, title: String, area: String, priority: Priority, detail: String) {
        if (title.isBlank()) throw EntryRefused("Enter what needs fixing")
        db.withTransaction {
            if (id == 0L) dao.insertRepairs(listOf(RepairEntity(0, title.trim(), area, priority, RepairStatus.Open, today(), detail.trim())))
            else dao.updateRepair(repair(id).copy(title = title.trim(), area = area, priority = priority, detail = detail.trim()))
            note(if (id == 0L) "Repair reported" else "Repair changed", "${title.trim()} · $area")
        }
    }

    suspend fun startRepair(id: Long) = db.withTransaction {
        val r = repair(id)
        if (r.status != RepairStatus.Open) return@withTransaction
        dao.updateRepair(r.copy(status = RepairStatus.InProgress))
        note("Repair started", "${r.title} · ${r.area}")
    }

    /** A [cost] is added to this month's expenses, once for each repair. */
    suspend fun completeRepair(id: Long, cost: Long) = db.withTransaction {
        val r = repair(id)
        if (r.status == RepairStatus.Complete) return@withTransaction
        dao.updateRepair(r.copy(status = RepairStatus.Complete, completedOn = today()))
        note("Repair completed", "${r.title} · ${r.area}")
        if (cost > 0 && dao.costsOf(id) == 0) {
            dao.insertExpenses(listOf(ExpenseEntity(0, r.title, "Repairs", r.area, today(), cost, repairId = id)))
            note("Expense added", "${r.title} · ${money(cost)} RWF")
        }
    }

    suspend fun reopenRepair(id: Long) = db.withTransaction {
        val r = repair(id)
        if (r.status != RepairStatus.Complete) return@withTransaction
        dao.updateRepair(r.copy(status = RepairStatus.Open, completedOn = null))
        note("Repair opened again", "${r.title} · ${r.area}")
    }

    private suspend fun repair(id: Long) = dao.repair(id) ?: throw EntryRefused("This repair no longer exists")

    // --- Documents ---

    suspend fun addDocument(name: String, kind: DocumentKind, tenantId: Long?, kept: KeptFile) {
        if (name.isBlank()) throw EntryRefused("Enter a name")
        db.withTransaction {
            dao.insertDocument(DocumentEntity(0, name.trim(), kind, tenantId, today(), kept.file, kept.type))
            note("Document added", listOfNotNull(name.trim(), tenantId?.let { dao.tenant(it)?.name }).joinToString(" · "))
        }
    }

    suspend fun removeDocument(id: Long) = db.withTransaction {
        val d = dao.document(id) ?: return@withTransaction
        dao.deleteDocument(id)
        note("Document removed", d.name)
    }

    // --- Months ---

    /** Locks a finished month. Months close in order, so nothing earlier can change under a closed one. */
    suspend fun closeMonth(month: YearMonth) {
        if (month >= YearMonth.from(today())) throw EntryRefused("${month.label()} isn't over yet")
        val next = books.first().nextToClose?.month
        if (next != month) throw EntryRefused(if (next == null || next > month) "${month.label()} is already closed" else "Close ${next.label()} first")
        db.withTransaction {
            dao.insertClosedMonths(listOf(ClosedMonthEntity(month, today())))
            note("Month closed", month.label())
        }
    }

    private suspend fun agreement(tenantId: Long): AgreementEntity =
        dao.agreementOf(tenantId) ?: throw EntryRefused("This tenant has no agreement")

    /** Typing A4 when the building already has A04 means that room, not a second one. */
    private suspend fun asWritten(codes: List<String>): List<String> {
        val known = dao.roomCodes()
        return codes.map { Rooms.asWritten(it, known) }.distinct()
    }

    private suspend fun addMissingRooms(codes: List<String>) =
        dao.insertRooms((asWritten(codes).distinctBy(Rooms::key) - dao.roomCodes().toSet()).map { RoomEntity(it) })

    private suspend fun refuseIfTaken(codes: List<String>, except: Long, from: LocalDate) = codes.forEach { code ->
        dao.roomTakenBy(code, except, from)?.let { throw EntryRefused("Room $code is already rented by $it") }
    }

    private suspend fun note(action: String, detail: String) =
        dao.insertAudit(listOf(AuditEntity(at = today(), action = action, detail = detail)))

    private fun money(n: Long) = "%,d".format(Locale.US, n)

    /** For changes that carry on into later months. */
    private suspend fun refuseIfClosedSince(month: YearMonth) {
        val last = dao.lastClosed() ?: return
        if (last >= month) throw EntryRefused("${last.label()} is closed. This can start from ${last.plusMonths(1).label()}")
    }

    /** For a date that can be before the app's first month: anything up to the last closed month is locked. */
    private suspend fun refuseIfLocked(month: YearMonth) {
        val last = dao.lastClosed() ?: return
        if (last >= month) throw EntryRefused("${month.label()} is closed, so it can't be changed")
    }

    private suspend fun refuseIfClosed(month: YearMonth) {
        if (dao.isClosed(month) > 0) throw EntryRefused("${month.label()} is closed, so it can't be changed")
    }
}
