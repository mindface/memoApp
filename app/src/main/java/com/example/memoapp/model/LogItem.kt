package com.example.memoapp.model

/** A locally stored log entry. */
data class LogItem(
    val id: String,
    val title: String,
    val content: String,
    val createdAt: String,
    val updatedAt: String,
    val isShared: Boolean = false,
    val targetMinutes: Int = 0,
    val elapsedSeconds: Long = 0L,
    val startTime: String = "",
    val endTime: String = "",
    val isScheduleEnabled: Boolean = false
)
