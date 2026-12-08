package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.domain.models.DiscoveryCategory
import com.example.domain.models.SavedPlace
import com.google.android.gms.maps.model.LatLng
import com.google.android.libraries.places.api.Places
import com.google.android.libraries.places.api.model.CircularBounds
import com.google.android.libraries.places.api.model.Place
import com.google.android.libraries.places.api.net.FetchPlaceRequest
import com.google.android.libraries.places.api.net.FindAutocompletePredictionsRequest
import com.google.android.libraries.places.api.net.PlacesClient
import com.google.android.libraries.places.api.net.SearchNearbyRequest
import kotlinx.coroutines.tasks.await
import kotlin.math.*

data class PlaceSuggestion(
    val placeId: String,
    val primaryText: String,
    val secondaryText: String,
    val fullText: String
)

data class ResolvedPlace(
    val placeId: String,
    val name: String,
    val address: String,
    val latitude: Double?,
    val longitude: Double?
)

sealed interface DiscoveryResult {
    data object Idle : DiscoveryResult
    data object Loading : DiscoveryResult
    data class NotConfigured(val message: String) : DiscoveryResult
    data class Success(
        val places: List<SavedPlace>,
        val attribution: String = "Powered by Google"
    ) : DiscoveryResult
    data class Empty(val radiusMeters: Int, val message: String) : DiscoveryResult
    data class Error(val message: String) : DiscoveryResult
}

/**
 * Modular Google Places SDK repository.
 * - Never invents live places, prices, availability, or ratings.
 * - Enforces field masks, sensible result limits (max 15), and Google attribution.
 * - Returns DiscoveryResult.NotConfigured clearly when MAPS_API_KEY is absent or placeholder.
 */
class PlacesDiscoveryService(private val appContext: Context) {

    companion object {
        private const val TAG = "PlacesDiscoveryService"
        private const val MAX_NEARBY_RESULTS = 15

        fun isMapsApiKeyConfigured(): Boolean {
            val key = try {
                BuildConfig.MAPS_API_KEY
            } catch (_: Throwable) {
                ""
            }
            return key.isNotBlank() &&
                !key.contains("YOUR_ANDROID_MAPS_API_KEY", ignoreCase = true) &&
                !key.contains("PLACEHOLDER", ignoreCase = true)
        }
    }

    private fun getPlacesClientOrNull(): PlacesClient? {
        if (!isMapsApiKeyConfigured()) return null
        return try {
            if (!Places.isInitialized()) {
                Places.initializeWithNewPlacesApiEnabled(appContext, BuildConfig.MAPS_API_KEY)
            }
            Places.createClient(appContext)
        } catch (e: Exception) {
            Log.w(TAG, "Places SDK initialization failed: ${e.message}")
            null
        }
    }

    suspend fun searchAutocomplete(query: String): Result<List<PlaceSuggestion>> {
        if (query.trim().length < 2) return Result.success(emptyList())
        val client = getPlacesClientOrNull()
            ?: return Result.failure(
                IllegalStateException(
                    "Google Places API key is not configured. Add MAPS_API_KEY in AI Studio Secrets or enter the destination manually."
                )
            )

        return try {
            val request = FindAutocompletePredictionsRequest.builder()
                .setQuery(query.trim())
                .build()
            val response = client.findAutocompletePredictions(request).await()
            val suggestions = response.autocompletePredictions.take(8).map { pred ->
                PlaceSuggestion(
                    placeId = pred.placeId,
                    primaryText = pred.getPrimaryText(null).toString(),
                    secondaryText = pred.getSecondaryText(null).toString(),
                    fullText = pred.getFullText(null).toString()
                )
            }
            Result.success(suggestions)
        } catch (e: Exception) {
            Log.e(TAG, "Autocomplete failed", e)
            Result.failure(e)
        }
    }

