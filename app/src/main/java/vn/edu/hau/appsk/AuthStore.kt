package vn.edu.hau.appsk

import android.content.Context

object AuthStore {
    private const val PREFS_NAME = "kapipii_auth"
    private const val KEY_USERS = "users_csv"
    private const val KEY_CURRENT_USER = "current_user"

    fun register(context: Context, account: String, password: String): Boolean {
        val normalized = account.trim().lowercase()
        if (normalized.isEmpty() || password.length < 6) return false

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = getUsersMap(prefs)
        if (existing.containsKey(normalized)) return false

        existing[normalized] = password
        saveUsersMap(prefs, existing)
        prefs.edit().putString(KEY_CURRENT_USER, normalized).apply()
        return true
    }

    fun login(context: Context, account: String, password: String): Boolean {
        val normalized = account.trim().lowercase()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = getUsersMap(prefs)
        val ok = existing[normalized] == password
        if (ok) {
            prefs.edit().putString(KEY_CURRENT_USER, normalized).apply()
        }
        return ok
    }

    private fun getUsersMap(prefs: android.content.SharedPreferences): MutableMap<String, String> {
        val raw = prefs.getString(KEY_USERS, "").orEmpty()
        val map = mutableMapOf<String, String>()
        if (raw.isBlank()) return map
        raw.split(";").forEach { entry ->
            val parts = entry.split("::", limit = 2)
            if (parts.size == 2) map[parts[0]] = parts[1]
        }
        return map
    }

    private fun saveUsersMap(
        prefs: android.content.SharedPreferences,
        map: Map<String, String>
    ) {
        val raw = map.entries.joinToString(";") { "${it.key}::${it.value}" }
        prefs.edit().putString(KEY_USERS, raw).apply()
    }
    fun saveSocialSession(context: Context, provider: String, accountLabel: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_CURRENT_USER, "$provider:${accountLabel.trim().lowercase()}")
            .putString("last_provider", provider)
            .apply()
    }

    fun getCurrentUser(context: Context): String? {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CURRENT_USER, null)
    }
}
