package com.example.services

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.domain.calculations.GroupExpenseSummary
import com.example.domain.calculations.TripBudgetSummary
import com.example.domain.models.*
import com.example.utils.CurrencyFormatter
import com.example.utils.DateUtils
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

data class TripReportData(
    val trip: Trip,
    val destinations: List<Destination>,
    val vehicles: List<Vehicle>,
    val passengers: List<Passenger>,
    val accommodations: List<Accommodation>,
    val itineraryItems: List<ItineraryItem>,
    val expenses: List<Expense>,
    val budgetSummary: TripBudgetSummary,
    val groupExpenseSummary: GroupExpenseSummary,
    val includeMemberNames: Boolean = true
)

/**
 * Generates clean, print-friendly multi-page PDF trip summaries using native Android PdfDocument
 * and shares them securely via FileProvider.
 */
object PdfReportGenerator {

    private const val PAGE_WIDTH = 595 // A4 @ 72 DPI
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40f

    fun generateTripSummaryPdf(context: Context, data: TripReportData): Result<File> {
        return try {
            val document = PdfDocument()
            var pageNumber = 1
            var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            var page = document.startPage(pageInfo)
            var canvas = page.canvas
            var y = MARGIN

            val titlePaint = Paint().apply {
                color = Color.parseColor("#0D1B2A")
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val sectionPaint = Paint().apply {
                color = Color.parseColor("#0F766E")
                textSize = 13f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val bodyPaint = Paint().apply {
                color = Color.parseColor("#1E293B")
                textSize = 10.5f
                isAntiAlias = true
            }
            val mutedPaint = Paint().apply {
                color = Color.parseColor("#64748B")
                textSize = 9.5f
                isAntiAlias = true
            }
            val linePaint = Paint().apply {
                color = Color.parseColor("#CBD5E1")
                strokeWidth = 1f
            }

            fun ensureSpace(needed: Float) {
                if (y + needed > PAGE_HEIGHT - MARGIN) {
                    document.finishPage(page)
                    pageNumber++
                    pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                    page = document.startPage(pageInfo)
                    canvas = page.canvas
                    y = MARGIN
                }
            }

            fun writeSectionHeader(title: String) {
                ensureSpace(34f)
                y += 10f
                canvas.drawText(title, MARGIN, y, sectionPaint)
                y += 5f
                canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
                y += 14f
            }

            fun writeLine(text: String, paint: Paint = bodyPaint) {
                val maxChars = 88
                val chunks = if (text.length <= maxChars) listOf(text) else text.chunked(maxChars)
                for (chunk in chunks) {
                    ensureSpace(16f)
                    canvas.drawText(chunk, MARGIN, y, paint)
                    y += 14f
                }
            }

            val curr = data.trip.currencyCode

            // Header
            canvas.drawText("TripMate — Trip Summary Report", MARGIN, y + 14f, titlePaint)
            y += 28f
            writeLine("Trip: ${data.trip.name} (${data.trip.tripType.label} • ${data.trip.status.label})", bodyPaint)
            writeLine(
                "Dates: ${DateUtils.formatDateRange(data.trip.startDateEpochDay, data.trip.endDateEpochDay)} " +
                    "(${data.trip.numberOfDays} days) | Travellers: ${data.trip.travellerCount} | Currency: $curr",
                mutedPaint
            )
            if (data.trip.description.isNotBlank()) {
                writeLine("Notes: ${data.trip.description}", mutedPaint)
            }

            // Destinations & Route
            writeSectionHeader("1. DESTINATIONS & ROUTE OVERVIEW")
            if (data.trip.startingLocationName.isNotBlank()) {
                writeLine("Start: ${data.trip.startingLocationName}")
            }
            if (data.trip.meetingPointName.isNotBlank()) {
                writeLine("Shared Meeting Point: ${data.trip.meetingPointName}")
            }
            if (data.destinations.isEmpty()) {
                writeLine("No destinations added yet.", mutedPaint)
            } else {
                data.destinations.sortedBy { it.orderIndex }.forEachIndexed { i, d ->
                    writeLine("${i + 1}. ${d.name}${if (d.address.isNotBlank()) " — ${d.address}" else ""}")
                }
            }
            if (data.trip.returnLocationName.isNotBlank()) {
                writeLine("Return Destination: ${data.trip.returnLocationName}")
            }
            writeLine(
                String.format(
                    Locale.US,
                    "Combined Fleet Distance: %.1f km | Common Route: %.1f km",
                    data.budgetSummary.fuelSummary.totalTripDistanceKm,
                    data.budgetSummary.fuelSummary.commonRouteDistanceKm
                )
            )

            // Vehicles & Fuel
            writeSectionHeader("2. VEHICLES & FUEL CALCULATIONS")
            if (data.budgetSummary.fuelSummary.vehicleCalculations.isEmpty()) {
                writeLine("No vehicles configured.", mutedPaint)
            } else {
                data.budgetSummary.fuelSummary.vehicleCalculations.forEach { calc ->
                    val qtyStr = calc.fuelRequiredUnits?.let {
                        String.format(Locale.US, "%.2f %s", it, calc.fuelType.unitLabel)
                    } ?: "N/A"
                    val costStr = calc.estimatedFuelCostMinor?.let { CurrencyFormatter.format(it, curr) } ?: "N/A"
                    writeLine(
                        "• ${calc.vehicleName} (${calc.fuelType.label}) — ${String.format(Locale.US, "%.1f", calc.totalDistanceKm)} km " +
                            "@ ${calc.efficiencyKmPerUnit} ${calc.fuelType.efficiencyUnit} -> $qtyStr | Est: $costStr"
                    )
                }
                writeLine(
                    "Total Group Fuel (Est): ${CurrencyFormatter.format(data.budgetSummary.estimatedFuelMinor, curr)} | " +
                        "Actual Fuel Logged: ${CurrencyFormatter.format(data.budgetSummary.actualFuelMinor, curr)}"
                )
            }

            // Passengers (respect privacy toggle)
            if (data.includeMemberNames && data.passengers.isNotEmpty()) {
                writeSectionHeader("3. PASSENGERS & VEHICLE ALLOCATION")
                val vehicleMap = data.vehicles.associateBy { it.id }
                data.passengers.forEach { p ->
                    val vName = p.assignedVehicleId?.let { vehicleMap[it]?.displayName } ?: "Unassigned"
                    writeLine("• ${p.name} -> $vName")
                }
            }

            // Accommodations
            writeSectionHeader("4. SAVED ACCOMMODATION")
            if (data.accommodations.isEmpty()) {
                writeLine("No stays saved yet.", mutedPaint)
            } else {
                data.accommodations.forEach { stay ->
                    val rateStr = stay.nightlyRateMinor?.let { CurrencyFormatter.format(it, curr) } ?: "Price not available"
                    writeLine(
                        "• ${stay.propertyName} (${stay.destinationName}) — ${stay.numberOfNights} nights × " +
                            "${stay.numberOfRooms} room(s) @ $rateStr = ${CurrencyFormatter.format(stay.totalStayExpenseMinor, curr)}"
                    )
                }
            }

            // Day-wise Itinerary
            writeSectionHeader("5. DAY-WISE ITINERARY")
            if (data.itineraryItems.isEmpty()) {
                writeLine("No itinerary items planned yet.", mutedPaint)
            } else {
                data.itineraryItems.groupBy { it.dayNumber }.toSortedMap().forEach { (day, items) ->
                    writeLine("Day $day:", sectionPaint)
                    items.sortedBy { it.orderIndex }.forEach { item ->
                        val timeRange = listOf(item.arrivalTime, item.departureTime).filter { it.isNotBlank() }.joinToString(" - ")
                        val feeStr = if (item.activityFeeMinor > 0L) " | Fee: ${CurrencyFormatter.format(item.activityFeeMinor, curr)}" else ""
                        writeLine("  • ${if (timeRange.isNotBlank()) "[$timeRange] " else ""}${item.visitLocation} (${item.destinationName})$feeStr")
                        if (item.notes.isNotBlank()) writeLine("    Note: ${item.notes}", mutedPaint)
                    }
                }
            }

            // Budget & Expenses Breakdown
            writeSectionHeader("6. COMPLETE BUDGET & EXPENSE SUMMARY")
            val b = data.budgetSummary
            writeLine("Total Estimated Trip Cost: ${CurrencyFormatter.format(b.totalEstimatedCostMinor, curr)}")
            writeLine("Total Actual Expenses: ${CurrencyFormatter.format(b.totalActualExpenseMinor, curr)}")
            writeLine("Remaining Budget: ${CurrencyFormatter.format(b.remainingBudgetMinor, curr)}")
            writeLine(
                "Cost Per Person — Estimated: ${CurrencyFormatter.format(b.costPerPersonEstimatedMinor, curr)} | " +
                    "Actual: ${CurrencyFormatter.format(b.costPerPersonActualMinor, curr)}"
            )
            b.costPerKmEstimatedMinor?.let {
                writeLine("Estimated Cost per km: ${CurrencyFormatter.format(it, curr)}/km")
            }
            writeLine(
                "Core Breakdown — Fuel: ${CurrencyFormatter.format(b.estimatedFuelMinor, curr)}, " +
                    "Stays: ${CurrencyFormatter.format(b.estimatedAccommodationMinor, curr)}, " +
                    "Food Budget: ${CurrencyFormatter.format(b.estimatedFoodMinor, curr)}"
            )

            // Group Contributions & Suggested Settlements
            if (data.includeMemberNames && data.groupExpenseSummary.memberBalances.isNotEmpty()) {
                writeSectionHeader("7. GROUP CONTRIBUTIONS & SETTLEMENTS")
                data.groupExpenseSummary.memberBalances.forEach { mb ->
                    val status = when {
                        mb.netBalanceMinor > 0L -> "To receive ${CurrencyFormatter.format(mb.netBalanceMinor, curr)}"
                        mb.netBalanceMinor < 0L -> "Owes ${CurrencyFormatter.format(-mb.netBalanceMinor, curr)}"
                        else -> "Settled"
                    }
                    writeLine(
                        "• ${mb.participantName}: Paid ${CurrencyFormatter.format(mb.totalPaidMinor, curr)} | " +
                            "Share ${CurrencyFormatter.format(mb.totalShareMinor, curr)} | $status"
                    )
                }
                if (data.groupExpenseSummary.suggestedTransfers.isNotEmpty()) {
                    writeLine("Suggested Minimum-Transfer Settlements:", bodyPaint)
                    data.groupExpenseSummary.suggestedTransfers.forEach { t ->
                        writeLine("  -> ${t.fromName} pays ${t.toName}: ${CurrencyFormatter.format(t.amountMinor, curr)}")
                    }
                }
            }

            document.finishPage(page)

            val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
            val safeName = data.trip.name.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(40).ifBlank { "TripMate_Report" }
            val pdfFile = File(reportsDir, "${safeName}_Summary.pdf")
            FileOutputStream(pdfFile).use { out ->
                document.writeTo(out)
            }
            document.close()
            Result.success(pdfFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun sharePdfFile(context: Context, pdfFile: File, tripName: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "TripMate Summary: $tripName")
            putExtra(Intent.EXTRA_TEXT, "Trip summary exported from TripMate.")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share Trip PDF Summary").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun shareItineraryText(context: Context, trip: Trip, items: List<ItineraryItem>) {
        val sb = StringBuilder()
        sb.appendLine("${trip.name} — Itinerary (${DateUtils.formatDateRange(trip.startDateEpochDay, trip.endDateEpochDay)})")
        sb.appendLine()
        items.groupBy { it.dayNumber }.toSortedMap().forEach { (day, dayItems) ->
            sb.appendLine("Day $day:")
            dayItems.sortedBy { it.orderIndex }.forEach { item ->
                val time = listOf(item.arrivalTime, item.departureTime).filter { it.isNotBlank() }.joinToString("-")
                sb.appendLine("• ${if (time.isNotBlank()) "[$time] " else ""}${item.visitLocation} (${item.destinationName})")
                if (item.notes.isNotBlank()) sb.appendLine("  ${item.notes}")
            }
            sb.appendLine()
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "${trip.name} Itinerary")
            putExtra(Intent.EXTRA_TEXT, sb.toString().trim())
        }
        val chooser = Intent.createChooser(intent, "Share Trip Itinerary").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
