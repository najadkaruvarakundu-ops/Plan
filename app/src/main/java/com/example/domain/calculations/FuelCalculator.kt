package com.example.domain.calculations

import com.example.domain.models.Expense
import com.example.domain.models.ExpenseCategory
import com.example.domain.models.FuelType
import com.example.domain.models.RouteLeg
import com.example.domain.models.Vehicle
import kotlin.math.roundToLong

data class VehicleFuelCalculation(
    val vehicleId: String,
    val vehicleName: String,
    val fuelType: FuelType,
    val approachDistanceKm: Double,
    val commonRouteDistanceKm: Double,
    val returnDistanceKm: Double,
    val totalDistanceKm: Double,
    val efficiencyKmPerUnit: Double,
    val fuelPriceMinorPerUnit: Long,
    val fuelRequiredUnits: Double?, // Litres, kg, or kWh; null if distance/efficiency missing
    val estimatedFuelCostMinor: Long?,
    val actualFuelCostMinor: Long,
    val costPerKmMinor: Long?,
    val warnings: List<String> = emptyList()
) {
    val hasValidCalculation: Boolean get() = fuelRequiredUnits != null && estimatedFuelCostMinor != null
}

data class GroupFuelSummary(
    val vehicleCalculations: List<VehicleFuelCalculation>,
    val totalTripDistanceKm: Double, // Combined distance across all vehicles
    val commonRouteDistanceKm: Double,
    val totalFuelUnitsByType: Map<FuelType, Double>,
    val totalEstimatedFuelCostMinor: Long,
    val totalActualFuelCostMinor: Long,
    val averageCostPerKmMinor: Long?,
    val warnings: List<String>
)

object FuelCalculator {

    /**
     * Calculates fuel/energy consumption and cost for a single vehicle.
     *
     * Rules enforced:
     * - Petrol/Diesel/CNG: Fuel quantity = Actual distance / Efficiency; Cost = Quantity * Price per unit
     * - Electric: Energy required = Actual distance / km per kWh; Cost = Energy * Price per kWh
     * - Round-trip uses actual return leg distances when available; NEVER blindly doubles outbound distance.
     * - Never fabricates calculations when distance or efficiency is missing or <= 0.
     */
    fun calculateForVehicle(
        vehicle: Vehicle,
        sharedRouteLegs: List<RouteLeg>,
        vehicleSpecificLegs: List<RouteLeg>,
        actualFuelExpensesForVehicle: List<Expense> = emptyList()
    ): VehicleFuelCalculation {
        val warnings = mutableListOf<String>()

        // 1. Common outbound & return legs (actual legs only)
        val sharedOutboundKm = sharedRouteLegs
            .filter { !it.isReturnLeg }
            .mapNotNull { it.distanceKm?.takeIf { d -> d > 0.0 } }
            .sum()

        val sharedReturnKm = sharedRouteLegs
            .filter { it.isReturnLeg }
            .mapNotNull { it.distanceKm?.takeIf { d -> d > 0.0 } }
            .sum()

        // 2. Vehicle-specific approach (start -> meeting point) and return legs
        val specificApproachLegsKm = vehicleSpecificLegs
            .filter { !it.isReturnLeg }
            .mapNotNull { it.distanceKm?.takeIf { d -> d > 0.0 } }
            .sum()

        val specificReturnLegsKm = vehicleSpecificLegs
            .filter { it.isReturnLeg }
            .mapNotNull { it.distanceKm?.takeIf { d -> d > 0.0 } }
            .sum()

        val approachKm = if (specificApproachLegsKm > 0.0) {
            specificApproachLegsKm
        } else {
            vehicle.individualApproachDistanceKm?.takeIf { it > 0.0 } ?: 0.0
        }

        val returnKm = when {
            specificReturnLegsKm > 0.0 -> specificReturnLegsKm
            (vehicle.individualReturnDistanceKm ?: 0.0) > 0.0 -> vehicle.individualReturnDistanceKm!!
            sharedReturnKm > 0.0 -> sharedReturnKm
            else -> 0.0
        }

        val computedTotalKm = if (vehicle.manualTotalDistanceOverrideKm != null && vehicle.manualTotalDistanceOverrideKm > 0.0) {
            vehicle.manualTotalDistanceOverrideKm
        } else {
            approachKm + sharedOutboundKm + returnKm
        }

        val actualFuelMinor = actualFuelExpensesForVehicle
            .filter { it.category == ExpenseCategory.FUEL }
            .sumOf { it.amountMinor }

        if (computedTotalKm <= 0.0) {
            warnings.add("Road distance unavailable for ${vehicle.displayName}. Fetch road routes or enter manual distance.")
        }
        if (vehicle.efficiencyKmPerUnit <= 0.0 || !vehicle.efficiencyKmPerUnit.isFinite()) {
            warnings.add("Valid mileage / efficiency is required for ${vehicle.displayName}.")
        }
        if (vehicle.fuelPriceMinorPerUnit <= 0L) {
            warnings.add("Enter ${vehicle.fuelType.label.lowercase()} price per ${vehicle.fuelType.unitLabel} for ${vehicle.displayName}.")
        }

        val canComputeQty = computedTotalKm > 0.0 && vehicle.efficiencyKmPerUnit > 0.0 && vehicle.efficiencyKmPerUnit.isFinite()
        val fuelQty = if (canComputeQty) computedTotalKm / vehicle.efficiencyKmPerUnit else null

        val estimatedCostMinor = if (fuelQty != null && vehicle.fuelPriceMinorPerUnit > 0L) {
            (fuelQty * vehicle.fuelPriceMinorPerUnit.toDouble()).roundToLong()
        } else {
            null
        }

        val costPerKmMinor = if (estimatedCostMinor != null && computedTotalKm > 0.0) {
            (estimatedCostMinor.toDouble() / computedTotalKm).roundToLong()
        } else {
            null
        }

        return VehicleFuelCalculation(
            vehicleId = vehicle.id,
            vehicleName = vehicle.displayName,
            fuelType = vehicle.fuelType,
            approachDistanceKm = approachKm,
            commonRouteDistanceKm = sharedOutboundKm,
            returnDistanceKm = returnKm,
            totalDistanceKm = computedTotalKm,
            efficiencyKmPerUnit = vehicle.efficiencyKmPerUnit,
            fuelPriceMinorPerUnit = vehicle.fuelPriceMinorPerUnit,
            fuelRequiredUnits = fuelQty,
            estimatedFuelCostMinor = estimatedCostMinor,
            actualFuelCostMinor = actualFuelMinor,
            costPerKmMinor = costPerKmMinor,
            warnings = warnings
        )
    }

