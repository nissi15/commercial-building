package rw.diamondhouse.domain

import rw.diamondhouse.data.db.Channel
import java.io.Serializable
import java.time.LocalDate

/** What the manager typed for a tenant, before it is saved. Serializable so a half-filled form survives rotation. */
data class TenantDraft(
    val name: String = "",
    val contact: String = "",
    val phone: String = "",
    val otherPhone: String = "",
    val tin: String = "",
    val channel: Channel = Channel.WhatsApp,
    /** Codes with commas: "A1, A2". */
    val rooms: String = "",
    val rent: Long? = null,
    val dueDay: Int? = null,
    val start: LocalDate,
    val end: LocalDate,
    /** Owed from before the app. */
    val openingDebt: Long = 0,
    /** Paid ahead from before the app. */
    val openingCredit: Long = 0,
    /** Typed under New room but not added yet. The form can't be saved until it is added or cleared. */
    val newRoom: String = "",
) : Serializable {
    val roomCodes: List<String> get() = Rooms.split(rooms)

    /** The first thing to fix, in words for the manager, or null if it can be saved. */
    fun problem(): String? = when {
        name.isBlank() -> "Enter the tenant's name"
        Phone.check(phone) != null -> "Check the phone number, or leave it empty"
        Phone.check(otherPhone) != null -> "Check the second phone number, or leave it empty"
        newRoom.isNotBlank() -> "Tap Add room ${Rooms.tidy(newRoom)}, or clear it"
        roomCodes.isEmpty() -> "Choose the room"
        rent == null || rent <= 0 -> "Enter the monthly rent"
        dueDay == null || dueDay !in 1..31 -> "Enter the day rent is due, from 1 to 31"
        end.isBefore(start) -> "The end date is before the start date"
        openingDebt > 0 && openingCredit > 0 -> "Enter old debt or money paid ahead, not both"
        else -> null
    }
}
