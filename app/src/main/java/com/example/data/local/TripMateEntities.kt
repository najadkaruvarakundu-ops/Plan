package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.models.*

@Entity(
    tableName = "trips",
    indices = [Index("creatorUid"), Index("status"), Index("updatedAtMillis")]
)
data class TripEntity(
    @PrimaryKey val id: String,
    val creatorUid: String,
    val name: String,
    val description: String,
    val startDateEpochDay: Long,
    val endDateEpochDay: Long,
    val numberOfDays: Int,
    val travellerCount: Int,
    val tripType: String,
    val currencyCode: String,
    val status: String,
    val dailyFoodBudgetPerPersonMinor: Long,
    val startingLocationName: String,
    val startingLat: Double?,
    val startingLng: Double?,
    val meetingPointName: String,
    val meetingPointLat: Double?,
    val meetingPointLng: Double?,
    val returnLocationName: String,
    val returnLat: Double?,
    val returnLng: Double?,
    val isRoundTrip: Boolean,
    val isDraft: Boolean,
    val memberUidsCsv: String,
    val syncState: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(tableName = "trip_members", indices = [Index("tripId")])
data class TripMemberEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val userUid: String,
    val displayName: String,
    val email: String?,
    val role: String,
    val joinedAtMillis: Long
)

@Entity(tableName = "destinations", indices = [Index("tripId"), Index("orderIndex")])
data class DestinationEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val placeId: String?,
    val name: String,
    val address: String,
    val latitude: Double?,
    val longitude: Double?,
    val orderIndex: Int,
    val isStartingPoint: Boolean,
    val isMeetingPoint: Boolean,
    val isReturnPoint: Boolean,
    val notes: String,
    val createdAtMillis: Long
)

@Entity(tableName = "route_legs", indices = [Index("tripId"), Index("vehicleId")])
data class RouteLegEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val vehicleId: String?,
    val fromName: String,
    val toName: String,
    val fromLat: Double?,
    val fromLng: Double?,
    val toLat: Double?,
    val toLng: Double?,
    val distanceKm: Double?,
    val durationMinutes: Int?,
    val encodedPolyline: String?,
    val isReturnLeg: Boolean,
    val isVerifiedRoadRoute: Boolean,
    val orderIndex: Int
)

@Entity(tableName = "vehicles", indices = [Index("tripId")])
data class VehicleEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val displayName: String,
    val category: String,
    val fuelType: String,
    val efficiencyKmPerUnit: Double,
    val fuelPriceMinorPerUnit: Long,
    val passengerCapacity: Int,
    val startingLocationName: String,
    val startingLat: Double?,
    val startingLng: Double?,
    val meetingPointName: String,
    val meetingPointLat: Double?,
    val meetingPointLng: Double?,
    val individualApproachDistanceKm: Double?,
    val individualReturnDistanceKm: Double?,
    val manualTotalDistanceOverrideKm: Double?,
    val notes: String,
    val createdAtMillis: Long
)

@Entity(tableName = "passengers", indices = [Index("tripId"), Index("assignedVehicleId")])
data class PassengerEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val name: String,
    val linkedUserUid: String?,
    val assignedVehicleId: String?,
    val isCreator: Boolean,
    val createdAtMillis: Long
)

@Entity(tableName = "saved_places", indices = [Index("tripId"), Index("category")])
data class SavedPlaceEntity(
    @PrimaryKey val id: String,
    val tripId: String?,
    val destinationId: String?,
    val placeId: String,
    val name: String,
    val category: String,
    val subCategory: String,
    val address: String,
    val latitude: Double?,
    val longitude: Double?,
    val rating: Double?,
    val reviewCount: Int?,
    val distanceMeters: Int?,
    val phoneNumber: String?,
    val websiteUri: String?,
    val openingHoursText: String?,
    val priceLevelText: String?,
    val photoReference: String?,
    val facilitiesCsv: String,
    val verifiedFeeMinor: Long?,
    val manualEstimatedFeeMinor: Long?,
    val manualFuelPriceNote: String?,
    val attributionText: String,
    val savedAtMillis: Long
)

