package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.R
import com.example.domain.models.*
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Cloud Firestore synchronization service for TripMate.
 * Always initializes with R.string.firestore_database_id (never default database),
 * enables persistent offline cache, uses FieldValue.serverTimestamp(), and enforces
 * fail-fast auth checks without ever falling back to anonymous auth.
 */
class FirestoreSyncService(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        createConfiguredFirestore(context.applicationContext)
    )

    companion object {
        private const val TAG = "FirestoreSyncService"

        fun createConfiguredFirestore(appContext: Context): FirebaseFirestore {
            val databaseId = appContext.getString(R.string.firestore_database_id)
            val instance = FirebaseFirestore.getInstance(databaseId)
            try {
                val settings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                    .build()
                instance.firestoreSettings = settings
            } catch (e: Exception) {
                Log.w(TAG, "Firestore settings already initialized: ${e.message}")
            }
            return instance
        }
    }

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Cloud Firestore.")
        }
        return uid
    }

    suspend fun upsertUserProfile(profile: UserProfile): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updateMap = mutableMapOf<String, Any>(
                    "displayName" to profile.displayName.take(80).ifBlank { "Traveller" },
                    "defaultCurrency" to profile.defaultCurrency.take(10),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                profile.photoUrl?.take(500)?.let { updateMap["photoUrl"] = it }
                docRef.update(updateMap).await()
            } else {
                val createMap = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to profile.displayName.take(80).ifBlank { "Traveller" },
                    "email" to profile.email.take(200),
                    "defaultCurrency" to profile.defaultCurrency.take(10),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                profile.photoUrl?.take(500)?.let { createMap["photoUrl"] = it }
                docRef.set(createMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeTripsForUser(userId: String): Flow<List<Trip>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "trips"
        emitAll(
            db.collection("trips")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FsTrip::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.toDomain() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val logErr = firestoreError ?: (error as? Exception)
                    if (logErr != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(logErr, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun syncTrip(trip: Trip): Result<Unit> {
        val path = "trips/${trip.id}"
        return try {
            val uid = requireUserId()
            require(trip.id.isNotBlank()) { "Trip ID cannot be blank" }
            val docRef = db.collection("trips").document(trip.id)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existingCreator = snap.getString("creatorUid")
                if (existingCreator != uid) {
                    return Result.failure(SecurityException("Only the trip creator can edit trip details."))
                }
                docRef.update(trip.toFirestoreUpdateMap(existingCreator)).await()
            } else {
                docRef.set(trip.toFirestoreCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTrip(tripId: String): Result<Unit> {
        val path = "trips/$tripId"
        return try {
            requireUserId()
            require(tripId.isNotBlank())
            db.collection("trips").document(tripId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun syncExpense(
        expense: Expense,
        tripCreatorUid: String,
        memberUids: List<String>
    ): Result<Unit> {
        val path = "trips/${expense.tripId}/expenses/${expense.id}"
        return try {
            val uid = requireUserId()
            require(expense.tripId.isNotBlank() && expense.id.isNotBlank())
            val docRef = db.collection("trips").document(expense.tripId)
                .collection("expenses").document(expense.id)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(expense.toFirestoreUpdateMap()).await()
            } else {
                docRef.set(expense.toFirestoreCreateMap(tripCreatorUid, memberUids, uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(tripId: String, expenseId: String): Result<Unit> {
        val path = "trips/$tripId/expenses/$expenseId"
        return try {
            requireUserId()
            db.collection("trips").document(tripId)
                .collection("expenses").document(expenseId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun syncSettlement(
        settlement: Settlement,
        tripCreatorUid: String,
        memberUids: List<String>
    ): Result<Unit> {
        val path = "trips/${settlement.tripId}/settlements/${settlement.id}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("trips").document(settlement.tripId)
                .collection("settlements").document(settlement.id)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "settled" to settlement.isSettled,
                        "confirmedByUid" to uid,
                        "amountMinor" to settlement.amountMinor.coerceAtLeast(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "tripId" to settlement.tripId,
                        "creatorUid" to tripCreatorUid,
                        "memberUids" to (memberUids + tripCreatorUid).distinct().take(50),
                        "fromParticipantId" to settlement.fromParticipantId.take(128),
                        "fromName" to settlement.fromName.take(100),
                        "toParticipantId" to settlement.toParticipantId.take(128),
                        "toName" to settlement.toName.take(100),
                        "amountMinor" to settlement.amountMinor.coerceAtLeast(1L),
                        "settled" to settlement.isSettled,
                        "confirmedByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
