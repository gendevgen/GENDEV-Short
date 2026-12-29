package com.example.engine

import java.text.DecimalFormat
import java.util.concurrent.TimeUnit

object FormatUtils {
    private val oneDecimal = DecimalFormat("0.0")

    fun formatKbSaved(kb: Long): String {
        return when {
            kb >= 1024L -> "${oneDecimal.format(kb / 1024.0)} MB"
            else -> "$kb KB"
        }
    }

    fun formatBytes(bytes: Long): String {
        return when {
            bytes >= 1024L * 1024L -> "${oneDecimal.format(bytes / (1024.0 * 1024.0))} MB"
            bytes >= 1024L -> "${bytes / 1024L} KB"
            else -> "$bytes B"
        }
    }

    fun formatRelativeTime(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (timestampMs <= 0L) return ""
        val diff = (nowMs - timestampMs).coerceAtLeast(0L)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(diff)
        val hours = TimeUnit.MILLISECONDS.toHours(diff)
        val days = TimeUnit.MILLISECONDS.toDays(diff)
        return when {
            minutes < 1 -> "Baru saja"
            minutes < 60 -> "$minutes mnt lalu"
            hours < 24 -> "$hours jam lalu"
            days < 7 -> "$days hari lalu"
            else -> "$days hari lalu"
        }
    }
}
