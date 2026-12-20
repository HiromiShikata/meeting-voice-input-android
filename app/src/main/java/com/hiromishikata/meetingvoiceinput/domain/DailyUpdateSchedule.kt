package com.hiromishikata.meetingvoiceinput.domain

import java.time.Instant
import java.time.ZoneOffset

object DailyUpdateSchedule {
    const val DEFAULT_CHECK_TIME_UTC = "11:00"
    private val CHECK_TIME_PATTERN = Regex("^([01][0-9]|2[0-3]):([0-5][0-9])$")

    fun isValidCheckTimeUtc(value: String): Boolean = CHECK_TIME_PATTERN.matches(value)

    fun delayMillisUntilNextCheck(nowMillis: Long, checkTimeUtc: String): Long {
        val time = if (isValidCheckTimeUtc(checkTimeUtc)) checkTimeUtc else DEFAULT_CHECK_TIME_UTC
        val parts = time.split(":").map(String::toInt)
        val now = Instant.ofEpochMilli(nowMillis).atZone(ZoneOffset.UTC)
        val target = now.withHour(parts[0]).withMinute(parts[1]).withSecond(0).withNano(0)
        val next = if (target.toInstant().toEpochMilli() <= nowMillis) target.plusDays(1) else target
        return next.toInstant().toEpochMilli() - nowMillis
    }
}
