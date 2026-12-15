package rw.diamondhouse.domain

import java.util.Locale

/** Reminder wording and phone numbers. The app opens the message; the manager presses send. */
object Reminder {
    const val DEFAULT_TEMPLATE =
        "Hello {name}, your rent balance for room {room} is {balance} RWF. Thank you, Diamond House."
    /** Each blank in the template, with the name shown to the manager. */
    val FIELDS = listOf("{name}" to "Name", "{room}" to "Room", "{balance}" to "Balance")
    private val blank = Regex("\\{(name|room|balance)\\}")

    fun blanks(template: String): List<IntRange> = blank.findAll(template).map { it.range }.toList()

    fun value(field: String, t: TenantRow): String = when (field) {
        "{name}" -> t.name
        "{room}" -> t.room
        else -> "%,d".format(Locale.US, t.balance.coerceAtLeast(0))
    }

    /** Fills in one tenant's details. A name containing "{room}" is left alone. */
    fun fill(template: String, t: TenantRow): String =
        blank.replace(template) { value(it.value, t) }

    /**
     * The manager sees a blank as one word, so an edit that touches part of it replaces all of it.
     * [cursor] is where the cursor ended up in [new]. Returns the text and cursor to use.
     */
    fun edit(old: String, new: String, cursor: Int): Pair<String, Int> {
        var tail = 0
        val maxTail = minOf(old.length, new.length - cursor)
        while (tail < maxTail && old[old.length - 1 - tail] == new[new.length - 1 - tail]) tail++
        var start = 0
        val maxStart = minOf(old.length, new.length) - tail
        while (start < maxStart && old[start] == new[start]) start++
        val end = old.length - tail
        val touched = blanks(old).filter { if (start == end) start > it.first && start <= it.last else it.first < end && it.last >= start }
        if (touched.isEmpty()) return new to cursor
        val from = minOf(start, touched.first().first)
        val to = maxOf(end, touched.last().last + 1)
        val typed = new.substring(start, new.length - tail)
        return old.replaceRange(from, to, typed) to from + typed.length
    }

    /**
     * Digits with the country code, as WhatsApp needs: "0788 123 456" and "+250 788 123 456"
     * both give "250788123456". Null when there is no usable number.
     */
    fun internationalNumber(phone: String): String? {
        val digits = phone.filter { it.isDigit() }
        return when {
            phone.trim().startsWith("+") && digits.length in 8..15 -> digits
            digits.startsWith("00") && digits.length in 10..17 -> digits.drop(2)
            digits.length == 10 && digits.startsWith("0") -> "250" + digits.drop(1)
            digits.length == 9 && digits.startsWith("7") -> "250$digits"
            digits.length == 12 && digits.startsWith("250") -> digits
            else -> null
        }
    }
}