@Entity(tableName = "accommodations", indices = [Index("tripId"), Index("destinationId")])
data class AccommodationEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val destinationId: String,
    val destinationName: String,
    val placeId: String?,
    val propertyName: String,
    val category: String,
    val address: String,
    val rating: Double?,
    val reviewCount: Int?,
    val phoneNumber: String?,
    val websiteUri: String?,
    val checkInEpochDay: Long,
    val checkOutEpochDay: Long,
    val numberOfNights: Int,
    val numberOfRooms: Int,
    val numberOfGuests: Int,
    val nightlyRateMinor: Long?,
    val isEstimatedRate: Boolean,
    val notes: String,
    val createdAtMillis: Long
)

@Entity(tableName = "itinerary_items", indices = [Index("tripId"), Index("dayNumber")])
data class ItineraryItemEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val dayNumber: Int,
    val dateEpochDay: Long,
    val destinationName: String,
    val visitLocation: String,
    val arrivalTime: String,
    val departureTime: String,
    val expectedDurationMinutes: Int,
    val notes: String,
    val activityFeeMinor: Long,
    val mealInfo: String,
    val isRestPeriod: Boolean,
    val linkedStayId: String?,
    val linkedPlaceId: String?,
    val orderIndex: Int,
    val createdAtMillis: Long
)

@Entity(tableName = "expenses", indices = [Index("tripId"), Index("category"), Index("dateEpochDay")])
data class ExpenseEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val description: String,
    val category: String,
    val customCategoryName: String?,
    val amountMinor: Long,
    val dateEpochDay: Long,
    val payerId: String,
    val payerName: String,
    val splitMethod: String,
    val isShared: Boolean,
    val vehicleId: String?,
    val createdByUid: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(tableName = "expense_participants", indices = [Index("expenseId"), Index("tripId")])
data class ExpenseParticipantEntity(
    @PrimaryKey val id: String,
    val expenseId: String,
    val tripId: String,
    val participantId: String,
    val participantName: String,
    val shareAmountMinor: Long
)

@Entity(tableName = "settlements", indices = [Index("tripId")])
data class SettlementEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val fromParticipantId: String,
    val fromName: String,
    val toParticipantId: String,
    val toName: String,
    val amountMinor: Long,
    val isSettled: Boolean,
    val confirmedByUid: String?,
    val updatedAtMillis: Long
)

@Entity(tableName = "checklist_items", indices = [Index("tripId")])
data class ChecklistItemEntity(
    @PrimaryKey val id: String,
    val tripId: String?,
    val templateName: String?,
    val title: String,
    val category: String,
    val isCompleted: Boolean,
    val createdAtMillis: Long
)

@Entity(tableName = "journal_entries", indices = [Index("tripId"), Index("dateEpochDay")])
data class TravelJournalEntryEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val title: String,
    val content: String,
    val dateEpochDay: Long,
    val locationName: String,
    val photoUrisCsv: String,
    val createdByUid: String,
    val createdAtMillis: Long
)

// --- Entity <-> Domain Mappers ---

fun TripEntity.toDomain() = Trip(
    id = id,
    creatorUid = creatorUid,
    name = name,
    description = description,
    startDateEpochDay = startDateEpochDay,
    endDateEpochDay = endDateEpochDay,
    numberOfDays = numberOfDays,
    travellerCount = travellerCount,
    tripType = TripType.fromRaw(tripType),
    currencyCode = currencyCode,
    status = TripStatus.fromRaw(status),
    dailyFoodBudgetPerPersonMinor = dailyFoodBudgetPerPersonMinor,
    startingLocationName = startingLocationName,
    startingLat = startingLat,
    startingLng = startingLng,
    meetingPointName = meetingPointName,
    meetingPointLat = meetingPointLat,
    meetingPointLng = meetingPointLng,
    returnLocationName = returnLocationName,
    returnLat = returnLat,
    returnLng = returnLng,
    isRoundTrip = isRoundTrip,
    isDraft = isDraft,
    memberUids = memberUidsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
    syncState = SyncState.entries.firstOrNull { it.name == syncState } ?: SyncState.LOCAL_ONLY,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)

