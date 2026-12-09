package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.AppPreferences
import com.example.data.local.TripMateDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.remote.FirestoreSyncService
import com.example.data.remote.PlacesDiscoveryService
import com.example.data.remote.RoutesApiRepository
import com.example.data.repository.TripRepository
import com.example.services.ConnectivityMonitor
import com.example.ui.navigation.TripMateMainShell
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.TripMateTheme
import com.example.viewmodel.GoogleAuthHelper.authStateFlow
import com.example.viewmodel.TripMateViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TripMateAppRoot()
        }
    }
}

@Composable
fun TripMateAppRoot() {
    val context = LocalContext.current.applicationContext
    val prefsRepo = remember(context) { UserPreferencesRepository(context) }
    val preferences by prefsRepo.preferences.collectAsStateWithLifecycle(initialValue = AppPreferences())
    val scope = rememberCoroutineScope()

    val firebaseReady = remember(context) {
        com.example.viewmodel.GoogleAuthHelper.isFirebaseInitialized(context)
    }
    val authFlow = remember(firebaseReady) {
        if (firebaseReady) Firebase.auth.authStateFlow() else kotlinx.coroutines.flow.flowOf(null)
    }
    val initialUser = remember(firebaseReady) {
        if (firebaseReady) Firebase.auth.currentUser else null
    }
    val currentUser by authFlow.collectAsStateWithLifecycle(
        initialValue = initialUser
    )

    var showSplash by remember { mutableStateOf(true) }
    var guestModeRequested by remember { mutableStateOf(false) }

    val effectiveGuestMode = guestModeRequested || preferences.guestModeEnabled

    TripMateTheme(darkTheme = preferences.darkTheme) {
        when {
            showSplash -> {
                SplashScreen(onSplashFinished = { showSplash = false })
            }

            currentUser == null && !effectiveGuestMode -> {
                AuthScreen(
                    onAuthSuccess = {
                        guestModeRequested = false
                        scope.launch { prefsRepo.setGuestMode(false) }
                    },
                    onContinueAsGuest = {
                        guestModeRequested = true
                        scope.launch { prefsRepo.setGuestMode(true) }
                    }
                )
            }

            else -> {
                val user = currentUser
                val sessionKey = user?.uid ?: "local_guest"
                // Key composition and ViewModel by UID / sessionKey so switching accounts tears down listeners cleanly
                key(sessionKey) {
                    val viewModel: TripMateViewModel = viewModel(
                        key = sessionKey,
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY])
                                val db = TripMateDatabase.getInstance(app)
                                val cloudSync = if (user != null) FirestoreSyncService(app) else null
                                val repo = TripRepository(db.dao(), cloudSync)
                                TripMateViewModel(
                                    repository = repo,
                                    cloudSync = cloudSync,
                                    placesService = PlacesDiscoveryService(app),
                                    routesRepository = RoutesApiRepository(),
                                    preferencesRepo = UserPreferencesRepository(app),
                                    connectivityMonitor = ConnectivityMonitor(app),
                                    currentUserId = user?.uid,
                                    currentUserDisplayName = user?.displayName?.takeIf { it.isNotBlank() } ?: "Traveller",
                                    currentUserEmail = user?.email.orEmpty()
                                )
                            }
                        }
                    )
                    TripMateMainShell(
                        viewModel = viewModel,
                        onRequestAuthScreen = {
                            guestModeRequested = false
                            scope.launch { prefsRepo.setGuestMode(false) }
                        }
                    )
                }
            }
        }
    }
}
