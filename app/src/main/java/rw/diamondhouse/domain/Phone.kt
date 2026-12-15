package rw.diamondhouse.domain

/** What is wrong with a phone number. [unfinished] means it is fine so far and only needs more digits. */
data class PhoneProblem(val text: String, val unfinished: Boolean = false)

/**
 * Rwandan mobile numbers: 072, 073, 078 or 079 and seven more digits, with or without +250.
 * A number from another country must start with + (or 00) and its country code.
 */
object Phone {
    private val rwandan = Regex("07[2389]\\d{7}")
    private val rwandanStart = Regex("0?|07|07[2389]\\d*")
    private const val START = "Start with 072, 073, 078 or 079. For another country, start with +"

    /** Null when the number is empty or can be used. */
    fun check(phone: String): PhoneProblem? {
        val text = phone.trim()
        if (text.isEmpty()) return null
        if (!Regex("\\+?[\\d ().-]*").matches(text)) return PhoneProblem("Use digits only")
        var digits = text.filter(Char::isDigit)
        var abroad = text.startsWith("+")
        if (!abroad && digits.startsWith("00")) { abroad = true; digits = digits.drop(2) }
        if (digits.startsWith("250")) return local("0" + digits.drop(3))
        if (abroad) return when {
            digits.length < 8 -> PhoneProblem("Add the rest of the number", unfinished = true)
            digits.length > 15 -> PhoneProblem("This number is too long")
            else -> null
        }
        if ("250".startsWith(digits)) return PhoneProblem("Add the rest of the number", unfinished = true)
        return local(if (digits.startsWith("7")) "0$digits" else digits)
    }

    private fun local(digits: String): PhoneProblem? = when {
        rwandan.matches(digits) -> null
        !rwandanStart.matches(digits) -> PhoneProblem(START)
        digits.length < 10 -> PhoneProblem("${digits.length} of 10 digits", unfinished = true)
        else -> PhoneProblem("${digits.length} digits. It should be 10")
    }

    /** What can be typed in a phone field. */
    fun typed(text: String): String = text.filter { it.isDigit() || it == '+' || it == ' ' }.take(20)
}
