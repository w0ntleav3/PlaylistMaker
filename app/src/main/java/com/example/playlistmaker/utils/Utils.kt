package com.example.playlistmaker.utils

import java.util.Locale

fun formatTrackTime(ms: Long?): String {
    val seconds = (ms ?: 0L).coerceAtLeast(0L) / 1000
    return String.format(Locale.getDefault(), "%d:%02d", seconds / 60, seconds % 60)
}
