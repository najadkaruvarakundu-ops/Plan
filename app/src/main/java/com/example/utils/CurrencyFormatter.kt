package com.example.utils

import com.example.domain.models.CurrencyOption
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object CurrencyFormatter {

    /**
     * Converts a user-entered major unit decimal string (e.g., "105.50") to exact minor units (10550L).
     */
    fun parseToMinorUnits(input: String): Long? {
        val cleaned = input.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        val value = cleaned.toDoubleOrNull() ?: return null
        if (!value.isFinite() || value < 0.0) return null
        return (value * 100.0).roundToLong()
    }

    fun minorToMajorDouble(amountMinor: Long): Double = amountMinor / 100.0

    fun format(amountMinor: Long, currencyCode: String = CurrencyOption.INR.code): String {
        val option = CurrencyOption.fromCode(currencyCode)
        val negative = amountMinor < 0
        val absMinor = abs(amountMinor)
        val whole = absMinor / 100L
        val fraction = absMinor % 100L

        val formattedWhole = if (option == CurrencyOption.INR) {
            formatIndianGrouping(whole)
        } else {
            val df = DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US))
            df.format(whole)
        }

        val prefix = if (negative) "-${option.symbol}" else option.symbol
        return if (fraction == 0L) {
            "$prefix$formattedWhole"
        } else {
            "$prefix$formattedWhole.${fraction.toString().padStart(2, '0')}"
        }
    }

    private fun formatIndianGrouping(value: Long): String {
        val s = value.toString()
        if (s.length <= 3) return s
        val lastThree = s.takeLast(3)
        val remaining = s.dropLast(3)
        val sb = StringBuilder()
        var count = 0
        for (i in remaining.length - 1 downTo 0) {
            sb.append(remaining[i])
            count++
            if (count == 2 && i > 0) {
                sb.append(',')
                count = 0
            }
        }
        return "${sb.reverse()},$lastThree"
    }
}
