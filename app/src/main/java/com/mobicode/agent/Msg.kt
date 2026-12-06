package com.mobicode.agent

// Recovered 1:1 from app-debug.apk (com.mobicode.agent.Msg / Kind). Do not change: see docs/compatibility.md
enum class Kind { USER, ASSISTANT, TOOL, ERROR }

data class Msg(val kind: Kind, val text: String)
