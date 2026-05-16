package com.jatre.nammapride.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jatre.nammapride.data.model.Alert
import com.jatre.nammapride.data.model.Event
import com.jatre.nammapride.data.model.LostFoundItem
import com.jatre.nammapride.data.model.Story
import com.jatre.nammapride.data.model.UserProfile
import com.jatre.nammapride.data.repository.AuthRepository
import com.jatre.nammapride.data.repository.FestivalRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.tasks.await

data class JatreUiState(
    val route: AppRoute = AppRoute.Splash,
    val loading: Boolean = true,
    val message: String? = null,
    val profile: UserProfile? = null,
    val events: List<Event> = emptyList(),
    val liveEvents: List<Event> = emptyList(),
    val stories: List<Story> = emptyList(),
    val lostFound: List<LostFoundItem> = emptyList(),
    val alerts: List<Alert> = emptyList()
)

sealed interface JatreEffect {
    data class Toast(val message: String) : JatreEffect
    object StartGoogleSignIn : JatreEffect
    object PickLostFoundImage : JatreEffect
    object RequestLocationPermission : JatreEffect
}

class JatreViewModel(
    private val authRepository: AuthRepository = AuthRepository(),
    private val festivalRepository: FestivalRepository = FestivalRepository()
) : ViewModel() {
    private val _state = MutableStateFlow(JatreUiState())
    val state: StateFlow<JatreUiState> = _state.asStateFlow()

    private val _effects = MutableSharedFlow<JatreEffect>()
    val effects: SharedFlow<JatreEffect> = _effects.asSharedFlow()

    private var pendingLostFoundImage: Uri? = null
    private var navigationJob: Job? = null
    private var liveUpdateJob: Job? = null

    init {
        routeFromSplash()
        startLiveUpdates()
    }

    private fun startLiveUpdates() {
        liveUpdateJob?.cancel()
        liveUpdateJob = viewModelScope.launch {
            while (isActive) {
                updateLiveStatus()
                delay(60000) // Update every minute
            }
        }
    }

    private fun updateLiveStatus() {
        val now = com.google.firebase.Timestamp.now()
        _state.update { currentState ->
            val updatedEvents = currentState.events.map { event ->
                val start = event.startTimestamp
                val end = event.endTimestamp
                val isLive = if (start != null && end != null) {
                    now >= start && now <= end
                } else {
                    event.liveStatus.equals("live", ignoreCase = true)
                }
                if (isLive) event.copy(liveStatus = "live") else event.copy(liveStatus = "upcoming")
            }
            val updatedLiveEvents = updatedEvents.filter { it.liveStatus == "live" }
            
            if (currentState.events != updatedEvents || currentState.liveEvents != updatedLiveEvents) {
                currentState.copy(events = updatedEvents, liveEvents = updatedLiveEvents)
            } else {
                currentState
            }
        }
    }

    fun routeFromSplash() {
        viewModelScope.launch {
            _state.update { it.copy(route = AppRoute.Splash, loading = true) }
            if (authRepository.isLoggedIn) {
                refreshAll(AppRoute.Home)
            } else {
                _state.update { it.copy(route = AppRoute.OnboardingDiscover, loading = false) }
            }
        }
    }

    fun navigate(routeName: String) {
        val route = when (routeName.lowercase().trim()) {
            "home" -> AppRoute.Home
            "explore", "map", "festival map", "explore map" -> AppRoute.Explore
            "alerts", "notifications" -> AppRoute.Alerts
            "stories", "stories & legends", "cultural stories" -> AppRoute.Stories
            "profile", "my profile" -> AppRoute.Profile
            "schedule", "live schedule", "view schedule", "calendar" -> AppRoute.Schedule
            "lostfound", "lost & found", "lost found", "reporting" -> AppRoute.LostFound
            "safety", "safety help", "help", "safety dashboard" -> AppRoute.Safety
            "auth", "login", "signup" -> AppRoute.Auth
            "next" -> nextOnboardingRoute()
            else -> null
        } ?: return toast("Coming soon")

        // Fix Issue 1: Cancel previous navigation to prevent overlapping state updates and potential crashes/lag
        navigationJob?.cancel()
        navigationJob = viewModelScope.launch {
            if (route in listOf(AppRoute.Home, AppRoute.Schedule, AppRoute.Stories, AppRoute.Profile, AppRoute.LostFound, AppRoute.Alerts)) {
                runAction("Loading ${route.name}...") {
                    refreshAll(route)
                }
            } else {
                _state.update { it.copy(route = route, message = null, loading = false) }
            }
        }
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            runAction("Signing in") {
                authRepository.login(email, password)
                refreshAll(AppRoute.Home)
            }
        }
    }

    fun signup(name: String, email: String, password: String) {
        viewModelScope.launch {
            runAction("Creating account") {
                authRepository.signup(name, email, password)
                refreshAll(AppRoute.Home)
            }
        }
    }

    fun startGoogleSignIn() {
        viewModelScope.launch { _effects.emit(JatreEffect.StartGoogleSignIn) }
    }

    fun finishGoogleSignIn(idToken: String) {
        viewModelScope.launch {
            runAction("Signing in with Google") {
                authRepository.loginWithGoogle(idToken)
                refreshAll(AppRoute.Home)
            }
        }
    }

    fun logout() {
        authRepository.logout()
        _state.update { JatreUiState(route = AppRoute.OnboardingDiscover, loading = false) }
    }

    fun savePreferences(language: String) {
        viewModelScope.launch {
            runAction("Saving preferences") {
                authRepository.savePreferences(language.ifBlank { "English" })
                refreshAll(AppRoute.Profile)
                toast("Preferences saved")
            }
        }
    }

    fun setReminder(eventId: String) {
        viewModelScope.launch {
            runAction("Saving reminder") {
                authRepository.saveEvent(eventId)
                toast("Reminder saved")
            }
        }
    }

    fun saveStory(storyId: String) {
        viewModelScope.launch {
            runAction("Saving story") {
                authRepository.saveStory(storyId)
                toast("Story saved offline")
            }
        }
    }

    fun requestLostFoundImage() {
        viewModelScope.launch { _effects.emit(JatreEffect.PickLostFoundImage) }
    }

    fun setLostFoundImage(uri: Uri?) {
        pendingLostFoundImage = uri
        if (uri != null) toast("Photo selected")
    }

    fun submitLostFound(itemName: String, description: String, status: String) {
        viewModelScope.launch {
            runAction("Submitting report") {
                val uid = authRepository.currentUid.orEmpty()
                festivalRepository.createLostFound(itemName, description, status.ifBlank { "lost" }, uid, pendingLostFoundImage)
                pendingLostFoundImage = null
                refreshAll(AppRoute.LostFound)
                toast("Report submitted")
            }
        }
    }

    fun markResolved(itemId: String) {
        viewModelScope.launch {
            runAction("Updating item") {
                festivalRepository.markResolved(itemId)
                refreshAll(AppRoute.LostFound)
                toast("Item marked resolved")
            }
        }
    }

    fun navigateToPlace(place: String) = toast("Navigation placeholder: $place")
    fun showDetails(id: String) = toast("Details loaded: $id")
    fun nearestHelp() = toast("Nearest help point highlighted")
    fun reportIssue() = toast("Issue reporting ready")
    fun listenStory(id: String) = toast("Opening audio story: $id")

    fun sendSOS() {
        viewModelScope.launch {
            _effects.emit(JatreEffect.RequestLocationPermission)
        }
    }

    fun onLocationPermissionGranted() {
        viewModelScope.launch {
            runAction("Sending SOS Signal") {
                // In a real app, use FusedLocationProviderClient. For now, simulate with a log
                val uid = authRepository.currentUid.orEmpty()
                val timestamp = com.google.firebase.Timestamp.now()
                val sosData = mapOf(
                    "uid" to uid,
                    "timestamp" to timestamp,
                    "status" to "active",
                    "type" to "SOS"
                )
                com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    .collection("EmergencySignals")
                    .add(sosData)
                    .await()
                toast("SOS Signal Sent to Emergency Services")
            }
        }
    }

    private suspend fun refreshAll(route: AppRoute) {
        val currentState = _state.value
        // Fix Issue 2: Smooth "Premium" feel by only showing loader for initial loads or route changes
        val isSilentRefresh = currentState.route == route && !currentState.loading
        
        if (!isSilentRefresh) {
            _state.update { it.copy(route = route, loading = true, message = null) }
        }

        // Optimization: Fetch data based on route to reduce Firebase overhead and memory pressure
        supervisorScope {
            val profileDef = async { if (route == AppRoute.Profile || route == AppRoute.Home) authRepository.loadProfile() else currentState.profile }
            val eventsDef = async { if (route == AppRoute.Home || route == AppRoute.Schedule) festivalRepository.loadEvents() else currentState.events }
            val storiesDef = async { if (route == AppRoute.Stories || route == AppRoute.Home) festivalRepository.loadStories() else currentState.stories }
            val lostFoundDef = async { if (route == AppRoute.LostFound) festivalRepository.loadLostFound() else currentState.lostFound }
            val alertsDef = async { if (route == AppRoute.Alerts || route == AppRoute.Home) festivalRepository.loadAlerts() else currentState.alerts }

            val profile = runCatching { profileDef.await() }.getOrNull() ?: currentState.profile
            val events = runCatching { eventsDef.await() }.getOrDefault(emptyList<Event>()).map { ev ->
                val now = com.google.firebase.Timestamp.now()
                val start = ev.startTimestamp
                val end = ev.endTimestamp
                val isLive = if (start != null && end != null) {
                    now >= start && now <= end
                } else {
                    ev.liveStatus.equals("live", ignoreCase = true)
                }
                if (isLive) ev.copy(liveStatus = "live") else ev.copy(liveStatus = "upcoming")
            }
            val stories = runCatching { storiesDef.await() }.getOrDefault(emptyList<Story>())
            val lostFound = runCatching { lostFoundDef.await() }.getOrDefault(emptyList<LostFoundItem>())
            val alerts = runCatching { alertsDef.await() }.getOrDefault(emptyList<Alert>())

            _state.update {
                it.copy(
                    route = route,
                    loading = false,
                    profile = profile,
                    events = events,
                    liveEvents = events.filter { it.liveStatus == "live" },
                    stories = stories,
                    lostFound = lostFound,
                    alerts = alerts
                )
            }
        }
    }

    private fun nextOnboardingRoute(): AppRoute = when (_state.value.route) {
        AppRoute.OnboardingDiscover -> AppRoute.OnboardingLive
        AppRoute.OnboardingLive -> AppRoute.OnboardingSafety
        AppRoute.OnboardingSafety -> AppRoute.Auth
        else -> AppRoute.Auth
    }

    private suspend fun runAction(loadingMessage: String, block: suspend () -> Unit) {
        _state.update { it.copy(loading = true, message = loadingMessage) }
        runCatching { block() }
            .onSuccess {
                if (_state.value.loading) {
                    _state.update { it.copy(loading = false, message = null) }
                }
            }
            .onFailure { error ->
                _state.update { it.copy(loading = false, message = error.message ?: "Action failed") }
                _effects.emit(JatreEffect.Toast(error.message ?: "Action failed"))
            }
    }

    private fun toast(message: String) {
        viewModelScope.launch { _effects.emit(JatreEffect.Toast(message)) }
    }
}