    fun calculateGroupFuel(
        vehicles: List<Vehicle>,
        routeLegs: List<RouteLeg>,
        expenses: List<Expense> = emptyList()
    ): GroupFuelSummary {
        val sharedLegs = routeLegs.filter { it.vehicleId == null }
        val commonKm = sharedLegs.mapNotNull { it.distanceKm?.takeIf { d -> d > 0.0 } }.sum()
        val allWarnings = mutableListOf<String>()

        if (vehicles.isEmpty()) {
            return GroupFuelSummary(
                vehicleCalculations = emptyList(),
                totalTripDistanceKm = commonKm,
                commonRouteDistanceKm = commonKm,
                totalFuelUnitsByType = emptyMap(),
                totalEstimatedFuelCostMinor = 0L,
                totalActualFuelCostMinor = expenses.filter { it.category == ExpenseCategory.FUEL }.sumOf { it.amountMinor },
                averageCostPerKmMinor = null,
                warnings = listOf("Add at least one vehicle to calculate fuel or energy expenses.")
            )
        }

        val calcs = vehicles.map { vehicle ->
            val vLegs = routeLegs.filter { it.vehicleId == vehicle.id }
            val vFuelExpenses = expenses.filter { it.category == ExpenseCategory.FUEL && it.vehicleId == vehicle.id }
            calculateForVehicle(vehicle, sharedLegs, vLegs, vFuelExpenses)
        }

        calcs.forEach { allWarnings.addAll(it.warnings) }

        val totalDistanceKm = calcs.sumOf { it.totalDistanceKm }
        val fuelByType = mutableMapOf<FuelType, Double>()
        calcs.forEach { calc ->
            val qty = calc.fuelRequiredUnits
            if (qty != null) {
                fuelByType[calc.fuelType] = (fuelByType[calc.fuelType] ?: 0.0) + qty
            }
        }

        val totalEstimatedFuel = calcs.mapNotNull { it.estimatedFuelCostMinor }.sum()
        val totalActualFuel = expenses.filter { it.category == ExpenseCategory.FUEL }.sumOf { it.amountMinor }

        val avgCostPerKm = if (totalDistanceKm > 0.0 && totalEstimatedFuel > 0L) {
            (totalEstimatedFuel.toDouble() / totalDistanceKm).roundToLong()
        } else {
            null
        }

        return GroupFuelSummary(
            vehicleCalculations = calcs,
            totalTripDistanceKm = totalDistanceKm,
            commonRouteDistanceKm = commonKm,
            totalFuelUnitsByType = fuelByType,
            totalEstimatedFuelCostMinor = totalEstimatedFuel,
            totalActualFuelCostMinor = totalActualFuel,
            averageCostPerKmMinor = avgCostPerKm,
            warnings = allWarnings.distinct()
        )
    }
}
