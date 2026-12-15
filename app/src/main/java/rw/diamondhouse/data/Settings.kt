package rw.diamondhouse.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import rw.diamondhouse.domain.Reminder

/** Small choices kept on this phone. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var reminderTemplate: String
        get() = prefs.getString("reminderTemplate", null) ?: Reminder.DEFAULT_TEMPLATE
        set(value) = prefs.edit().putString("reminderTemplate", value).apply()

    /** True once the first screen has been answered: signed in, or using the app without online backup. */
    var welcomed: Boolean
        get() = prefs.getBoolean("welcomed", false)
        set(value) = prefs.edit().putBoolean("welcomed", value).apply()

    private val sample = MutableStateFlow(Seed.today != null && prefs.getBoolean("sample", true))

    /** True while the app shows the made-up building. Only test builds have one. */
    val sampleMode: StateFlow<Boolean> = sample

    /** Written straight away: after a crash this must agree with what is in the database. */
    fun setSampleMode(on: Boolean) {
        prefs.edit().putBoolean("sample", on).commit()
        sample.value = on
    }
}
