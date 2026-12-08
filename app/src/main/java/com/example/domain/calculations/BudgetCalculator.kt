package com.example.domain.calculations

import com.example.domain.models.Accommodation
import com.example.domain.models.Expense
import com.example.domain.models.ExpenseCategory
import com.example.domain.models.ItineraryItem
import com.example.domain.models.RouteLeg
import com.example.domain.models.Trip
import com.example.domain.models.Vehicle
import kotlin.math.roundToLong

data class CategoryExpenseSummary(
    val category: ExpenseCategory,
    val estimatedMinor: Long,
    val actualMinor: Long
)

data class TripBudgetSummary(
    val currencyCode: String,
    val estimatedFuelMinor: Long,
    val actualFuelMinor: Long,
    val estimatedAccommodationMinor: Long,
    val actualAccommodationMinor: Long,
    val estimatedFoodMinor: Long,
    val actualFoodMinor: Long,
    val estimatedActivitiesMinor: Long,
    val actualOtherExpensesMinor: Long,
    val totalEstimatedCostMinor: Long,
    val totalActualExpenseMinor: Long,
    val remainingBudgetMinor: Long,
    val costPerPersonEstimatedMinor: Long,
    val costPerPersonActualMinor: Long,
    val costPerKmEstimatedMinor: Long?,
    val costPerKmActualMinor: Long?,
    val categoryBreakdown: List<CategoryExpenseSummary>,
    val customCategoryTotals: Map<String, Long>,
    val fuelSummary: GroupFuelSummary
)

object BudgetCalculator {

    fun calculateAccommodationExpense(stays: List<Accommodation>): Long {
        return stays.sumOf { stay ->
            val rate = stay.nightlyRateMinor ?: 0L
            if (rate < 0L || stay.numberOfNights <= 0 || stay.numberOfRooms <= 0) 0L
            else rate * stay.numberOfNights * stay.numberOfRooms
        }
    }

    fun calculateFoodBudget(
        dailyFoodPerPersonMinor: Long,
        travellerCount: Int,
        numberOfDays: Int
    ): Long {
        if (dailyFoodPerPersonMinor <= 0L || travellerCount <= 0 || numberOfDays <= 0) return 0L
        return dailyFoodPerPersonMinor * travellerCount * numberOfDays
    }

    fun calculateTripBudget(
        trip: Trip,
        vehicles: List<Vehicle>,
        routeLegs: List<RouteLeg>,
        accommodations: List<Accommodation>,
        itineraryItems: List<ItineraryItem>,
        expenses: List<Expense>
    ): TripBudgetSummary {
        val fuelSummary = FuelCalculator.calculateGroupFuel(vehicles, routeLegs, expenses)
        val estFuel = fuelSummary.totalEstimatedFuelCostMinor
        val actFuel = fuelSummary.totalActualFuelCostMinor

        val estAccommodation = calculateAccommodationExpense(accommodations)
        val actAccommodation = expenses
            .filter { it.category == ExpenseCategory.ACCOMMODATION }
            .sumOf { it.amountMinor }

        val estFood = calculateFoodBudget(
            trip.dailyFoodBudgetPerPersonMinor,
            trip.travellerCount,
            trip.numberOfDays
        )
        val actFood = expenses
            .filter { it.category == ExpenseCategory.FOOD }
            .sumOf { it.amountMinor }

        val estActivities = itineraryItems.sumOf { it.activityFeeMinor.coerceAtLeast(0L) }

        val actNonCore = expenses
            .filter {
                it.category != ExpenseCategory.FUEL &&
                    it.category != ExpenseCategory.ACCOMMODATION &&
                    it.category != ExpenseCategory.FOOD
            }
            .sumOf { it.amountMinor }

        val totalActual = expenses.sumOf { it.amountMinor }

        // Total estimated incorporates planned fuel, stays, food, itinerary activity fees, plus any logged non-core expenses (e.g. tolls, parking, equipment)
        val actualNonActivityOther = expenses
            .filter {
                it.category != ExpenseCategory.FUEL &&
                    it.category != ExpenseCategory.ACCOMMODATION &&
                    it.category != ExpenseCategory.FOOD &&
                    it.category != ExpenseCategory.ACTIVITY_FEES &&
                    it.category != ExpenseCategory.ENTRY_TICKETS
            }
            .sumOf { it.amountMinor }

        val totalEstimated = estFuel + estAccommodation + estFood + estActivities + actualNonActivityOther
        val remaining = totalEstimated - totalActual

        val safeTravellers = trip.travellerCount.coerceAtLeast(1)
        val perPersonEst = totalEstimated / safeTravellers
        val perPersonAct = totalActual / safeTravellers

        val totalKm = fuelSummary.totalTripDistanceKm
        val costPerKmEst = if (totalKm > 0.0 && totalEstimated > 0L) {
            (totalEstimated.toDouble() / totalKm).roundToLong()
        } else null

        val costPerKmAct = if (totalKm > 0.0 && totalActual > 0L) {
            (totalActual.toDouble() / totalKm).roundToLong()
        } else null

        val breakdown = ExpenseCategory.entries.map { category ->
            val actual = expenses.filter { it.category == category }.sumOf { it.amountMinor }
            val estimated = when (category) {
                ExpenseCategory.FUEL -> estFuel
                ExpenseCategory.ACCOMMODATION -> estAccommodation
                ExpenseCategory.FOOD -> estFood
                ExpenseCategory.ACTIVITY_FEES -> estActivities
                else -> actual
            }
            CategoryExpenseSummary(category, estimated, actual)
        }

        val customTotals = expenses
            .filter { !it.customCategoryName.isNullOrBlank() }
            .groupBy { it.customCategoryName!!.trim() }
            .mapValues { (_, list) -> list.sumOf { it.amountMinor } }

        return TripBudgetSummary(
            currencyCode = trip.currencyCode,
            estimatedFuelMinor = estFuel,
            actualFuelMinor = actFuel,
            estimatedAccommodationMinor = estAccommodation,
            actualAccommodationMinor = actAccommodation,
            estimatedFoodMinor = estFood,
            actualFoodMinor = actFood,
            estimatedActivitiesMinor = estActivities,
            actualOtherExpensesMinor = actNonCore,
            totalEstimatedCostMinor = totalEstimated,
            totalActualExpenseMinor = totalActual,
            remainingBudgetMinor = remaining,
            costPerPersonEstimatedMinor = perPersonEst,
            costPerPersonActualMinor = perPersonAct,
            costPerKmEstimatedMinor = costPerKmEst,
            costPerKmActualMinor = costPerKmAct,
            categoryBreakdown = breakdown,
            customCategoryTotals = customTotals,
            fuelSummary = fuelSummary
        )
    }
}
