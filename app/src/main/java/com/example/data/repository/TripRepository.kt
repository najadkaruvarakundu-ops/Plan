package com.example.data.repository

import com.example.data.local.*
import com.example.data.remote.FirestoreSyncService
import com.example.domain.models.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Offline-first repository backed by Room for instant local drafts, offline access,
 * and pending-change tracking, synchronized with Cloud Firestore when authenticated.
 */
class TripRepository(
    private val dao: TripMateDao,
    private val cloudSync: FirestoreSyncService? = null
) {
    // --- Trips ---
    fun observeAllTrips(): Flow<List<Trip>> =
        dao.observeAllTrips().map { list -> list.map { it.toDomain() } }

    fun observeTrip(tripId: String): Flow<Trip?> =
        dao.observeTripById(tripId).map { it?.toDomain() }

    suspend fun saveTrip(trip: Trip, currentUserUid: String?): Result<Trip> {
        val effectiveCreator = trip.creatorUid.ifBlank { currentUserUid ?: "local_guest" }
        val members = if (currentUserUid != null) {
            (trip.memberUids + currentUserUid).distinct()
        } else {
            (trip.memberUids + effectiveCreator).distinct()
        }
        val prepared = trip.copy(
            creatorUid = effectiveCreator,
            memberUids = members,
            syncState = if (currentUserUid != null) SyncState.PENDING else SyncState.LOCAL_ONLY,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertTrip(prepared.toEntity())

        if (currentUserUid != null && cloudSync != null && !prepared.isDraft) {
            val syncRes = cloudSync.syncTrip(prepared)
            if (syncRes.isSuccess) {
                val synced = prepared.copy(syncState = SyncState.SYNCED)
                dao.upsertTrip(synced.toEntity())
                return Result.success(synced)
            }
        }
        return Result.success(prepared)
    }

    suspend fun deleteTrip(tripId: String, currentUserUid: String?): Result<Unit> {
        dao.deleteMembersForTrip(tripId)
        dao.deleteDestinationsForTrip(tripId)
        dao.deleteRouteLegsForTrip(tripId)
        dao.deleteVehiclesForTrip(tripId)
        dao.deletePassengersForTrip(tripId)
        dao.deleteAccommodationsForTrip(tripId)
        dao.deleteItineraryForTrip(tripId)
        dao.deleteParticipantsForTrip(tripId)
        dao.deleteExpensesForTrip(tripId)
        dao.deleteSettlementsForTrip(tripId)
        dao.deleteChecklistForTrip(tripId)
        dao.deleteJournalForTrip(tripId)
        dao.deleteTripById(tripId)

        if (currentUserUid != null && cloudSync != null) {
            cloudSync.deleteTrip(tripId)
        }
        return Result.success(Unit)
    }

    suspend fun syncPendingChanges(currentUserUid: String?): Int {
        if (currentUserUid.isNullOrBlank() || cloudSync == null) return 0
        var syncedCount = 0
        val pending = dao.getPendingSyncTrips().map { it.toDomain() }
        for (trip in pending) {
            if (!trip.isDraft && trip.creatorUid == currentUserUid) {
                val res = cloudSync.syncTrip(trip)
                if (res.isSuccess) {
                    dao.upsertTrip(trip.copy(syncState = SyncState.SYNCED).toEntity())
                    syncedCount++
                }
            }
        }
        return syncedCount
    }

    suspend fun mergeRemoteTrips(remoteTrips: List<Trip>) {
        for (remote in remoteTrips) {
            val local = dao.getTripById(remote.id)?.toDomain()
            if (local == null || remote.updatedAtMillis >= local.updatedAtMillis) {
                dao.upsertTrip(remote.copy(syncState = SyncState.SYNCED).toEntity())
            }
        }
    }

    // --- Members ---
    fun observeMembers(tripId: String): Flow<List<TripMember>> =
        dao.observeMembers(tripId).map { list -> list.map { it.toDomain() } }

    suspend fun saveMember(member: TripMember) = dao.upsertMember(member.toEntity())
    suspend fun deleteMember(memberId: String) = dao.deleteMember(memberId)

    // --- Destinations & Route Legs ---
    fun observeDestinations(tripId: String): Flow<List<Destination>> =
        dao.observeDestinations(tripId).map { list -> list.map { it.toDomain() } }

    fun observeAllDestinations(): Flow<List<Destination>> =
        dao.observeAllDestinations().map { list -> list.map { it.toDomain() } }

    suspend fun replaceDestinations(tripId: String, destinations: List<Destination>) {
        dao.deleteDestinationsForTrip(tripId)
        dao.upsertDestinations(destinations.mapIndexed { idx, d -> d.copy(tripId = tripId, orderIndex = idx).toEntity() })
    }

    suspend fun saveDestination(destination: Destination) = dao.upsertDestination(destination.toEntity())
    suspend fun deleteDestination(destinationId: String) = dao.deleteDestination(destinationId)

    fun observeRouteLegs(tripId: String): Flow<List<RouteLeg>> =
        dao.observeRouteLegs(tripId).map { list -> list.map { it.toDomain() } }

    fun observeAllRouteLegs(): Flow<List<RouteLeg>> =
        dao.observeAllRouteLegs().map { list -> list.map { it.toDomain() } }

    suspend fun replaceRouteLegs(tripId: String, legs: List<RouteLeg>) {
        dao.deleteRouteLegsForTrip(tripId)
        dao.upsertRouteLegs(legs.mapIndexed { idx, leg -> leg.copy(tripId = tripId, orderIndex = idx).toEntity() })
    }

    // --- Vehicles & Passengers ---
    fun observeVehicles(tripId: String): Flow<List<Vehicle>> =
        dao.observeVehicles(tripId).map { list -> list.map { it.toDomain() } }

    fun observeAllVehicles(): Flow<List<Vehicle>> =
        dao.observeAllVehicles().map { list -> list.map { it.toDomain() } }

    suspend fun saveVehicle(vehicle: Vehicle) = dao.upsertVehicle(vehicle.toEntity())
    suspend fun deleteVehicle(vehicleId: String) = dao.deleteVehicle(vehicleId)

    fun observePassengers(tripId: String): Flow<List<Passenger>> =
        dao.observePassengers(tripId).map { list -> list.map { it.toDomain() } }

    suspend fun savePassenger(passenger: Passenger) = dao.upsertPassenger(passenger.toEntity())
    suspend fun deletePassenger(passengerId: String) = dao.deletePassenger(passengerId)

    // --- Saved Places & Accommodations ---
    fun observeAllSavedPlaces(): Flow<List<SavedPlace>> =
        dao.observeAllSavedPlaces().map { list -> list.map { it.toDomain() } }

    fun observeSavedPlacesForTrip(tripId: String): Flow<List<SavedPlace>> =
        dao.observeSavedPlacesForTrip(tripId).map { list -> list.map { it.toDomain() } }

    suspend fun savePlace(place: SavedPlace) = dao.upsertSavedPlace(place.toEntity())
    suspend fun deleteSavedPlace(id: String) = dao.deleteSavedPlace(id)

    fun observeAccommodations(tripId: String): Flow<List<Accommodation>> =
        dao.observeAccommodations(tripId).map { list -> list.map { it.toDomain() } }

    fun observeAllAccommodations(): Flow<List<Accommodation>> =
        dao.observeAllAccommodations().map { list -> list.map { it.toDomain() } }

    suspend fun saveAccommodation(stay: Accommodation) = dao.upsertAccommodation(stay.toEntity())
    suspend fun deleteAccommodation(stayId: String) = dao.deleteAccommodation(stayId)

    // --- Itinerary ---
    fun observeItinerary(tripId: String): Flow<List<ItineraryItem>> =
        dao.observeItineraryItems(tripId).map { list -> list.map { it.toDomain() } }

    fun observeAllItineraryItems(): Flow<List<ItineraryItem>> =
        dao.observeAllItineraryItems().map { list -> list.map { it.toDomain() } }

    suspend fun saveItineraryItem(item: ItineraryItem) = dao.upsertItineraryItem(item.toEntity())
    suspend fun saveItineraryItems(items: List<ItineraryItem>) = dao.upsertItineraryItems(items.map { it.toEntity() })
    suspend fun deleteItineraryItem(itemId: String) = dao.deleteItineraryItem(itemId)

    // --- Expenses & Splitting & Settlements ---
    fun observeExpenses(tripId: String): Flow<List<Expense>> =
        dao.observeExpenses(tripId).map { list -> list.map { it.toDomain() } }

    fun observeAllExpenses(): Flow<List<Expense>> =
        dao.observeAllExpenses().map { list -> list.map { it.toDomain() } }

    fun observeExpenseParticipants(tripId: String): Flow<List<ExpenseParticipant>> =
        dao.observeExpenseParticipants(tripId).map { list -> list.map { it.toDomain() } }

    suspend fun saveExpense(
        expense: Expense,
        participants: List<ExpenseParticipant>,
        trip: Trip?,
        currentUserUid: String?
    ): Result<Unit> {
        val updated = expense.copy(
            createdByUid = expense.createdByUid.ifBlank { currentUserUid ?: "local_guest" },
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertExpense(updated.toEntity())
        dao.deleteParticipantsForExpense(updated.id)
        if (participants.isNotEmpty()) {
            dao.upsertExpenseParticipants(participants.map { it.copy(expenseId = updated.id, tripId = updated.tripId).toEntity() })
        }
        if (currentUserUid != null && cloudSync != null && trip != null && !trip.isDraft) {
            cloudSync.syncExpense(updated, trip.creatorUid, trip.memberUids)
        }
        return Result.success(Unit)
    }

    suspend fun deleteExpense(tripId: String, expenseId: String, currentUserUid: String?): Result<Unit> {
        dao.deleteParticipantsForExpense(expenseId)
        dao.deleteExpense(expenseId)
        if (currentUserUid != null && cloudSync != null) {
            cloudSync.deleteExpense(tripId, expenseId)
        }
        return Result.success(Unit)
    }

    fun observeSettlements(tripId: String): Flow<List<Settlement>> =
        dao.observeSettlements(tripId).map { list -> list.map { it.toDomain() } }

    suspend fun saveSettlement(
        settlement: Settlement,
        trip: Trip?,
        currentUserUid: String?
    ): Result<Unit> {
        dao.upsertSettlement(settlement.toEntity())
        if (currentUserUid != null && cloudSync != null && trip != null && !trip.isDraft) {
            cloudSync.syncSettlement(settlement, trip.creatorUid, trip.memberUids)
        }
        return Result.success(Unit)
    }

    // --- Checklist & Journal ---
    fun observeChecklist(tripId: String): Flow<List<ChecklistItem>> =
        dao.observeChecklistForTrip(tripId).map { list -> list.map { it.toDomain() } }

    fun observeChecklistTemplates(): Flow<List<ChecklistItem>> =
        dao.observeChecklistTemplates().map { list -> list.map { it.toDomain() } }

    suspend fun saveChecklistItem(item: ChecklistItem) = dao.upsertChecklistItem(item.toEntity())
    suspend fun saveChecklistItems(items: List<ChecklistItem>) = dao.upsertChecklistItems(items.map { it.toEntity() })
    suspend fun deleteChecklistItem(id: String) = dao.deleteChecklistItem(id)

    fun observeJournal(tripId: String): Flow<List<TravelJournalEntry>> =
        dao.observeJournalForTrip(tripId).map { list -> list.map { it.toDomain() } }

    suspend fun saveJournalEntry(entry: TravelJournalEntry) = dao.upsertJournalEntry(entry.toEntity())
    suspend fun deleteJournalEntry(id: String) = dao.deleteJournalEntry(id)

    suspend fun seedDefaultChecklistTemplatesIfEmpty(existing: List<ChecklistItem>) {
        if (existing.isNotEmpty()) return
        val defaults = listOf(
            ChecklistItem(tripId = null, templateName = "Road Trip Essentials", title = "Driving license, RC & insurance documents", category = "Documents"),
            ChecklistItem(tripId = null, templateName = "Road Trip Essentials", title = "Vehicle tire pressure & spare wheel check", category = "Vehicle"),
            ChecklistItem(tripId = null, templateName = "Road Trip Essentials", title = "First-aid kit & basic medicines", category = "Safety"),
            ChecklistItem(tripId = null, templateName = "Road Trip Essentials", title = "Power bank, charging cables & phone mount", category = "Electronics"),
            ChecklistItem(tripId = null, templateName = "Road Trip Essentials", title = "FASTag balance & emergency cash", category = "Finance"),
            ChecklistItem(tripId = null, templateName = "Bike Touring Kit", title = "ISI/DOT helmet, riding jacket & gloves", category = "Gear"),
            ChecklistItem(tripId = null, templateName = "Bike Touring Kit", title = "Puncture repair kit & chain lube", category = "Vehicle"),
            ChecklistItem(tripId = null, templateName = "Bike Touring Kit", title = "Rain gear & waterproof saddle bag cover", category = "Gear")
        )
        dao.upsertChecklistItems(defaults.map { it.toEntity() })
    }
}
