# TripMate — Native Android Travel Planning & Road Trip Manager

**Plan. Explore. Calculate. Travel.**

TripMate is a native Android application built with Kotlin, Jetpack Compose, Material 3, Room, Firebase Authentication, Cloud Firestore, Google Maps SDK, Google Places SDK, and a secured Google Routes API backend proxy architecture.

## Strict Zero-AI Architecture

TripMate intentionally contains **no AI features**:
- No Gemini API or Firebase AI Logic SDK
- No AI itinerary generation, AI chatbots, AI recommendations, or AI budget predictions
- 100% deterministic, transparent, user-controlled trip planning and exact integer minor-unit financial calculations

## Key Features

- **Home Dashboard & My Trips**: Upcoming, Active, Previous, and Draft trip views with total spending, vehicles, saved stays, and recent expenses.
- **4-Step Trip Creation Wizard**: Trip Details (draft-capable), Route & Stops (Google Places Autocomplete, manual reordering, Google Maps route preview, turn-by-turn handoff, actual road distance via Routes proxy or manual entry), Vehicles & Crew (multi-vehicle starting locations, meeting points, passenger capacity allocator), and Budget & Review.
- **Exact Financial Engines (`domain/calculations`)**:
  - Petrol, Diesel, CNG, and Electric (kWh) fuel/energy calculations
  - Multi-vehicle independent approach + shared + actual return legs (never doubles outbound distance blindly)
  - Accommodation (`rate × nights × rooms`, explicitly showing "Price not available" when unpriced)
  - Food budget (`daily per person × travellers × days`)
  - Total trip budget, remaining budget, cost per person, and cost per km
  - Group expense splitting (Equal with exact paise remainder distribution, Selected Members, Custom exact-match validation, Personal) + minimum-transfer settlement engine
- **5-Tab Destination Discovery**: Stays, Attractions, Restaurants, Activities, and Fuel Stations powered by Google Places SDK with configurable search radius (`2 km` to `25 km` or custom) and zero invented prices.
- **Day-by-Day Itinerary, Travel Checklist (with reusable templates), Travel Journal (zero-permission Android Photo Picker), and Native Android PDF Summary Export**.
- **Offline-First Storage & Cloud Sync**: Room SQLite database for offline trips/drafts + Google Sign-In (`CredentialManager`) and Cloud Firestore synchronization with hardened per-member security rules.

## Project Structure

```text
app/src/main/java/com/example/
├── data/
│   ├── local/         # Room entities, DAO, Database, DataStore preferences
│   ├── remote/        # FirestoreSyncService, PlacesDiscoveryService, RoutesApiService
│   └── repository/    # Offline-first TripRepository
├── domain/
│   ├── models/        # Immutable models & enums (minor-unit Long money)
│   └── calculations/  # Pure testable engines: Fuel, Budget, ExpenseSplitter, PassengerAllocator
├── services/          # MapsNavigationHelper, ConnectivityMonitor, PdfReportGenerator
├── ui/
│   ├── components/    # Reusable Material 3 cards, charts, banners, pickers
│   ├── navigation/    # Adaptive NavigationBar / NavigationRail + Navigation Compose
│   ├── screens/       # Splash, Auth, Home, MyTrips, Wizard, TripDetail, Discover, Expenses, Profile
│   └── theme/         # Deep navy + fresh teal Material 3 Dark/Light themes + bundled fonts
├── utils/             # CurrencyFormatter (INR default), DateUtils, Validators
└── viewmodel/         # TripMateViewModel, GoogleAuthHelper
```

## Configuration & Secrets

TripMate uses the **Secrets Gradle Plugin** backed by `.env` (gitignored) and `.env.example` (placeholders only).

1. **In Google AI Studio**: Open the **Secrets** panel and configure:
   - `MAPS_API_KEY`: Your Google Maps & Places Android API key
   - `ROUTES_PROXY_BASE_URL`: HTTPS base URL of your deployed Routes API backend proxy (see `backend/README.md`)
2. **Local Android Studio / CLI**: Copy `.env.example` to `.env` (never commit `.env`) and fill in your values.

### Google Maps & Places Setup & Cost Controls
- Enable **Maps SDK for Android** and **Places API (New)** in Google Cloud Console.
- Restrict your `MAPS_API_KEY` by **Android app package name (`com.tripmate.app`) and SHA-1 certificate fingerprint**.
- Restrict API scope to only Maps SDK for Android and Places API (New).
- Set daily quota alerts and billing budgets in Google Cloud Console.
- TripMate caches destination discovery responses per `(destination, category, radius)` in memory and debounces autocomplete queries to minimize redundant API calls.

## Firebase Setup

- Firebase Authentication uses **Google Sign-In via Jetpack Credential Manager** (no anonymous auth).
- Cloud Firestore uses a dedicated database ID configured in `app/src/main/res/values/firebase_applet_config.xml` and protected by `firestore.rules`.
- Security rules enforce zero-trust per-user profile access, membership-scoped trip/subcollection access, and creator-only structural deletes.

## Running Tests

```bash
# Unit tests (all calculation engines, currency formatter, validators) + Robolectric UI/Room tests
./gradlew :app:testDebugUnitTest

# Firestore security rules tests (against local Firebase Firestore emulator on port 8085)
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```

## Building a Debug APK via GitHub Actions

See [`GITHUB_BUILD_GUIDE.md`](GITHUB_BUILD_GUIDE.md) for step-by-step instructions to upload this repository to GitHub and download `TripMate-debug-APK` from GitHub Actions.
