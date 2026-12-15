package rw.diamondhouse.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import rw.diamondhouse.domain.Books
import rw.diamondhouse.domain.Rooms
import rw.diamondhouse.ui.components.FieldRow
import rw.diamondhouse.ui.components.FieldValue
import rw.diamondhouse.ui.components.Note
import rw.diamondhouse.ui.components.PillButton
import rw.diamondhouse.ui.components.TextRow
import rw.diamondhouse.ui.icons.Lucide
import java.time.LocalDate

/** Rooms that can be chosen, and why the others can't: "A04" to "is already rented by Bora Books". */
class RoomChoices(val vacant: List<String>, val taken: Map<String, String>)

/** The rooms free from [day]. A tenant being edited, [except], can keep their own. */
fun Books.roomChoices(day: LocalDate, except: Long = 0): RoomChoices {
    val rented = rentedFrom(day, except)
    return RoomChoices(rooms - rented.keys, rented.mapValues { (_, name) -> "is already rented by $name" })
}

/**
 * The Rooms line of a form. Tapping it opens the vacant rooms under it. More than one can be chosen.
 * [typed] is a new room not added yet; [change] gives the chosen rooms and what is typed.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoomsRow(rooms: String, typed: String, choices: RoomChoices, change: (String, String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    // Rooms chosen here that aren't in the vacant list stay visible, so they can be chosen again.
    var extra by rememberSaveable { mutableStateOf(Rooms.split(rooms)) }
    val picked = Rooms.split(rooms)
    val shown = (choices.vacant + extra + picked).distinctBy(Rooms::key).sortedWith(Rooms.order)

    fun add() {
        val new = Rooms.split(typed).map { Rooms.asWritten(it, shown + choices.taken.keys) }
        val taken = new.firstOrNull { it in choices.taken && it !in shown }
        if (taken != null) { change(rooms, ""); error = "Room $taken ${choices.taken[taken]}"; return }
        extra = (extra + new).distinct()
        change((picked + new).distinct().joinToString(", "), "")
        error = null
    }

    Column {
        FieldRow(Lucide.DoorClosed, "Rooms", onClick = { open = !open }) { FieldValue(rooms.ifEmpty { "Choose" }) }
        if (open) Column(Modifier.padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Note(if (shown.isEmpty()) "No rooms are vacant." else "Vacant rooms. You can choose more than one.")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                shown.forEach { code ->
                    val on = code in picked
                    PillButton(
                        code, { change((if (on) picked - code else picked + code).sortedWith(Rooms.order).joinToString(", "), typed) },
                        icon = if (on) Lucide.Check else null, on = on,
                    )
                }
            }
            TextRow(Lucide.Plus, "New room", typed, { change(rooms, it.take(40)); error = null }, "Not in the list")
            error?.let { Note(it, error = true) }
            if (typed.isNotBlank()) PillButton("Add room ${Rooms.tidy(typed)}", ::add, icon = Lucide.Plus)
        }
    }
}
