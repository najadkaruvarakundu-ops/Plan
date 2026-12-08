# TripMate Secured Backend Proxy (Google Routes API & Group Invitations)

## Why a Backend Proxy?

The **Google Routes API** requires a server-restricted API key that must **never** be embedded inside the Android APK. Placing a Routes API key directly in a mobile client allows extraction from the APK and unauthorized quota abuse.

TripMate's Android client (`RoutesApiService.kt` / `RoutesApiRepository.kt`) calls your secured HTTPS backend endpoint (`ROUTES_PROXY_BASE_URL`) and attaches the signed-in user's **Firebase Authentication ID Token** (`Authorization: Bearer <firebase_id_token>`).

---

## 1. Routes Proxy Endpoint Contract

### `POST /v1/routes/compute`

**Headers**
```http
Content-Type: application/json
Authorization: Bearer <FIREBASE_ID_TOKEN>
```

**Request Body**
```json
{
  "origin": { "name": "Kochi", "lat": 9.9312, "lng": 76.2673 },
  "destination": { "name": "Kochi", "lat": 9.9312, "lng": 76.2673 },
  "intermediates": [
    { "name": "Munnar", "lat": 10.0889, "lng": 77.0595 },
    { "name": "Thekkady", "lat": 9.6031, "lng": 77.1615 }
  ],
  "travelMode": "DRIVE"
}
```
- `travelMode`: `"DRIVE"` or `"TWO_WHEELER"`.
- Coordinates (`lat`, `lng`) are sent when resolved via Google Places; otherwise `name` is sent as an address string.

**Response Body (200 OK)**
```json
{
  "totalDistanceMeters": 465200,
  "totalDurationSeconds": 41400,
  "encodedPolyline": "optional_overview_polyline",
  "legs": [
    {
      "fromName": "Kochi",
      "toName": "Munnar",
      "distanceMeters": 127400,
      "durationSeconds": 13500,
      "encodedPolyline": "leg_polyline"
    }
  ]
}
```

### Server Implementation Responsibilities
1. **Verify Firebase Auth Token**: Validate the `Authorization: Bearer` token using Firebase Admin SDK (`admin.auth().verifyIdToken(token)`). Reject unauthenticated requests with `401 Unauthorized`.
2. **Rate Limit**: Enforce per-UID rate limiting (e.g., 30 route requests per hour per user) to protect Google Cloud billing.
3. **Call Google Routes API v2**:
   - Endpoint: `https://routes.googleapis.com/directions/v2:computeRoutes`
   - Server-only header `X-Goog-Api-Key: process.env.GOOGLE_ROUTES_SERVER_KEY` (stored in Google Secret Manager / Cloud Run environment variables).
   - Field mask header: `X-Goog-FieldMask: routes.distanceMeters,routes.duration,routes.polyline.encodedPolyline,routes.legs.distanceMeters,routes.legs.duration,routes.legs.polyline.encodedPolyline`.
   - Never use `optimizeWaypointOrder: true` — TripMate preserves the exact manual stop order selected by the traveller.
4. **Normalize Response**: Return the exact JSON contract shown above.

---

## 2. Deployment Options

- **Google Cloud Run** (Node.js / TypeScript / Go / Kotlin Ktor) with Secret Manager for `GOOGLE_ROUTES_SERVER_KEY`.
- **Firebase Cloud Functions (2nd Gen)** (`onRequest` HTTPS function with Firebase Admin SDK pre-configured).

Once deployed, set `ROUTES_PROXY_BASE_URL=https://your-service-url.run.app/` in the AI Studio **Secrets** panel (or GitHub Actions Secrets).

---

## 3. Production Group Invitation Flow (Security Note)

Because TripMate's `firestore.rules` enforce strict membership (`request.auth.uid in resource.data.memberUids`), adding a second real Firebase user to a shared trip in production should be mediated by a backend Cloud Function / Cloud Run endpoint:
1. Trip creator requests an invite code (`POST /v1/trips/{tripId}/invites`) -> server generates a short-lived signed invite token in a server-only collection.
2. Invited user submits the invite code (`POST /v1/trips/accept-invite`) -> server verifies both the user's Firebase ID token and invite validity, then atomically appends the user's UID to `trips/{tripId}.memberUids` and creates their `members/{memberId}` document via Firebase Admin SDK.
