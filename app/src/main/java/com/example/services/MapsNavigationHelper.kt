package com.example.services

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.domain.models.Destination

object MapsNavigationHelper {

    fun buildGoogleMapsDirectionsUri(
        origin: String,
        stops: List<String>,
        destination: String,
        travelMode: String = "driving"
    ): Uri {
        val builder = Uri.parse("https://www.google.com/maps/dir/").buildUpon()
            .appendQueryParameter("api", "1")
            .appendQueryParameter("travelmode", travelMode)

        if (origin.isNotBlank()) {
            builder.appendQueryParameter("origin", origin.trim())
        }
        if (destination.isNotBlank()) {
            builder.appendQueryParameter("destination", destination.trim())
        }
        val cleanWaypoints = stops.map { it.trim() }.filter { it.isNotBlank() }
        if (cleanWaypoints.isNotEmpty()) {
            builder.appendQueryParameter("waypoints", cleanWaypoints.joinToString("|"))
        }
        return builder.build()
    }

    fun openRouteInGoogleMaps(
        context: Context,
        startingLocation: String,
        destinations: List<Destination>,
        returnLocation: String?,
        isBikeTrip: Boolean = false
    ) {
        val orderedStops = destinations
            .sortedBy { it.orderIndex }
            .map { dest ->
                if (dest.latitude != null && dest.longitude != null) {
                    "${dest.latitude},${dest.longitude}"
                } else {
                    dest.name
                }
            }
            .filter { it.isNotBlank() }

        val origin = startingLocation.ifBlank { orderedStops.firstOrNull().orEmpty() }
        val finalDest = returnLocation?.takeIf { it.isNotBlank() }
            ?: orderedStops.lastOrNull().orEmpty()

        val middleStops = when {
            returnLocation?.isNotBlank() == true -> orderedStops
            orderedStops.size > 1 -> orderedStops.dropLast(1)
            else -> emptyList()
        }.filter { it != origin }

        if (origin.isBlank() && finalDest.isBlank()) {
            Toast.makeText(context, "Add a starting location and destination first.", Toast.LENGTH_SHORT).show()
            return
        }

        val uri = buildGoogleMapsDirectionsUri(
            origin = origin,
            stops = middleStops,
            destination = finalDest,
            travelMode = if (isBikeTrip) "two_wheeler" else "driving"
        )
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            // Fallback to browser / any map handler if Google Maps app is not installed
            val browserIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(browserIntent)
            } catch (_: Exception) {
                Toast.makeText(context, "No maps or browser app available to open directions.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun openSinglePlaceInMaps(context: Context, name: String, lat: Double?, lng: Double?) {
        val query = if (lat != null && lng != null) {
            "geo:$lat,$lng?q=$lat,$lng(${Uri.encode(name)})"
        } else {
            "geo:0,0?q=${Uri.encode(name)}"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(query)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to open map view on this device.", Toast.LENGTH_SHORT).show()
        }
    }
}