    suspend fun fetchPlaceDetails(placeId: String): Result<ResolvedPlace> {
        val client = getPlacesClientOrNull()
            ?: return Result.failure(IllegalStateException("Google Places API key is not configured."))
        return try {
            val fields = listOf(
                Place.Field.ID,
                Place.Field.DISPLAY_NAME,
                Place.Field.FORMATTED_ADDRESS,
                Place.Field.LOCATION
            )
            val request = FetchPlaceRequest.newInstance(placeId, fields)
            val response = client.fetchPlace(request).await()
            val place = response.place
            Result.success(
                ResolvedPlace(
                    placeId = place.id ?: placeId,
                    name = place.displayName ?: "",
                    address = place.formattedAddress ?: "",
                    latitude = place.location?.latitude,
                    longitude = place.location?.longitude
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "FetchPlace failed", e)
            Result.failure(e)
        }
    }

    suspend fun searchNearby(
        latitude: Double,
        longitude: Double,
        category: DiscoveryCategory,
        radiusMeters: Int = category.defaultRadiusMeters
    ): DiscoveryResult {
        val client = getPlacesClientOrNull()
            ?: return DiscoveryResult.NotConfigured(
                "Google Places SDK requires an Android-restricted MAPS_API_KEY configured in AI Studio Secrets (package: com.tripmate.app). Live places are not fabricated when unconfigured — you can still add and save stays or destinations manually."
            )

        val clampedRadius = radiusMeters.coerceIn(500, 50000).toDouble()
        val includedTypes = when (category) {
            DiscoveryCategory.STAYS -> listOf(
                "hotel", "guest_house", "resort_hotel", "hostel", "lodging", "campground", "bed_and_breakfast"
            )
            DiscoveryCategory.ATTRACTIONS -> listOf(
                "tourist_attraction", "national_park", "park", "historical_landmark", "hiking_area"
            )
            DiscoveryCategory.RESTAURANTS -> listOf(
                "restaurant", "cafe", "indian_restaurant", "fast_food_restaurant"
            )
            DiscoveryCategory.ACTIVITIES -> listOf(
                "hiking_area", "campground", "adventure_sports_center", "marina", "park"
            )
            DiscoveryCategory.FUEL -> listOf("gas_station", "electric_vehicle_charging_station")
        }

        val fields = listOf(
            Place.Field.ID,
            Place.Field.DISPLAY_NAME,
            Place.Field.FORMATTED_ADDRESS,
            Place.Field.LOCATION,
            Place.Field.RATING,
            Place.Field.USER_RATING_COUNT,
            Place.Field.NATIONAL_PHONE_NUMBER,
            Place.Field.WEBSITE_URI,
            Place.Field.CURRENT_OPENING_HOURS,
            Place.Field.PRICE_LEVEL,
            Place.Field.PRIMARY_TYPE_DISPLAY_NAME
        )

        return try {
            val circle = CircularBounds.newInstance(LatLng(latitude, longitude), clampedRadius)
            val request = SearchNearbyRequest.builder(circle, fields)
                .setIncludedTypes(includedTypes)
                .setMaxResultCount(MAX_NEARBY_RESULTS)
                .build()

            val response = client.searchNearby(request).await()
            val mapped = response.places.mapNotNull { place ->
                val name = place.displayName ?: return@mapNotNull null
                val loc = place.location
                val dist = if (loc != null) {
                    approxDistanceMeters(latitude, longitude, loc.latitude, loc.longitude)
                } else null

                val priceLevelText = when (place.priceLevel) {
                    0 -> "Free"
                    1 -> "Budget (₹)"
                    2 -> "Moderate (₹₹)"
                    3 -> "Upscale (₹₹₹)"
                    4 -> "Luxury (₹₹₹₹)"
                    else -> null
                }

                SavedPlace(
                    placeId = place.id ?: "",
                    name = name,
                    category = category,
                    subCategory = place.primaryTypeDisplayName ?: category.label,
                    address = place.formattedAddress ?: "Address not listed",
                    latitude = loc?.latitude,
                    longitude = loc?.longitude,
                    rating = place.rating,
                    reviewCount = place.userRatingCount,
                    distanceMeters = dist,
                    phoneNumber = place.nationalPhoneNumber,
                    websiteUri = place.websiteUri?.toString(),
                    openingHoursText = place.currentOpeningHours?.weekdayText?.firstOrNull(),
                    priceLevelText = priceLevelText,
                    verifiedFeeMinor = null, // Never fabricate live room/entry/fuel prices!
                    attributionText = "Powered by Google"
                )
            }.sortedBy { it.distanceMeters ?: Int.MAX_VALUE }

            if (mapped.isEmpty()) {
                DiscoveryResult.Empty(
                    radiusMeters = radiusMeters,
                    message = "No ${category.label.lowercase()} found within ${radiusMeters / 1000} km. Try expanding the search radius."
                )
            } else {
                DiscoveryResult.Success(places = mapped, attribution = "Powered by Google")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Nearby search failed for $category", e)
            val msg = when {
                e.message?.contains("OVER_QUERY_LIMIT", ignoreCase = true) == true ||
                    e.message?.contains("429") == true ->
                    "Google Places API quota reached. Please retry shortly or enter details manually."
                else -> e.localizedMessage ?: "Unable to fetch nearby ${category.label.lowercase()}."
            }
            DiscoveryResult.Error(msg)
        }
    }

    /**
     * Used strictly for proximity sorting of nearby place results — NEVER as driving route distance!
     */
    private fun approxDistanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Int {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2.0) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2.0)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return (r * c).roundToInt()
    }
}
