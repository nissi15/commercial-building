package rw.diamondhouse.domain

import java.time.LocalDate

/** One tenant read from the manager's Word file, waiting to be checked. */
data class ImportRow(
    val number: Int,
    val draft: TenantDraft,
    /** The cells exactly as written, to compare with: "Amount" to "370,00Ofrw". */
    val source: List<Pair<String, String>>,
    /** What looked wrong in the file. Emptied once the manager has checked the row. */
    val checks: List<String> = emptyList(),
    /** Left out of the import. Its room is still added, as vacant. */
    val skipped: Boolean = false,
)

/**
 * Reads the payment list ("ROOMS, NAMES, COMPANY NAME, TEL NUMBERS, AMOUNT, TIN NUMBERS, MUS PAY ON").
 * Anything unclear is flagged for the manager. An unclear amount is never guessed.
 */
object TenantList {
    private enum class Column(val title: String) {
        Room("Room"), Name("Name"), Company("Company"), Phone("Phone"), Amount("Amount"), Tin("TIN"), Due("Pay on")
    }

    private fun column(header: String): Column? {
        val h = header.uppercase()
        return when {
            "TIN" in h -> Column.Tin
            "TEL" in h || "PHONE" in h -> Column.Phone
            "COMPANY" in h || "BUSINESS" in h -> Column.Company
            "NAME" in h || "TENANT" in h -> Column.Name
            "ROOM" in h -> Column.Room
            "AMOUNT" in h || "RENT" in h -> Column.Amount
            "PAY ON" in h || "DUE" in h -> Column.Due
            else -> null
        }
    }

    /** Null when [table] has no row of headings with at least a name and an amount. */
    fun read(table: List<List<String>>, companyFirst: Boolean, start: LocalDate, end: LocalDate): List<ImportRow>? {
        val head = table.indexOfFirst { row ->
            val found = row.mapNotNull(::column)
            Column.Amount in found && (Column.Name in found || Column.Company in found)
        }
        if (head < 0) return null
        val columns = table[head].map(::column)
        val rows = table.drop(head + 1).map { cells ->
            Column.entries.associateWith { c -> cells.getOrNull(columns.indexOf(c)).orEmpty() }
        }.filter { row -> row.values.any { it.written().isNotEmpty() } }

        // The list is for one month, so a date in another month is worth a look.
        val listMonth = rows.mapNotNull { dayAndMonth(it.getValue(Column.Due))?.second }
            .groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
        return rows.mapIndexed { i, row -> read(i + 1, row, companyFirst, start, end, listMonth) }
    }

    private fun read(number: Int, row: Map<Column, String>, companyFirst: Boolean, start: LocalDate, end: LocalDate, listMonth: Int?): ImportRow {
        val checks = mutableListOf<String>()
        fun cell(c: Column) = row.getValue(c).written()
        val person = cell(Column.Name)
        val company = cell(Column.Company)

        val room = cell(Column.Room)
        if (room.isEmpty()) checks += "No room in the file"
        else if (room.none(Char::isDigit)) checks += "Room is only \"$room\""

        val (rent, rentCheck) = amount(cell(Column.Amount))
        if (rentCheck != null) checks += rentCheck

        val dueText = cell(Column.Due)
        val due = dayAndMonth(dueText)
        if (due == null) checks += if (dueText.isEmpty()) "No due date in the file" else "Due date says \"$dueText\""
        else if (due.second !in 1..12 || (listMonth != null && due.second != listMonth)) checks += "Due date says \"$dueText\""

        val (good, bad) = row.getValue(Column.Phone).split(Regex("\\s{2,}|[/,;]"))
            .map { p -> p.filter { it.isDigit() || it == '+' } }.filter { it.isNotEmpty() }.distinct()
            .partition { Reminder.internationalNumber(it) != null }
        if (good.isEmpty() && bad.isNotEmpty()) checks += bad[0].count(Char::isDigit).let { if (it == 10) "Phone number starts with ${bad[0].take(3)}" else "Phone number has $it digits" }
        else if (bad.isNotEmpty()) checks += "Second phone number looks wrong"

        val nothingToCharge = room.isNotEmpty() && cell(Column.Amount).isEmpty() && good.isEmpty() && bad.isEmpty() && dueText.isEmpty()
        val name = if (companyFirst) company.ifEmpty { person } else person.ifEmpty { company }
        if (name.isEmpty()) checks += "No name in the file"
        return ImportRow(
            number,
            TenantDraft(
                name = name, contact = (if (name == person) company else person).takeIf { it != name }.orEmpty(),
                phone = good.firstOrNull() ?: bad.firstOrNull().orEmpty(), otherPhone = good.getOrNull(1).orEmpty(),
                tin = cell(Column.Tin).filter(Char::isDigit), rooms = Rooms.split(room).joinToString(", "),
                rent = rent, dueDay = due?.first, start = start, end = end,
            ),
            source = Column.entries.map { it.title to cell(it) }.filter { it.second.isNotEmpty() },
            checks = if (nothingToCharge) emptyList() else checks,
            skipped = nothingToCharge,
        )
    }

    /** The cell without the dots and dashes people type for "nothing". */
    private fun String.written(): String {
        val text = replace(Regex("\\s+"), " ").trim()
        if (text.none { it.isLetterOrDigit() }) return ""
        return text.trimEnd { !it.isLetterOrDigit() && it != ')' }.trimStart { !it.isLetterOrDigit() && it != '+' }
    }

    /** "250,000frw" → 250000. "370,00Ofrw" → 370000, to check. "500,00frw" → nothing, because it could be two amounts. */
    private fun amount(text: String): Pair<Long?, String?> {
        if (text.isEmpty()) return null to "No amount in the file"
        val number = text.lowercase().replace(Regex("\\s*(fr+w|rwf)$"), "").trim()
        val zeros = number.replace('o', '0')
        val plain = zeros.takeIf { Regex("\\d{1,3}([,. ]\\d{3})+|\\d{4,9}").matches(it) }
            ?.filter(Char::isDigit)?.toLongOrNull()?.takeIf { it in 1..999_999_999 }
        return plain to if (plain == null || zeros != number) "Amount says \"$text\"" else null
    }

    /** "5/12" or "01,12" → day 5, month 12. The month is kept even when it is impossible, so it can be flagged. */
    private fun dayAndMonth(text: String): Pair<Int, Int>? {
        val m = Regex("(\\d{1,2})\\s*[/,.\\-]\\s*(\\d{1,2})").matchEntire(text.written()) ?: return null
        val day = m.groupValues[1].toInt()
        return if (day in 1..31) day to m.groupValues[2].toInt() else null
    }
}
