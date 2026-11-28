package com.totaow.nativeclient.ui.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 把时间戳变成「刚刚 / 12 分钟前 / 3 小时前 / 9月1日 14:20」。 */
fun formatRelativeTime(timestamp: Long, now: Long = System.currentTimeMillis()): String {
    val diff = now - timestamp
    return when {
        diff < 0L -> formatDateTime(timestamp)
        diff < 60_000L -> "刚刚"
        diff < 3_600_000L -> "${diff / 60_000L} 分钟前"
        diff < 86_400_000L -> "${diff / 3_600_000L} 小时前"
        diff < 7 * 86_400_000L -> "${diff / 86_400_000L} 天前"
        else -> formatDateTime(timestamp)
    }
}

fun formatDateTime(timestamp: Long): String =
    SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(Date(timestamp))

/** 1.4 MB / 328 KB / 12 B；未知大小（比如文件夹）返回「—」。 */
fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "—"
    if (bytes < 1024L) return "$bytes B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = bytes / 1024.0
    var index = 0
    while (value >= 1024.0 && index < units.lastIndex) {
        value /= 1024.0
        index++
    }
    return String.format(Locale.CHINA, "%.1f %s", value, units[index])
}
