package com.mobicode.agent.features

import android.content.SharedPreferences

/** SharedPreferences adapter. Uses its own file ("mobicode_features"), never the original "agent" prefs. */
class AndroidSettingsStore(private val sp: SharedPreferences) : SettingsStore {
    override fun getBoolean(key: String, def: Boolean) = sp.getBoolean(key, def)
    override fun putBoolean(key: String, value: Boolean) { sp.edit().putBoolean(key, value).apply() }
    override fun getString(key: String, def: String?) = sp.getString(key, def)
    override fun putString(key: String, value: String?) { sp.edit().putString(key, value).apply() }
}
