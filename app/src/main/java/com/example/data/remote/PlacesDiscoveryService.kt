package com.example.data.remote

import android.content.Context
import com.example.domain.models.DiscoveryCategory
import com.example.domain.models.SavedPlace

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
    data class ManualMode(val message: String) : DiscoveryResult
    data class NotConfigured(val message: String) : DiscoveryResult
    data class Success(
        val places: List<SavedPlace>,
        val attribution: String = "Manual Entry"
    ) : DiscoveryResult
    data class Empty(val radiusMeters: Int, val message: String) : DiscoveryResult
    data class Error(val message: String) : DiscoveryResult
}

/**
 * Modular contract for location autocomplete and nearby place discovery.
 *
 * In Manual Mode, [ManualModePlacesProvider] operates with zero external API keys
 * and never invents fake places, live hotel availability, prices, or ratings.
 * A future Google Places SDK implementation can be swapped in via constructor injection
 * once Maps/Places SDK dependencies are re-enabled.
 */
interface PlacesProvider {
    val isLiveApiEnabled: Boolean
    suspend fun searchAutocomplete(query: String): Result<List<PlaceSuggestion>>
    suspend fun fetchPlaceDetails(placeId: String): Result<ResolvedPlace>
    suspend fun searchNearby(
        latitude: Double,
        longitude: Double,
        category: DiscoveryCategory,
        radiusMeters: Int = category.defaultRadiusMeters
    ): DiscoveryResult
}

/**
 * Default API-independent provider used when TripMate runs in Manual Mode.
 * Never fabricates live places, hotel prices, availability, or ratings.
 */
class ManualModePlacesProvider : PlacesProvider {
    override val isLiveApiEnabled: Boolean = false

    override suspend fun searchAutocomplete(query: String): Result<List<PlaceSuggestion>> =
        Result.success(emptyList())

    override suspend fun fetchPlaceDetails(placeId: String): Result<ResolvedPlace> =
        Result.failure(
            IllegalStateException("Manual Mode is active. Enter location details manually.")
        )

    override suspend fun searchNearby(
        latitude: Double,
        longitude: Double,
        category: DiscoveryCategory,
        radiusMeters: Int
    ): DiscoveryResult = DiscoveryResult.ManualMode(
        "Manual Mode is active (no Google Places API key required). Add your own ${category.label.lowercase()} manually below — TripMate never shows fake live places, availability, prices, or ratings."
    )
}

/**
 * Facade retained for ViewModel and architecture compatibility.
 * Delegates to [PlacesProvider] (defaults to [ManualModePlacesProvider] in Manual Mode).
 */
class PlacesDiscoveryService(
    @Suppress("UNUSED_PARAMETER") private val appContext: Context? = null,
    private val provider: PlacesProvider = ManualModePlacesProvider()
) : PlacesProvider by provider {

    companion object {
        fun isMapsApiKeyConfigured(): Boolean = AppModeConfig.IS_MAPS_SDK_ENABLED && AppModeConfig.IS_PLACES_SDK_ENABLED
    }
}
