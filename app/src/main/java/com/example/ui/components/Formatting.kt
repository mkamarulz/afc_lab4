package com.example.ui.components

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TimeFormatting {
    fun formatClockTime(epochSeconds: Long): String {
        val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        return sdf.format(Date(epochSeconds * 1000L))
    }

    fun formatDateTime(epochSeconds: Long): String {
        val sdf = SimpleDateFormat("dd MMM, HH:mm:ss", Locale.getDefault())
        return sdf.format(Date(epochSeconds * 1000L))
    }

    fun formatCountdown(remainingSeconds: Long): String {
        if (remainingSeconds <= 0L) return "00:00:00"
        val hours = remainingSeconds / 3600L
        val minutes = (remainingSeconds % 3600L) / 60L
        val seconds = remainingSeconds % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }
}
