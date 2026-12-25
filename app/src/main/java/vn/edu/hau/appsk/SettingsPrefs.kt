package vn.edu.hau.appsk
import android.content.Context

class SettingsPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("app_settings_prefs", Context.MODE_PRIVATE)

    var reminderEnabled: Boolean
        get() = prefs.getBoolean(KEY_REMINDER, true)
        set(value) = prefs.edit().putBoolean(KEY_REMINDER, value).apply()

    var saveChatHistory: Boolean
        get() = prefs.getBoolean(KEY_CHAT_HISTORY, true)
        set(value) = prefs.edit().putBoolean(KEY_CHAT_HISTORY, value).apply()

    var timezoneId: String
        get() = prefs.getString(KEY_TIMEZONE, "Asia/Bangkok") ?: "Asia/Bangkok"
        set(value) = prefs.edit().putString(KEY_TIMEZONE, value).apply()

    var archivedCount: Int
        get() = prefs.getInt(KEY_ARCHIVED_COUNT, 8)
        set(value) = prefs.edit().putInt(KEY_ARCHIVED_COUNT, value).apply()

    companion object {
        private const val KEY_REMINDER = "reminder_enabled"
        private const val KEY_CHAT_HISTORY = "save_chat_history"
        private const val KEY_TIMEZONE = "timezone_id"
        private const val KEY_ARCHIVED_COUNT = "archived_count"
    }
}