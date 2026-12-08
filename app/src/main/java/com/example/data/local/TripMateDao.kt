package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TripMateDao {

    // Trips
    @Query("SELECT * FROM trips ORDER BY updatedAtMillis DESC")
    fun observeAllTrips(): Flow<List<TripEntity>>

    @Query("SELECT * FROM trips WHERE id = :tripId LIMIT 1")
    fun observeTripById(tripId: String): Flow<TripEntity?>

    @Query("SELECT * FROM trips WHERE id = :tripId LIMIT 1")
    suspend fun getTripById(tripId: String): TripEntity?

    @Query("SELECT * FROM trips WHERE syncState = 'PENDING'")
    suspend fun getPendingSyncTrips(): List<TripEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrip(trip: TripEntity)

    @Query("DELETE FROM trips WHERE id = :tripId")
    suspend fun deleteTripById(tripId: String)

    // Members
    @Query("SELECT * FROM trip_members WHERE tripId = :tripId ORDER BY joinedAtMillis ASC")
    fun observeMembers(tripId: String): Flow<List<TripMemberEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMember(member: TripMemberEntity)

    @Query("DELETE FROM trip_members WHERE id = :memberId")
    suspend fun deleteMember(memberId: String)

    @Query("DELETE FROM trip_members WHERE tripId = :tripId")
    suspend fun deleteMembersForTrip(tripId: String)

    // Destinations
    @Query("SELECT * FROM destinations WHERE tripId = :tripId ORDER BY orderIndex ASC")
    fun observeDestinations(tripId: String): Flow<List<DestinationEntity>>

    @Query("SELECT * FROM destinations ORDER BY createdAtMillis DESC")
    fun observeAllDestinations(): Flow<List<DestinationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDestination(destination: DestinationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDestinations(destinations: List<DestinationEntity>)

    @Query("DELETE FROM destinations WHERE id = :destinationId")
    suspend fun deleteDestination(destinationId: String)

    @Query("DELETE FROM destinations WHERE tripId = :tripId")
    suspend fun deleteDestinationsForTrip(tripId: String)

    // Route Legs
    @Query("SELECT * FROM route_legs WHERE tripId = :tripId ORDER BY orderIndex ASC")
    fun observeRouteLegs(tripId: String): Flow<List<RouteLegEntity>>

    @Query("SELECT * FROM route_legs")
    fun observeAllRouteLegs(): Flow<List<RouteLegEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRouteLegs(legs: List<RouteLegEntity>)

    @Query("DELETE FROM route_legs WHERE tripId = :tripId")
    suspend fun deleteRouteLegsForTrip(tripId: String)

    // Vehicles
    @Query("SELECT * FROM vehicles WHERE tripId = :tripId ORDER BY createdAtMillis ASC")
    fun observeVehicles(tripId: String): Flow<List<VehicleEntity>>

    @Query("SELECT * FROM vehicles ORDER BY createdAtMillis DESC")
    fun observeAllVehicles(): Flow<List<VehicleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVehicle(vehicle: VehicleEntity)

    @Query("DELETE FROM vehicles WHERE id = :vehicleId")
    suspend fun deleteVehicle(vehicleId: String)

    @Query("DELETE FROM vehicles WHERE tripId = :tripId")
    suspend fun deleteVehiclesForTrip(tripId: String)

    // Passengers
    @Query("SELECT * FROM passengers WHERE tripId = :tripId ORDER BY createdAtMillis ASC")
    fun observePassengers(tripId: String): Flow<List<PassengerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPassenger(passenger: PassengerEntity)

    @Query("DELETE FROM passengers WHERE id = :passengerId")
    suspend fun deletePassenger(passengerId: String)

    @Query("DELETE FROM passengers WHERE tripId = :tripId")
    suspend fun deletePassengersForTrip(tripId: String)

    // Saved Places
    @Query("SELECT * FROM saved_places ORDER BY savedAtMillis DESC")
    fun observeAllSavedPlaces(): Flow<List<SavedPlaceEntity>>

    @Query("SELECT * FROM saved_places WHERE tripId = :tripId ORDER BY savedAtMillis DESC")
    fun observeSavedPlacesForTrip(tripId: String): Flow<List<SavedPlaceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedPlace(place: SavedPlaceEntity)

    @Query("DELETE FROM saved_places WHERE id = :id")
    suspend fun deleteSavedPlace(id: String)

    // Accommodations
    @Query("SELECT * FROM accommodations WHERE tripId = :tripId ORDER BY checkInEpochDay ASC")
    fun observeAccommodations(tripId: String): Flow<List<AccommodationEntity>>

    @Query("SELECT * FROM accommodations ORDER BY createdAtMillis DESC")
    fun observeAllAccommodations(): Flow<List<AccommodationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccommodation(stay: AccommodationEntity)

    @Query("DELETE FROM accommodations WHERE id = :stayId")
    suspend fun deleteAccommodation(stayId: String)

    @Query("DELETE FROM accommodations WHERE tripId = :tripId")
    suspend fun deleteAccommodationsForTrip(tripId: String)

    // Itinerary Items
    @Query("SELECT * FROM itinerary_items WHERE tripId = :tripId ORDER BY dayNumber ASC, orderIndex ASC")
    fun observeItineraryItems(tripId: String): Flow<List<ItineraryItemEntity>>

    @Query("SELECT * FROM itinerary_items")
    fun observeAllItineraryItems(): Flow<List<ItineraryItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItineraryItem(item: ItineraryItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItineraryItems(items: List<ItineraryItemEntity>)

    @Query("DELETE FROM itinerary_items WHERE id = :itemId")
    suspend fun deleteItineraryItem(itemId: String)

    @Query("DELETE FROM itinerary_items WHERE tripId = :tripId")
    suspend fun deleteItineraryForTrip(tripId: String)

    // Expenses & Participants
    @Query("SELECT * FROM expenses WHERE tripId = :tripId ORDER BY dateEpochDay DESC, createdAtMillis DESC")
    fun observeExpenses(tripId: String): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses ORDER BY dateEpochDay DESC, createdAtMillis DESC")
    fun observeAllExpenses(): Flow<List<ExpenseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpense(expense: ExpenseEntity)

    @Query("DELETE FROM expenses WHERE id = :expenseId")
    suspend fun deleteExpense(expenseId: String)

    @Query("DELETE FROM expenses WHERE tripId = :tripId")
    suspend fun deleteExpensesForTrip(tripId: String)

    @Query("SELECT * FROM expense_participants WHERE tripId = :tripId")
    fun observeExpenseParticipants(tripId: String): Flow<List<ExpenseParticipantEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpenseParticipants(participants: List<ExpenseParticipantEntity>)

    @Query("DELETE FROM expense_participants WHERE expenseId = :expenseId")
    suspend fun deleteParticipantsForExpense(expenseId: String)

    @Query("DELETE FROM expense_participants WHERE tripId = :tripId")
    suspend fun deleteParticipantsForTrip(tripId: String)

    // Settlements
    @Query("SELECT * FROM settlements WHERE tripId = :tripId ORDER BY updatedAtMillis DESC")
    fun observeSettlements(tripId: String): Flow<List<SettlementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettlement(settlement: SettlementEntity)

    @Query("DELETE FROM settlements WHERE id = :id")
    suspend fun deleteSettlement(id: String)

    @Query("DELETE FROM settlements WHERE tripId = :tripId")
    suspend fun deleteSettlementsForTrip(tripId: String)

    // Checklist Items
    @Query("SELECT * FROM checklist_items WHERE tripId = :tripId ORDER BY isCompleted ASC, createdAtMillis ASC")
    fun observeChecklistForTrip(tripId: String): Flow<List<ChecklistItemEntity>>

    @Query("SELECT * FROM checklist_items WHERE tripId IS NULL ORDER BY templateName ASC, createdAtMillis ASC")
    fun observeChecklistTemplates(): Flow<List<ChecklistItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChecklistItem(item: ChecklistItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChecklistItems(items: List<ChecklistItemEntity>)

    @Query("DELETE FROM checklist_items WHERE id = :id")
    suspend fun deleteChecklistItem(id: String)

    @Query("DELETE FROM checklist_items WHERE tripId = :tripId")
    suspend fun deleteChecklistForTrip(tripId: String)

    // Journal Entries
    @Query("SELECT * FROM journal_entries WHERE tripId = :tripId ORDER BY dateEpochDay DESC, createdAtMillis DESC")
    fun observeJournalForTrip(tripId: String): Flow<List<TravelJournalEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertJournalEntry(entry: TravelJournalEntryEntity)

    @Query("DELETE FROM journal_entries WHERE id = :id")
    suspend fun deleteJournalEntry(id: String)

    @Query("DELETE FROM journal_entries WHERE tripId = :tripId")
    suspend fun deleteJournalForTrip(tripId: String)
}
