package rw.diamondhouse.data

import rw.diamondhouse.data.db.AgreementEntity
import rw.diamondhouse.data.db.AgreementRoomEntity
import rw.diamondhouse.data.db.Channel
import rw.diamondhouse.data.db.ClosedMonthEntity
import rw.diamondhouse.data.db.ExpenseEntity
import rw.diamondhouse.data.db.PayMethod
import rw.diamondhouse.data.db.PaymentEntity
import rw.diamondhouse.data.db.Priority
import rw.diamondhouse.data.db.RepairEntity
import rw.diamondhouse.data.db.RepairStatus
import rw.diamondhouse.data.db.RoomEntity
import rw.diamondhouse.data.db.TenantEntity
import rw.diamondhouse.domain.Records
import java.time.LocalDate
import java.time.YearMonth

/**
 * Fictional sample records for debug builds, matching the HTML prototype so screens can be
 * checked against design/Diamond-House-Screens.pdf. Release builds have no sample data.
 * Real tenant data never goes in this file: the repository is public.
 */
object Seed {
    /** Sample mode pretends it is 19 January 2027, the prototype's date. */
    val today: LocalDate? = LocalDate.of(2027, 1, 19)

    private val names = listOf(
        "Kivu Studio", "Nova Print", "Vista Lab", "Cedar", "Form Studio", "Luna Design", "Fieldwork",
        "Canvas Lab", "Bora Books", "Northline", "House of Clay", "Meridian", "Blue Nile", "Atlas Office",
        "Urban Goods", "Kora Works", "Sage & Co.", "Paper House", "Mint Lab", "Studio 12", "Oasis",
        "Ivory Press", "Slope Studio", "Bright Path", "Willow", "Aster", "Palm Print", "Corner Office",
        "Lakeside", "Craft East", "Evergreen", "Origin", "Peak Systems", "Arrow", "Echo Arts",
        "Orbit Design", "Coffee Room", "Hub Studio", "Copper & Ink", "Valley Tech", "Maple",
        "Open Office", "Index", "Oak Design", "Flora",
    )
    private val rents = listOf(350, 250, 300, 200, 100, 350, 200, 300, 250, 325)
    private val dueDays = listOf(15, 5, 1, 20, 10, 25, 30, 12)
    private val janDays = listOf(1, 4, 7, 9, 11, 13, 15)

    private fun d(s: String) = LocalDate.parse(s)
    private fun receipt(id: Long) = "DH-" + id.toString().padStart(4, '0')

