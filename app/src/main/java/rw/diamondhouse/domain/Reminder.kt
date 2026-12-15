package rw.diamondhouse.domain

import java.util.Locale

/** Reminder wording and phone numbers. The app opens the message; the manager presses send. */
object Reminder {
    const val DEFAULT_TEMPLATE =
        "Hello {name}, your rent balance for room {room} is {balance} RWF. Thank you, Diamond House."
    val FIELDS = listOf("{name}", "{room}", "{balance}")

    /** Fills in one tenant's details. A name containing "{room}" is left alone. */
    fun fill(template: String, t: TenantRow): String =
        Regex("\\{(name|room|balance)\\}").replace(template) {
            when (it.groupValues[1]) {
                "name" -> t.name
                "room" -> t.room
                else -> "%,d".format(Locale.US, t.balance.coerceAtLeast(0))
            }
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
