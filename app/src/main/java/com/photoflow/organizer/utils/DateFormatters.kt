package com.photoflow.organizer.utils

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object DateFormatters {
    private val dateTimeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm", Locale.TAIWAN)
    private val dateOnlyFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy年MM月dd日", Locale.TAIWAN)

    fun formatDateTime(epochMillis: Long): String {
        if (epochMillis <= 0L) return "未知時間"
        return Instant.ofEpochMilli(epochMillis)
            .atZone(ZoneId.systemDefault())
            .format(dateTimeFormatter)
    }

    fun formatDateOnly(epochMillis: Long): String {
        if (epochMillis <= 0L) return "未知日期"
        return Instant.ofEpochMilli(epochMillis)
            .atZone(ZoneId.systemDefault())
            .format(dateOnlyFormatter)
    }
}
