package org.cowpedia.app.data.settings

import android.content.Context

internal enum class Appearance(val value: String) {
    SYSTEM("system"), LIGHT("light"), DARK("dark")
}

internal class AppSettings(context: Context) {
    private val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var language: String?
        get() = preferences.getString("language", null)
        set(value) { preferences.edit().putString("language", value).apply() }

    var appearance: Appearance
        get() = Appearance.entries.firstOrNull { it.value == preferences.getString("appearance", null) }
            ?: Appearance.SYSTEM
        set(value) { preferences.edit().putString("appearance", value.value).apply() }

    var organizerServer: String?
        get() = preferences.getString("organizerServer", null)
        set(value) { preferences.edit().putString("organizerServer", value).apply() }
}
