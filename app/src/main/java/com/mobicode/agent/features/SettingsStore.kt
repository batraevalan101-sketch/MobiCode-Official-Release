package com.mobicode.agent.features

/** Tiny key-value abstraction so feature logic is testable on the JVM. Android adapter: AndroidSettingsStore. */
interface SettingsStore {
    fun getBoolean(key: String, def: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
    fun getString(key: String, def: String?): String?
    fun putString(key: String, value: String?)
}

class MapSettingsStore : SettingsStore {
    private val m = HashMap<String, Any?>()
    override fun getBoolean(key: String, def: Boolean) = m[key] as? Boolean ?: def
    override fun putBoolean(key: String, value: Boolean) { m[key] = value }
    override fun getString(key: String, def: String?) = if (m.containsKey(key)) m[key] as? String else def
    override fun putString(key: String, value: String?) { m[key] = value }
}
