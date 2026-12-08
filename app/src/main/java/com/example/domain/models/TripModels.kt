package com.example.domain.models

import java.util.UUID

/**
 * All monetary amounts are represented in integer minor units (e.g., paise for INR, cents for USD:
 * ₹105.50 = 10550L) to eliminate floating-point rounding drift.
 */

data class UserProfile(
    val uid: String = "",
    val displayName: String = "Traveller",
    val email: String = "",
    val photoUrl: String? = null,
    val defaultCurrency: String = CurrencyOption.INR.code,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class Trip(
    val id: String = UUID.randomUUID().toString(),
    val creatorUid: String = "",
    val name: String = "",
    val description: String = "",
    val startDateEpochDay: Long = 0L,
    val endDateEpochDay: Long = 0L,
    val numberOfDays: Int = 1,
    val travellerCount: Int = 1,
    val tripType: TripType = TripType.ROAD_TRIP,
    val currencyCode: String = CurrencyOption.INR.code,
    val status: TripStatus = TripStatus.UPCOMING,
    val dailyFoodBudgetPerPersonMinor: Long = 0L,
    val startingLocationName: String = "",
    val startingLat: Double? = null,
    val startingLng: Double? = null,
    val meetingPointName: String = "",
    val meetingPointLat: Double? = null,
    val meetingPointLng: Double? = null,
    val returnLocationName: String = "",
    val returnLat: Double? = null,
    val returnLng: Double? = null,
    val isRoundTrip: Boolean = false,
    val isDraft: Boolean = false,
    val memberUids: List<String> = emptyList(),
    val syncState: SyncState = SyncState.LOCAL_ONLY,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class TripMember(
    val id: String = UUID.randomUUID().toString(),
    val tripId: String = "",
    val userUid: String = "",
    val displayName: String = "",
    val email: String? = null,
    val role: GroupRole = GroupRole.MEMBER,
    val joinedAtMillis: Long = System.currentTimeMillis()
)

data class Destination(
    val id: String = UUID.randomUUID().toString(),
    val tripId: String = "",
    val placeId: String? = null,
    val name: String = "",
    val address: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val orderIndex: Int = 0,
    val isStartingPoint: Boolean = false,
    val isMeetingPoint: Boolean = false,
    val isReturnPoint: Boolean = false,
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class RouteLeg(
    val id: String = UUID.randomUUID().toString(),
    val tripId: String = "",
    val vehicleId: String? = null, // null = shared common route leg; non-null = vehicle-specific approach/return leg
    val fromName: String = "",
    val toName: String = "",
    val fromLat: Double? = null,
    val fromLng: Double? = null,
    val toLat: Double? = null,
    val toLng: Double? = null,
    val distanceKm: Double? = null, // Actual driving distance from Routes API or manual entry; never straight-line
    val durationMinutes: Int? = null,
    val encodedPolyline: String? = null,
    val isReturnLeg: Boolean = false,
    val isVerifiedRoadRoute: Boolean = false,
    val orderIndex: Int = 0
)

data class Vehicle(
    val id: String = UUID.randomUUID().toString(),
    val tripId: String = "",
    val displayName: String = "",
    val category: VehicleCategory = VehicleCategory.CAR,
    val fuelType: FuelType = FuelType.PETROL,
    val efficiencyKmPerUnit: Double = 15.0,
    val fuelPriceMinorPerUnit: Long = 0L, // User-editable; never hardcoded as live price
    val passengerCapacity: Int = 4,
    val startingLocationName: String = "",
    val startingLat: Double? = null,
    val startingLng: Double? = null,
    val meetingPointName: String = "",
    val meetingPointLat: Double? = null,
    val meetingPointLng: Double? = null,
    val individualApproachDistanceKm: Double? = null, // Distance from vehicle start to meeting point
    val individualReturnDistanceKm: Double? = null, // Actual return distance from last stop / meeting point back to vehicle home
    val manualTotalDistanceOverrideKm: Double? = null, // Optional manual road distance if Routes proxy is not configured
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class Passenger(
    val id: String = UUID.randomUUID().toString(),
    val tripId: String = "",
    val name: String = "",
    val linkedUserUid: String? = null,
    val assignedVehicleId: String? = null,
    val isCreator: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class SavedPlace(
    val id: String = UUID.randomUUID().toString(),
    val tripId: String? = null,
    val destinationId: String? = null,
    val placeId: String = "",
    val name: String = "",
    val category: DiscoveryCategory = DiscoveryCategory.ATTRACTIONS,
    val subCategory: String = "",
    val address: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val rating: Double? = null,
    val reviewCount: Int? = null,
    val distanceMeters: Int? = null,
    val phoneNumber: String? = null,
    val websiteUri: String? = null,
    val openingHoursText: String? = null,
    val priceLevelText: String? = null,
    val photoReference: String? = null,
    val facilities: List<String> = emptyList(),
    val verifiedFeeMinor: Long? = null,
    val manualEstimatedFeeMinor: Long? = null,
    val manualFuelPriceNote: String? = null,
    val attributionText: String = "Powered by Google",
    val savedAtMillis: Long = System.currentTimeMillis()
)

data class Accommodation(
    val id: String = UUID.randomUUID().toString(),
    val tripId: String = "",
    val destinationId: String = "",
    val destinationName: String = "",
    val placeId: String? = null,
    val propertyName: String = "",
    val category: String = "Hotel",
    val address: String = "",
    val rating: Double? = null,
    val reviewCount: Int? = null,
    val phoneNumber: String? = null,
    val websiteUri: String? = null,
    val checkInEpochDay: Long = 0L,
    val checkOutEpochDay: Long = 0L,
    val numberOfNights: Int = 1,
    val numberOfRooms: Int = 1,
    val numberOfGuests: Int = 1,
    val nightlyRateMinor: Long? = null, // null means "Price not available" until user enters an estimate
    val isEstimatedRate: Boolean = true,
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    val totalStayExpenseMinor: Long
        get() = (nightlyRateMinor ?: 0L) * numberOfNights.coerceAtLeast(0) * numberOfRooms.coerceAtLeast(0)
}

data class ItineraryItem(
    val id: String = UUID.randomUUID().toString(),
    val tripId: String = "",
    val dayNumber: Int = 1,
    val dateEpochDay: Long = 0L,
    val destinationName: String = "",
    val visitLocation: String = "",
    val arrivalTime: String = "",
    val departureTime: String = "",
    val expectedDurationMinutes: Int = 60,
    val notes: String = "",
    val activityFeeMinor: Long = 0L,
    val mealInfo: String = "",
    val isRestPeriod: Boolean = false,
    val linkedStayId: String? = null,
    val linkedPlaceId: String? = null,
    val orderIndex: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class Expense(
    val id: String = UUID.randomUUID().toString(),
    val tripId: String = "",
    val description: String = "",
    val category: ExpenseCategory = ExpenseCategory.OTHER,
    val customCategoryName: String? = null,
    val amountMinor: Long = 0L,
    val dateEpochDay: Long = 0L,
    val payerId: String = "",
    val payerName: String = "",
    val splitMethod: SplitMethod = SplitMethod.EQUAL,
    val isShared: Boolean = true,
    val vehicleId: String? = null,
    val createdByUid: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class ExpenseParticipant(
    val id: String = UUID.randomUUID().toString(),
    val expenseId: String = "",
    val tripId: String = "",
    val participantId: String = "",
    val participantName: String = "",
    val shareAmountMinor: Long = 0L
)

data class Settlement(
    val id: String = UUID.randomUUID().toString(),
    val tripId: String = "",
    val fromParticipantId: String = "",
    val fromName: String = "",
    val toParticipantId: String = "",
    val toName: String = "",
    val amountMinor: Long = 0L,
    val isSettled: Boolean = false,
    val confirmedByUid: String? = null,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class ChecklistItem(
    val id: String = UUID.randomUUID().toString(),
    val tripId: String? = null, // null = reusable template item
    val templateName: String? = null,
    val title: String = "",
    val category: String = "Essentials",
    val isCompleted: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class TravelJournalEntry(
    val id: String = UUID.randomUUID().toString(),
    val tripId: String = "",
    val title: String = "",
    val content: String = "",
    val dateEpochDay: Long = 0L,
    val locationName: String = "",
    val photoUris: List<String> = emptyList(),
    val createdByUid: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)
