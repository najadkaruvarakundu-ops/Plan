package com.example.data.remote

import androidx.annotation.Keep
import com.example.domain.models.*
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * Firestore DTOs strictly aligned 1:1 with /firebase-blueprint.json and /firestore.rules:
 * - @Keep + @IgnoreExtraProperties + all defaults for zero-arg reflection safety
 * - @DocumentId val id: String = "" (NEVER written as an "id" key in payloads)
 * - No Kotlin `is`-prefixed Boolean properties (avoids CustomClassMapper getter mismatch)
 * - Nullable Timestamp? with @ServerTimestamp
 * - toCreateMap() / toUpdateMap() filter out null optional values and write FieldValue.serverTimestamp()
 */

@Keep
@IgnoreExtraProperties
data class FsUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val defaultCurrency: String = "INR",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsTrip(
    @DocumentId val id: String = "",
    val creatorUid: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val description: String = "",
    val startDateEpochDay: Long = 0L,
    val endDateEpochDay: Long = 0L,
    val numberOfDays: Long = 1L,
    val travellerCount: Long = 1L,
    val tripType: String = TripType.ROAD_TRIP.name,
    val currencyCode: String = CurrencyOption.INR.code,
    val status: String = TripStatus.UPCOMING.name,
    val dailyFoodBudgetPerPersonMinor: Long = 0L,
    val startingLocationName: String = "",
    val meetingPointName: String = "",
    val returnLocationName: String = "",
    val roundTrip: Boolean = false,
    val draft: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): Trip = Trip(
        id = id,
        creatorUid = creatorUid,
        name = name,
        description = description,
        startDateEpochDay = startDateEpochDay,
        endDateEpochDay = endDateEpochDay,
        numberOfDays = numberOfDays.toInt(),
        travellerCount = travellerCount.toInt(),
        tripType = TripType.fromRaw(tripType),
        currencyCode = currencyCode,
        status = TripStatus.fromRaw(status),
        dailyFoodBudgetPerPersonMinor = dailyFoodBudgetPerPersonMinor,
        startingLocationName = startingLocationName,
        meetingPointName = meetingPointName,
        returnLocationName = returnLocationName,
        isRoundTrip = roundTrip,
        isDraft = draft,
        memberUids = memberUids,
        syncState = SyncState.SYNCED,
        createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

fun Trip.toFirestoreCreateMap(uid: String): Map<String, Any> {
    val members = (memberUids + uid).distinct().take(50)
    return mapOf(
        "creatorUid" to uid,
        "memberUids" to members,
        "name" to name.trim().take(100),
        "description" to description.take(1000),
        "startDateEpochDay" to startDateEpochDay,
        "endDateEpochDay" to endDateEpochDay,
        "numberOfDays" to numberOfDays.toLong().coerceAtLeast(1L),
        "travellerCount" to travellerCount.toLong().coerceIn(1L, 200L),
        "tripType" to tripType.name,
        "currencyCode" to currencyCode.take(10),
        "status" to status.name,
        "dailyFoodBudgetPerPersonMinor" to dailyFoodBudgetPerPersonMinor.coerceAtLeast(0L),
        "startingLocationName" to startingLocationName.take(200),
        "meetingPointName" to meetingPointName.take(200),
        "returnLocationName" to returnLocationName.take(200),
        "roundTrip" to isRoundTrip,
        "draft" to isDraft,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

fun Trip.toFirestoreUpdateMap(creatorUid: String): Map<String, Any> {
    val members = (memberUids + creatorUid).distinct().take(50)
    return mapOf(
        "memberUids" to members,
        "name" to name.trim().take(100),
        "description" to description.take(1000),
        "startDateEpochDay" to startDateEpochDay,
        "endDateEpochDay" to endDateEpochDay,
        "numberOfDays" to numberOfDays.toLong().coerceAtLeast(1L),
        "travellerCount" to travellerCount.toLong().coerceIn(1L, 200L),
        "tripType" to tripType.name,
        "currencyCode" to currencyCode.take(10),
        "status" to status.name,
        "dailyFoodBudgetPerPersonMinor" to dailyFoodBudgetPerPersonMinor.coerceAtLeast(0L),
        "startingLocationName" to startingLocationName.take(200),
        "meetingPointName" to meetingPointName.take(200),
        "returnLocationName" to returnLocationName.take(200),
        "roundTrip" to isRoundTrip,
        "draft" to isDraft,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FsExpense(
    @DocumentId val id: String = "",
    val tripId: String = "",
    val creatorUid: String = "",
    val memberUids: List<String> = emptyList(),
    val description: String = "",
    val category: String = ExpenseCategory.OTHER.name,
    val customCategoryName: String? = null,
    val amountMinor: Long = 0L,
    val dateEpochDay: Long = 0L,
    val payerId: String = "",
    val payerName: String = "",
    val splitMethod: String = SplitMethod.EQUAL.name,
    val shared: Boolean = true,
    val vehicleId: String? = null,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): Expense = Expense(
        id = id,
        tripId = tripId,
        description = description,
        category = ExpenseCategory.fromRaw(category),
        customCategoryName = customCategoryName,
        amountMinor = amountMinor,
        dateEpochDay = dateEpochDay,
        payerId = payerId,
        payerName = payerName,
        splitMethod = SplitMethod.fromRaw(splitMethod),
        isShared = shared,
        vehicleId = vehicleId,
        createdByUid = createdByUid,
        createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

@Suppress("UNCHECKED_CAST")
fun Expense.toFirestoreCreateMap(
    tripCreatorUid: String,
    memberUids: List<String>,
    authorUid: String
): Map<String, Any> {
    val raw: Map<String, Any?> = mapOf(
        "tripId" to tripId,
        "creatorUid" to tripCreatorUid,
        "memberUids" to (memberUids + tripCreatorUid + authorUid).distinct().take(50),
        "description" to description.trim().take(200),
        "category" to category.name,
        "customCategoryName" to customCategoryName?.trim()?.take(60)?.takeIf { it.isNotEmpty() },
        "amountMinor" to amountMinor.coerceAtLeast(1L),
        "dateEpochDay" to dateEpochDay,
        "payerId" to payerId.take(128),
        "payerName" to payerName.take(100),
        "splitMethod" to splitMethod.name,
        "shared" to isShared,
        "vehicleId" to vehicleId?.take(128)?.takeIf { it.isNotEmpty() },
        "createdByUid" to authorUid,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
    return raw.filterValues { it != null } as Map<String, Any>
}

@Suppress("UNCHECKED_CAST")
fun Expense.toFirestoreUpdateMap(): Map<String, Any> {
    val raw: Map<String, Any?> = mapOf(
        "description" to description.trim().take(200),
        "category" to category.name,
        "customCategoryName" to customCategoryName?.trim()?.take(60)?.takeIf { it.isNotEmpty() },
        "amountMinor" to amountMinor.coerceAtLeast(1L),
        "dateEpochDay" to dateEpochDay,
        "payerId" to payerId.take(128),
        "payerName" to payerName.take(100),
        "splitMethod" to splitMethod.name,
        "shared" to isShared,
        "vehicleId" to vehicleId?.take(128)?.takeIf { it.isNotEmpty() },
        "updatedAt" to FieldValue.serverTimestamp()
    )
    return raw.filterValues { it != null } as Map<String, Any>
}
