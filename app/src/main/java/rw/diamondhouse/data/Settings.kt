package rw.diamondhouse.data

import android.content.Context
import rw.diamondhouse.domain.Reminder

/** Small choices kept on this phone. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var reminderTemplate: String
        get() = prefs.getString("reminderTemplate", null) ?: Reminder.DEFAULT_TEMPLATE
        set(value) = prefs.edit().putString("reminderTemplate", value).apply()
}
