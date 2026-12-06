package com.mobicode.agent.chats

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class DateGroup(val label: String) {
    PINNED("Закреплённые"), TODAY("Сегодня"), YESTERDAY("Вчера"), WEEK("Последние 7 дней"), OLDER("Ранее")
}

/** Sidebar grouping (spec §4.1). Pinned chats first; the rest by calendar day of the last activity. Empty groups are dropped. */
fun groupChats(chats: List<ChatMeta>, now: Long, zone: ZoneId = ZoneId.systemDefault()): List<Pair<DateGroup, List<ChatMeta>>> {
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    fun groupOf(c: ChatMeta): DateGroup {
        if (c.pinned) return DateGroup.PINNED
        val d = Instant.ofEpochMilli(c.lastMessageAt.coerceAtLeast(c.createdAt)).atZone(zone).toLocalDate()
        return when (ChronoUnit.DAYS.between(d, today)) {
            in Long.MIN_VALUE..0L -> DateGroup.TODAY
            1L -> DateGroup.YESTERDAY
            in 2L..6L -> DateGroup.WEEK
            else -> DateGroup.OLDER
        }
    }
    val sorted = chats.sortedByDescending { it.updatedAt }
    return DateGroup.values().mapNotNull { g -> sorted.filter { groupOf(it) == g }.takeIf { it.isNotEmpty() }?.let { g to it } }
}
