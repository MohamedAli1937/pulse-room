package org.medali.pulseroom

import org.medali.pulseroom.ui.SettingsStore
import java.util.prefs.Preferences

class PrefsSettingsStore : SettingsStore {
    private val prefs = runCatching { Preferences.userRoot().node("pulse-room") }.getOrNull()
    override fun get(key: String): String? = runCatching { prefs?.get(key, null) }.getOrNull()
    override fun put(key: String, value: String) { runCatching { prefs?.put(key, value) } }
}
