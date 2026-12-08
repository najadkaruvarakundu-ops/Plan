package com.example.utils

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object DateUtils {
    private val displayFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy")
    private val shortFormatter = DateTimeFormatter.ofPattern("dd MMM")

    fun todayEpochDay(): Long = LocalDate.now().toEpochDay()

    fun formatEpochDay(epochDay: Long): String {
        if (epochDay <= 0L) return "Not set"
        return LocalDate.ofEpochDay(epochDay).format(displayFormatter)
    }

    fun formatDateRange(startEpochDay: Long, endEpochDay: Long): String {
        if (startEpochDay <= 0L || endEpochDay <= 0L) return "Dates not set"
        val start = LocalDate.ofEpochDay(startEpochDay)
        val end = LocalDate.ofEpochDay(endEpochDay)
        return if (start.year == end.year) {
            "${start.format(shortFormatter)} – ${end.format(displayFormatter)}"
        } else {
            "${start.format(displayFormatter)} – ${end.format(displayFormatter)}"
        }
    }

    fun calculateDaysInclusive(startEpochDay: Long, endEpochDay: Long): Int {
        if (startEpochDay <= 0L || endEpochDay < startEpochDay) return 0
        return (ChronoUnit.DAYS.between(
            LocalDate.ofEpochDay(startEpochDay),
            LocalDate.ofEpochDay(endEpochDay)
        ) + 1L).toInt()
    }

    fun calculateNights(checkInEpochDay: Long, checkOutEpochDay: Long): Int {
        if (checkInEpochDay <= 0L || checkOutEpochDay <= checkInEpochDay) return 0
        return ChronoUnit.DAYS.between(
            LocalDate.ofEpochDay(checkInEpochDay),
            LocalDate.ofEpochDay(checkOutEpochDay)
        ).toInt()
    }

    fun epochMillisToEpochDay(millis: Long): Long {
        return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
    }

    fun formatDurationMinutes(minutes: Int?): String {
        if (minutes == null || minutes <= 0) return "—"
        val hours = minutes / 60
        val mins = minutes % 60
        return when {
            hours == 0 -> "${mins}m"
            mins == 0 -> "${hours}h"
            else -> "${hours}h ${mins}m"
        }
    }
}