fun Trip.toEntity() = TripEntity(
    id = id,
    creatorUid = creatorUid,
    name = name,
    description = description,
    startDateEpochDay = startDateEpochDay,
    endDateEpochDay = endDateEpochDay,
    numberOfDays = numberOfDays,
    travellerCount = travellerCount,
    tripType = tripType.name,
    currencyCode = currencyCode,
    status = status.name,
    dailyFoodBudgetPerPersonMinor = dailyFoodBudgetPerPersonMinor,
    startingLocationName = startingLocationName,
    startingLat = startingLat,
    startingLng = startingLng,
    meetingPointName = meetingPointName,
    meetingPointLat = meetingPointLat,
    meetingPointLng = meetingPointLng,
    returnLocationName = returnLocationName,
    returnLat = returnLat,
    returnLng = returnLng,
    isRoundTrip = isRoundTrip,
    isDraft = isDraft,
    memberUidsCsv = memberUids.distinct().joinToString(","),
    syncState = syncState.name,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)

fun TripMemberEntity.toDomain() = TripMember(id, tripId, userUid, displayName, email, GroupRole.fromRaw(role), joinedAtMillis)
fun TripMember.toEntity() = TripMemberEntity(id, tripId, userUid, displayName, email, role.name, joinedAtMillis)

fun DestinationEntity.toDomain() = Destination(id, tripId, placeId, name, address, latitude, longitude, orderIndex, isStartingPoint, isMeetingPoint, isReturnPoint, notes, createdAtMillis)
fun Destination.toEntity() = DestinationEntity(id, tripId, placeId, name, address, latitude, longitude, orderIndex, isStartingPoint, isMeetingPoint, isReturnPoint, notes, createdAtMillis)

fun RouteLegEntity.toDomain() = RouteLeg(id, tripId, vehicleId, fromName, toName, fromLat, fromLng, toLat, toLng, distanceKm, durationMinutes, encodedPolyline, isReturnLeg, isVerifiedRoadRoute, orderIndex)
fun RouteLeg.toEntity() = RouteLegEntity(id, tripId, vehicleId, fromName, toName, fromLat, fromLng, toLat, toLng, distanceKm, durationMinutes, encodedPolyline, isReturnLeg, isVerifiedRoadRoute, orderIndex)

fun VehicleEntity.toDomain() = Vehicle(id, tripId, displayName, VehicleCategory.fromRaw(category), FuelType.fromRaw(fuelType), efficiencyKmPerUnit, fuelPriceMinorPerUnit, passengerCapacity, startingLocationName, startingLat, startingLng, meetingPointName, meetingPointLat, meetingPointLng, individualApproachDistanceKm, individualReturnDistanceKm, manualTotalDistanceOverrideKm, notes, createdAtMillis)
fun Vehicle.toEntity() = VehicleEntity(id, tripId, displayName, category.name, fuelType.name, efficiencyKmPerUnit, fuelPriceMinorPerUnit, passengerCapacity, startingLocationName, startingLat, startingLng, meetingPointName, meetingPointLat, meetingPointLng, individualApproachDistanceKm, individualReturnDistanceKm, manualTotalDistanceOverrideKm, notes, createdAtMillis)

fun PassengerEntity.toDomain() = Passenger(id, tripId, name, linkedUserUid, assignedVehicleId, isCreator, createdAtMillis)
fun Passenger.toEntity() = PassengerEntity(id, tripId, name, linkedUserUid, assignedVehicleId, isCreator, createdAtMillis)

fun SavedPlaceEntity.toDomain() = SavedPlace(
    id, tripId, destinationId, placeId, name, DiscoveryCategory.fromRaw(category), subCategory, address, latitude, longitude,
    rating, reviewCount, distanceMeters, phoneNumber, websiteUri, openingHoursText, priceLevelText, photoReference,
    facilitiesCsv.split("|").map { it.trim() }.filter { it.isNotEmpty() },
    verifiedFeeMinor, manualEstimatedFeeMinor, manualFuelPriceNote, attributionText, savedAtMillis
)

