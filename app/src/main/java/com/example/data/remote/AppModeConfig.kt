package com.example.data.remote

/**
 * Central feature-flag configuration for optional external Map / Places / Routes integrations.
 *
 * In API-independent Manual Mode:
 * - No Google Maps API key, Places API key, or Routes backend URL is required.
 * - All routes, segment distances, vehicles, fuel expenses, stays, attractions, restaurants,
 *   activities, fuel stations, itineraries, budgets, and expense splits work offline via Room
 *   and optionally sync with Firebase Authentication & Cloud Firestore.
 * - Opening routes/places in Google Maps uses a zero-API-key Android Intent.
 */
object AppModeConfig {
    const val IS_MANUAL_MODE_ACTIVE: Boolean = true
    const val IS_MAPS_SDK_ENABLED: Boolean = false
    const val IS_PLACES_SDK_ENABLED: Boolean = false
    const val IS_ROUTES_PROXY_ENABLED: Boolean = false

    const val MANUAL_MODE_LABEL: String = "Manual Mode"
    const val MANUAL_MODE_SUBTITLE: String = "API-Independent • Offline Manual Planning"
}
