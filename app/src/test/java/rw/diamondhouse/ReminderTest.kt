package rw.diamondhouse

import org.junit.Assert.assertEquals
import org.junit.Test
import rw.diamondhouse.domain.Reminder

class ReminderTest {
    @Test fun backspaceRemovesAWholeBlank() {
        val old = "Hi {name}, room {room}"
        assertEquals("Hi , room {room}" to 3, Reminder.edit(old, "Hi {name, room {room}", 8))
        assertEquals("Hi {name}, room " to 16, Reminder.edit(old, "Hi {name}, room {room", 21))
        assertEquals("Hi x{name}, room {room}" to 4, Reminder.edit(old, "Hi x{name}, room {room}", 4))
        assertEquals("Hi {{name}, room {room}" to 4, Reminder.edit(old, "Hi {{name}, room {room}", 4))
        assertEquals("" to 0, Reminder.edit(old, "", 0))
    }
}
