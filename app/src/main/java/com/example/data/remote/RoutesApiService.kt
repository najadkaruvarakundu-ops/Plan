package com.example.data.remote

import com.example.BuildConfig
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class RoutePointDto(
    val name: String,
    val latitude: Double?,
    val longitude: Double?
)

@JsonClass(generateAdapter = true)
data class RouteComputeRequestDto(
    val origin: RoutePointDto,
    val destination: RoutePointDto,
    val intermediates: List<RoutePointDto> = emptyList(),
    val travelMode: String = "DRIVE" // DRIVE or TWO_WHEELER
)

@JsonClass(generateAdapter = true)
data class RouteLegResponseDto(
    val fromName: String,
    val toName: String,
    val distanceMeters: Long,
    val durationSeconds: Long,
    val encodedPolyline: String? = null
)

@JsonClass(generateAdapter = true)
data class RouteComputeResponseDto(
    val totalDistanceMeters: Long,
    val totalDurationSeconds: Long,
    val overviewPolyline: String? = null,
    val legs: List<RouteLegResponseDto> = emptyList()
)

interface RoutesProxyApi {
    @POST("v1/routes/compute")
    suspend fun computeRoute(
        @Header("Authorization") bearerToken: String?,
        @Body request: RouteComputeRequestDto
    ): RouteComputeResponseDto
}

sealed interface RouteFetchResult {
    data class Success(val response: RouteComputeResponseDto) : RouteFetchResult
    data class NotConfigured(val message: String) : RouteFetchResult
    data class Error(val message: String) : RouteFetchResult
}

/**
 * Calls a secured backend proxy for Google Routes API.
 * Never embeds a server-restricted Routes API key inside the Android APK,
 * and never substitutes straight-line distance for actual driving distance.
 */
class RoutesApiRepository {

    companion object {
        fun getConfiguredBaseUrl(): String {
            return try {
                BuildConfig.ROUTES_PROXY_BASE_URL
            } catch (_: Throwable) {
                ""
            }
        }

        fun isRoutesProxyConfigured(): Boolean {
            val url = getConfiguredBaseUrl().trim()
            return url.startsWith("https://") &&
                !url.contains("your-routes-proxy.example.com", ignoreCase = true)
        }
    }

    private val api: RoutesProxyApi? by lazy {
        if (!isRoutesProxyConfigured()) {
            null
        } else {
            val baseUrl = getConfiguredBaseUrl().trim().let { if (it.endsWith("/")) it else "$it/" }
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            val client = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .addInterceptor(logging)
                .build()
            val moshi = Moshi.Builder()
                .addLast(KotlinJsonAdapterFactory())
                .build()
            Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(RoutesProxyApi::class.java)
        }
    }

    suspend fun computeRoadRoute(
        request: RouteComputeRequestDto,
        firebaseIdToken: String? = null
    ): RouteFetchResult {
        val service = api ?: return RouteFetchResult.NotConfigured(
            "Secured Routes API backend proxy is not configured yet (ROUTES_PROXY_BASE_URL). Deploy the backend proxy documented in backend/README.md, or enter verified road leg distances manually — TripMate never substitutes straight-line distance as driving distance."
        )

        return try {
            val header = firebaseIdToken?.takeIf { it.isNotBlank() }?.let { "Bearer $it" }
            val response = service.computeRoute(header, request)
            RouteFetchResult.Success(response)
        } catch (e: Exception) {
            RouteFetchResult.Error(
                e.localizedMessage ?: "Failed to fetch road route from configured backend proxy."
            )
        }
    }
}