    fun records(): Records {
        val codes = (0 until 48).map { i -> "ABCD"[i / 12] + (i % 12 + 1).toString().padStart(2, '0') }
        val fixed = listOf("A12", "B04", "B09", "C02", "D01")
        val roomOf = fixed + codes.filterNot { it in fixed }

        // The prototype numbers tenants from 0; the database starts at 1.
        val tenants = names.mapIndexed { i, name ->
            TenantEntity(
                id = i + 1L, name = name,
                contactName = listOf("Aline", "David", "Mira", "John")[i % 4],
                channel = if (i % 3 == 1) Channel.Sms else Channel.WhatsApp,
            )
        }
        val rentOf = { i: Int -> (rents.getOrNull(i) ?: 225) * 1000L }
        val agreements = names.indices.map { i ->
            AgreementEntity(
                id = i + 1L, tenantId = i + 1L, monthlyRent = rentOf(i), dueDay = dueDays[i % 8],
                start = d("2026-11-01"), end = d("2027-12-31"),
            )
        }
        val agreementRooms = names.indices.map { i -> AgreementRoomEntity(i + 1L, roomOf[i]) }

        val payments = mutableListOf<PaymentEntity>()
        val closedMethods = listOf(PayMethod.Bank, PayMethod.MoMo, PayMethod.Cash)
        for (i in names.indices) {
            // November and December: everyone paid. Nova Print paid December early, on 29 November.
            val day = if (i == 0) 20 else i % 14 + 4
            payments += PaymentEntity(11001L + i, i + 1L, rentOf(i), LocalDate.of(2026, 11, day), closedMethods[i % 3], receiptNo = receipt(11001L + i))
            val dec = if (i == 1) d("2026-11-29") else LocalDate.of(2026, 12, day)
            payments += PaymentEntity(12001L + i, i + 1L, rentOf(i), dec, closedMethods[i % 3], receiptNo = receipt(12001L + i))
        }
        // January: tenants 9 to 44 paid in full; Kivu Studio paid part; 1 to 8 have not paid yet.
        val janMethods = listOf(PayMethod.Cash, PayMethod.Bank, PayMethod.MoMo)
        for (i in 9 until names.size) {
            payments += PaymentEntity(i.toLong(), i + 1L, rentOf(i), LocalDate.of(2027, 1, janDays[i % 7]), janMethods[i % 3], receiptNo = receipt(i.toLong()))
        }
        payments += PaymentEntity(45, 1, 200_000, d("2027-01-18"), PayMethod.MoMo, reference = "DH-0018", receiptNo = receipt(45))

        val shared = "Shared areas"
        fun month(y: Int, m: Int, items: List<Triple<String, String, Int>>, days: List<Int>, firstId: Long) =
            items.mapIndexed { i, (name, cat, k) ->
                ExpenseEntity(firstId + i, name, cat, shared, LocalDate.of(y, m, days[i]), k * 1000L)
            }
        val days = listOf(1, 4, 7, 9, 11, 13, 15, 17, 19)
        val expenses = month(2026, 11, listOf(
            Triple("Water supply", "Utilities", 40), Triple("Security service", "Services", 85),
            Triple("Waste collection", "Services", 45), Triple("Cleaning supplies", "Supplies", 60),
            Triple("Electricity", "Utilities", 105), Triple("Plumbing", "Repairs", 80),
            Triple("Cleaning service", "Services", 50), Triple("Lift maintenance", "Repairs", 50),
        ), days, 101) + month(2026, 12, listOf(
            Triple("Water supply", "Utilities", 40), Triple("Security service", "Services", 85),
            Triple("Waste collection", "Services", 45), Triple("Cleaning supplies", "Supplies", 50),
            Triple("Electricity", "Utilities", 110), Triple("Light fittings", "Repairs", 50),
            Triple("Cleaning service", "Services", 50), Triple("Generator fuel", "Utilities", 50),
        ), days, 201) + month(2027, 1, listOf(
            Triple("Water supply", "Utilities", 40), Triple("Security service", "Services", 85),
            Triple("Waste collection", "Services", 45), Triple("Cleaning supplies", "Supplies", 55),
            Triple("Electricity", "Utilities", 100), Triple("Light fittings", "Repairs", 65),
            Triple("Plumbing", "Repairs", 70), Triple("Cleaning service", "Services", 50),
            Triple("Lift maintenance", "Repairs", 110),
        ), days, 301)

        val repairs = listOf(
            RepairEntity(1, "Leaking tap", "A12", Priority.High, RepairStatus.Open, d("2027-01-19"), "Replace the tap seal near the sink."),
            RepairEntity(2, "Door hinge", "B04", Priority.Normal, RepairStatus.InProgress, d("2027-01-18"), "Check the hinge and tighten the screws."),
            RepairEntity(3, "Lift maintenance", shared, Priority.Normal, RepairStatus.Complete, d("2027-01-17"), "Scheduled service finished."),
        )
        val linked = expenses.map { if (it.id == 309L) it.copy(repairId = 3) else it }

        return Records(
            rooms = codes.map { RoomEntity(it) },
            tenants = tenants,
            agreements = agreements,
            agreementRooms = agreementRooms,
            payments = payments,
            expenses = linked,
            repairs = repairs,
            closedMonths = listOf(
                ClosedMonthEntity(YearMonth.of(2026, 11), d("2026-12-01")),
                ClosedMonthEntity(YearMonth.of(2026, 12), d("2027-01-02")),
            ),
        )
    }
}
