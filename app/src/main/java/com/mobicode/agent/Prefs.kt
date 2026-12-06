package com.mobicode.agent

import android.content.Context

/** Recovered 1:1: SharedPreferences file "agent", same keys and defaults. New settings live in a separate file (features/Features.kt). */
class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("agent", 0)

    var apiKey: String
        get() = sp.getString("apiKey", "") ?: ""
        set(v) { sp.edit().putString("apiKey", v).apply() }

    var baseUrl: String
        get() = sp.getString("baseUrl", "https://api.openai.com/v1") ?: ""
        set(v) { sp.edit().putString("baseUrl", v).apply() }

    var model: String
        get() = sp.getString("model", "gpt-4o-mini") ?: ""
        set(v) { sp.edit().putString("model", v).apply() }

    var workspace: String
        get() = sp.getString("workspace", "") ?: ""
        set(v) { sp.edit().putString("workspace", v).apply() }
}
