package com.example.utils

import com.example.domain.models.Destination

data class ValidationResult(
    val isValid: Boolean,
    val errorMessage: String? = null
)

object Validators {
    fun validateTripBasics(
        name: String,
        startEpochDay: Long,
        endEpochDay: Long,
        travellerCount: Int,
        allowDraft: Boolean = false
    ): ValidationResult {
        if (name.trim().length < 2) {
            return ValidationResult(false, "Trip name must be at least 2 characters.")
        }
        if (name.trim().length > 100) {
            return ValidationResult(false, "Trip name cannot exceed 100 characters.")
        }
        if (!allowDraft) {
            if (startEpochDay <= 0L || endEpochDay <= 0L) {
                return ValidationResult(false, "Please select both starting and ending dates.")
            }
            if (endEpochDay < startEpochDay) {
                return ValidationResult(false, "Ending date cannot be before starting date.")
            }
        } else if (startEpochDay > 0L && endEpochDay > 0L && endEpochDay < startEpochDay) {
            return ValidationResult(false, "Ending date cannot be before starting date.")
        }
        if (travellerCount < 1 || travellerCount > 200) {
            return ValidationResult(false, "Traveller count must be between 1 and 200.")
        }
        return ValidationResult(true)
    }

    fun validateVehicle(
        name: String,
        efficiency: Double?,
        fuelPriceMinor: Long?,
        capacity: Int
    ): ValidationResult {
        if (name.trim().isEmpty()) {
            return ValidationResult(false, "Enter a display name for the vehicle.")
        }
        if (efficiency == null || !efficiency.isFinite() || efficiency <= 0.0) {
            return ValidationResult(false, "Mileage / efficiency must be greater than zero.")
        }
        if (fuelPriceMinor == null || fuelPriceMinor < 0L) {
            return ValidationResult(false, "Fuel / energy price cannot be negative.")
        }
        if (capacity < 1 || capacity > 100) {
            return ValidationResult(false, "Passenger capacity must be between 1 and 100.")
        }
        return ValidationResult(true)
    }

    fun validateExpense(
        description: String,
        amountMinor: Long?
    ): ValidationResult {
        if (description.trim().isEmpty()) {
            return ValidationResult(false, "Please enter an expense description.")
        }
        if (amountMinor == null || amountMinor <= 0L) {
            return ValidationResult(false, "Expense amount must be greater than zero.")
        }
        return ValidationResult(true)
    }

    fun detectDuplicateDestinations(destinations: List<Destination>): List<String> {
        val seen = mutableSetOf<String>()
        val duplicates = mutableListOf<String>()
        for (dest in destinations) {
            val key = dest.placeId?.takeIf { it.isNotBlank() } ?: dest.name.trim().lowercase()
            if (key.isNotEmpty() && !seen.add(key)) {
                duplicates.add(dest.name)
            }
        }
        return duplicates.distinct()
    }
}
