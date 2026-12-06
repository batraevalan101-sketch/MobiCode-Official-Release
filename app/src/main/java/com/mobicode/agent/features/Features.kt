package com.mobicode.agent.features

/**
 * Feature flags (spec §6, FEATURE_CHATS / FEATURE_MEMORY).
 *
 * Two layers:
 *  1. build flag (BuildConfig.FEATURE_*) – if false the module does not exist at runtime;
 *  2. runtime switch in Settings → "Модули" – lets the user return to the 0.1 behaviour without reinstalling.
 *
 * Memory has a third layer, the *user* opt-in [memoryEnabled] (default false) plus a one-time consent.
 * Stored in a separate SharedPreferences file ("mobicode_features") – the original "agent" prefs are untouched.
 */
class Features(
    private val s: SettingsStore,
    private val buildChats: Boolean = true,
    private val buildMemory: Boolean = true,
) {
    var chats: Boolean
        get() = buildChats && s.getBoolean("chats", true)
        set(v) = s.putBoolean("chats", v)

    var memoryModule: Boolean
        get() = buildMemory && s.getBoolean("memory_module", true)
        set(v) = s.putBoolean("memory_module", v)

    /** Global opt-in: use memory from past chats. Default OFF. */
    var memoryEnabled: Boolean
        get() = memoryModule && s.getBoolean("memory_enabled", false)
        set(v) = s.putBoolean("memory_enabled", v)

    var memoryConsented: Boolean
        get() = s.getBoolean("memory_consented", false)
        set(v) = s.putBoolean("memory_consented", v)

    /** Use the configured LLM to write summaries instead of the offline heuristic. Default OFF. */
    var memoryLlmSummaries: Boolean
        get() = s.getBoolean("memory_llm_summaries", false)
        set(v) = s.putBoolean("memory_llm_summaries", v)

    /** "system" | "light" | "dark" */
    var theme: String
        get() = s.getString("theme", "system") ?: "system"
        set(v) = s.putString("theme", v)

    var lastChatId: String?
        get() = s.getString("last_chat_id", null)
        set(v) = s.putString("last_chat_id", v)

    var sidePanelOpen: Boolean
        get() = s.getBoolean("side_panel_open", true)
        set(v) = s.putBoolean("side_panel_open", v)
}