fun SavedPlace.toEntity() = SavedPlaceEntity(
    id, tripId, destinationId, placeId, name, category.name, subCategory, address, latitude, longitude,
    rating, reviewCount, distanceMeters, phoneNumber, websiteUri, openingHoursText, priceLevelText, photoReference,
    facilities.joinToString("|"),
    verifiedFeeMinor, manualEstimatedFeeMinor, manualFuelPriceNote, attributionText, savedAtMillis
)

fun AccommodationEntity.toDomain() = Accommodation(id, tripId, destinationId, destinationName, placeId, propertyName, category, address, rating, reviewCount, phoneNumber, websiteUri, checkInEpochDay, checkOutEpochDay, numberOfNights, numberOfRooms, numberOfGuests, nightlyRateMinor, isEstimatedRate, notes, createdAtMillis)
fun Accommodation.toEntity() = AccommodationEntity(id, tripId, destinationId, destinationName, placeId, propertyName, category, address, rating, reviewCount, phoneNumber, websiteUri, checkInEpochDay, checkOutEpochDay, numberOfNights, numberOfRooms, numberOfGuests, nightlyRateMinor, isEstimatedRate, notes, createdAtMillis)

fun ItineraryItemEntity.toDomain() = ItineraryItem(id, tripId, dayNumber, dateEpochDay, destinationName, visitLocation, arrivalTime, departureTime, expectedDurationMinutes, notes, activityFeeMinor, mealInfo, isRestPeriod, linkedStayId, linkedPlaceId, orderIndex, createdAtMillis)
fun ItineraryItem.toEntity() = ItineraryItemEntity(id, tripId, dayNumber, dateEpochDay, destinationName, visitLocation, arrivalTime, departureTime, expectedDurationMinutes, notes, activityFeeMinor, mealInfo, isRestPeriod, linkedStayId, linkedPlaceId, orderIndex, createdAtMillis)

fun ExpenseEntity.toDomain() = Expense(id, tripId, description, ExpenseCategory.fromRaw(category), customCategoryName, amountMinor, dateEpochDay, payerId, payerName, SplitMethod.fromRaw(splitMethod), isShared, vehicleId, createdByUid, createdAtMillis, updatedAtMillis)
fun Expense.toEntity() = ExpenseEntity(id, tripId, description, category.name, customCategoryName, amountMinor, dateEpochDay, payerId, payerName, splitMethod.name, isShared, vehicleId, createdByUid, createdAtMillis, updatedAtMillis)

fun ExpenseParticipantEntity.toDomain() = ExpenseParticipant(id, expenseId, tripId, participantId, participantName, shareAmountMinor)
fun ExpenseParticipant.toEntity() = ExpenseParticipantEntity(id, expenseId, tripId, participantId, participantName, shareAmountMinor)

fun SettlementEntity.toDomain() = Settlement(id, tripId, fromParticipantId, fromName, toParticipantId, toName, amountMinor, isSettled, confirmedByUid, updatedAtMillis)
fun Settlement.toEntity() = SettlementEntity(id, tripId, fromParticipantId, fromName, toParticipantId, toName, amountMinor, isSettled, confirmedByUid, updatedAtMillis)

fun ChecklistItemEntity.toDomain() = ChecklistItem(id, tripId, templateName, title, category, isCompleted, createdAtMillis)
fun ChecklistItem.toEntity() = ChecklistItemEntity(id, tripId, templateName, title, category, isCompleted, createdAtMillis)

fun TravelJournalEntryEntity.toDomain() = TravelJournalEntry(
    id, tripId, title, content, dateEpochDay, locationName,
    photoUrisCsv.split("|").map { it.trim() }.filter { it.isNotEmpty() },
    createdByUid, createdAtMillis
)

fun TravelJournalEntry.toEntity() = TravelJournalEntryEntity(
    id, tripId, title, content, dateEpochDay, locationName,
    photoUris.joinToString("|"),
    createdByUid, createdAtMillis
)
