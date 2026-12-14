package rw.diamondhouse.data

/**
 * Fictional records copied from the HTML prototype, so the screens can be checked
 * against design/Diamond-House-Screens.pdf. Step 2 replaces this with the Room
 * database and the real money rules. Real tenant data never goes in this file.
 */
data class Tenant(
    val id: Int,
    val name: String,
    val room: String,
    val monthlyRent: Long,
    val balance: Long,
    val channel: String,
    /** Day of the month rent is due. Each tenant has their own. */
    val dueDay: Int,
)

data class Payment(val receipt: String, val tenant: String, val room: String, val date: String, val method: String, val amount: Long)

/** One month's totals. Closed months have no balances left; their late payments were collected. */
data class MonthSummary(
    val label: String,
    val short: String,
    val collected: Long,
    val expected: Long,
    val outstanding: Long,
    val expenses: Long,
    val payments: Int,
    val closed: Boolean,
)

data class Expense(val name: String, val category: String, val date: String, val amount: Long)

object SampleData {
    const val MONTH = "January 2027"

    private val names = listOf(
        "Kivu Studio", "Nova Print", "Vista Lab", "Cedar", "Form Studio", "Luna Design", "Fieldwork",
        "Canvas Lab", "Bora Books", "Northline", "House of Clay", "Meridian", "Blue Nile", "Atlas Office",
        "Urban Goods", "Kora Works", "Sage & Co.", "Paper House", "Mint Lab", "Studio 12", "Oasis",
        "Ivory Press", "Slope Studio", "Bright Path", "Willow", "Aster", "Palm Print", "Corner Office",
        "Lakeside", "Craft East", "Evergreen", "Origin", "Peak Systems", "Arrow", "Echo Arts",
        "Orbit Design", "Coffee Room", "Hub Studio", "Copper & Ink", "Valley Tech", "Maple",
        "Open Office", "Index", "Oak Design", "Flora",
    )

    /** 48 rooms, A01 to D12. */
    val rooms: List<String> = (0 until 48).map { i -> "ABCD"[i / 12] + (i % 12 + 1).toString().padStart(2, '0') }

    private val fixed = listOf("A12", "B04", "B09", "C02", "D01")
    private val codes = fixed + rooms.filterNot { it in fixed }
    private val rents = listOf(350, 250, 300, 200, 100, 350, 200, 300, 250, 325)

    /** Opening balances in January: 9 tenants owe, 2,100,000 RWF in total. */
    private val owed = mapOf(0 to 150_000L, 1 to 250_000L, 2 to 300_000L, 3 to 200_000L, 4 to 100_000L,
        5 to 350_000L, 6 to 200_000L, 7 to 300_000L, 8 to 250_000L)

    val tenants: List<Tenant> = names.mapIndexed { id, name ->
        Tenant(
            id = id, name = name, room = codes[id],
            monthlyRent = (rents.getOrNull(id)?.times(1000L)) ?: 225_000L,
            balance = owed[id] ?: 0L,
            channel = if (id % 3 == 1) "SMS" else "WhatsApp",
            dueDay = listOf(15, 5, 1, 20, 10, 25, 30, 12)[id % 8],
        )
    }

    val occupied: Set<String> = tenants.map { it.room }.toSet()
    val vacant: List<String> = rooms.filterNot { it in occupied }

    val recentPayments = listOf(
        Payment("DH-0045", "Kivu Studio", "A12", "18 Jan 2027", "MoMo", 200_000),
        Payment("DH-0041", "Open Office", "D06", "15 Jan 2027", "MoMo", 225_000),
        Payment("DH-0034", "Echo Arts", "C10", "15 Jan 2027", "Bank", 225_000),
    )

    val expenses = listOf(
        Expense("Lift maintenance", "Repairs · Shared areas", "19 Jan 2027", 110_000),
        Expense("Cleaning service", "Services · Shared areas", "17 Jan 2027", 50_000),
        Expense("Plumbing", "Repairs · Shared areas", "15 Jan 2027", 70_000),
        Expense("Light fittings", "Repairs · Shared areas", "13 Jan 2027", 65_000),
        Expense("Electricity", "Utilities · Shared areas", "11 Jan 2027", 100_000),
    )

    /** Monthly rent across all 45 tenants. */
    val expectedRent: Long get() = tenants.sumOf { it.monthlyRent }

    /** Last six months, oldest first. Nov to Jan match the prototype; earlier months are illustrative. */
    val months: List<MonthSummary> by lazy {
        val e = expectedRent
        listOf(
            MonthSummary("August 2026", "Aug", 10_500_000, e, 0, 450_000, 45, true),
            MonthSummary("September 2026", "Sep", 10_275_000, e, 0, 530_000, 45, true),
            MonthSummary("October 2026", "Oct", 10_500_000, e, 0, 410_000, 45, true),
            MonthSummary("November 2026", "Nov", 10_750_000, e, 0, 515_000, 46, true),
            MonthSummary("December 2026", "Dec", 10_250_000, e, 0, 480_000, 44, true),
            MonthSummary(MONTH, "Jan", RENT_COLLECTED, e, outstanding, EXPENSES_TOTAL, PAYMENT_COUNT, false),
        )
    }

    const val RENT_COLLECTED = 8_400_000L
    const val EXPENSES_TOTAL = 620_000L
    const val PAYMENT_COUNT = 37
    const val OPEN_REPAIRS = 2

    val outstanding: Long get() = tenants.sumOf { it.balance }
    val dueCount: Int get() = tenants.count { it.balance > 0 }
    val paidCount: Int get() = tenants.size - dueCount
    val expenseBars = listOf(40L, 50, 55, 30, 45, 80, 50, 65, 100)
    val dueTrend = listOf(10_500_000L, 9_060_000, 8_240_000, 6_500_000, 6_060_000, 3_520_000, 2_100_000)
}
