package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ActiveWorkoutState
import com.example.data.model.AppPreferences
import com.example.data.model.DailyFitnessMetrics
import com.example.data.model.DiscoveredWatch
import com.example.data.model.UserProfile
import com.example.data.model.WatchConnectionState
import com.example.data.model.WatchConnectionStep
import com.example.data.model.WorkoutSession
import com.example.data.model.WorkoutType
import com.example.data.remote.FirestoreFitnessRepository
import com.example.data.remote.UserProfileDoc
import com.example.data.watch.BleWatchSyncSource
import com.example.data.watch.SimulatedSamsungWatchSource
import com.example.data.watch.WatchSyncEvent
import com.example.data.watch.WatchSyncSource
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

sealed interface FirestoreUiState<out T> {
    data object Loading : FirestoreUiState<Nothing>
    data class Success<T>(val data: T) : FirestoreUiState<T>
    data class Error(val message: String) : FirestoreUiState<Nothing>
}

class FitSathiViewModel(
    appContext: Context,
    private val firestoreRepository: FirestoreFitnessRepository,
    private val currentUserId: String,
    initialDisplayName: String?,
) : ViewModel() {

    private val bleSource = BleWatchSyncSource(appContext)
    private val demoSource = SimulatedSamsungWatchSource()
    private val timeFormatter = SimpleDateFormat("hh:mm a", Locale.US)

    private val profileDocState: StateFlow<FirestoreUiState<UserProfileDoc?>> =
        firestoreRepository.observeUserProfile(currentUserId)
            .map<UserProfileDoc?, FirestoreUiState<UserProfileDoc?>> { FirestoreUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing user profile", rootError)
                emit(FirestoreUiState.Error(rootError.message ?: "Profile load nahi ho paya"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), FirestoreUiState.Loading)

    val userProfile: StateFlow<UserProfile> = profileDocState
        .map { state ->
            when (state) {
                is FirestoreUiState.Success -> state.data?.toUserProfile() ?: UserProfile()
                else -> UserProfile()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UserProfile())

    val appPreferences: StateFlow<AppPreferences> = profileDocState
        .map { state ->
            when (state) {
                is FirestoreUiState.Success -> state.data?.toAppPreferences() ?: AppPreferences()
                else -> AppPreferences()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AppPreferences())

    private val last7DaysState: StateFlow<FirestoreUiState<List<DailyFitnessMetrics>>> =
        firestoreRepository.observeLast7Days(currentUserId)
            .map<List<DailyFitnessMetrics>, FirestoreUiState<List<DailyFitnessMetrics>>> {
                FirestoreUiState.Success(it)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing daily summaries", rootError)
                _snackbarMessage.value = rootError.message ?: "Cloud data sync nahi ho paya"
                emit(FirestoreUiState.Error(rootError.message ?: "Failed to load summaries"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), FirestoreUiState.Loading)

    val last7Days: StateFlow<List<DailyFitnessMetrics>> = last7DaysState
        .map { state ->
            when (state) {
                is FirestoreUiState.Success -> state.data
                else -> emptyList()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val todayMetrics: StateFlow<DailyFitnessMetrics?> = last7Days
        .map { list ->
            val todayKey = firestoreRepository.todayDateKey()
            list.firstOrNull { it.dateKey == todayKey } ?: list.lastOrNull()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val workouts: StateFlow<List<WorkoutSession>> =
        firestoreRepository.observeWorkouts(currentUserId)
            .map<List<WorkoutSession>, FirestoreUiState<List<WorkoutSession>>> {
                FirestoreUiState.Success(it)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing workouts", rootError)
                emit(FirestoreUiState.Error(rootError.message ?: "Workouts load nahi ho paye"))
            }
            .map { state ->
                when (state) {
                    is FirestoreUiState.Success -> state.data
                    else -> emptyList()
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val _watchState = MutableStateFlow(
        WatchConnectionState(
            bluetoothSupported = bleSource.isSupported(),
            bluetoothEnabled = bleSource.isReady(),
        )
    )
    val watchState: StateFlow<WatchConnectionState> = _watchState.asStateFlow()

    private val _activeWorkout = MutableStateFlow(ActiveWorkoutState())
    val activeWorkout: StateFlow<ActiveWorkoutState> = _activeWorkout.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private var workoutTimerJob: Job? = null
    private var workoutStartTimeMillis: Long = 0L
    private var bpmSampleSum: Long = 0L
    private var bpmSampleCount: Int = 0
    private var watchObserverJob: Job? = null
    private var telemetryObserverJob: Job? = null

    init {
        viewModelScope.launch {
            val seedResult = firestoreRepository.ensureUserSeeded(currentUserId, initialDisplayName)
            if (seedResult.isFailure) {
                _snackbarMessage.value = seedResult.exceptionOrNull()?.localizedMessage
                    ?: "Cloud data shuru karne mein samasya aayi."
            }
        }

        viewModelScope.launch {
            appPreferences
                .map { it.isDemoWatchMode }
                .distinctUntilChanged()
                .collectLatest { isDemo ->
                    attachWatchSource(if (isDemo) demoSource else bleSource, isDemo)
                }
        }
    }

    private fun attachWatchSource(source: WatchSyncSource, isDemo: Boolean) {
        watchObserverJob?.cancel()
        telemetryObserverJob?.cancel()

        if (isDemo) {
            bleSource.disconnect()
            demoSource.connectDefaultWatchImmediately()
        } else {
            demoSource.disconnect()
        }

        watchObserverJob = viewModelScope.launch {
            source.syncEvent.collect { event ->
                _watchState.update { current ->
                    when (event) {
                        WatchSyncEvent.Idle -> current.copy(
                            step = WatchConnectionStep.DISCONNECTED,
                            isDemoMode = isDemo,
                            connectedWatchName = null,
                            connectedWatchAddress = null,
                            bluetoothSupported = bleSource.isSupported(),
                            bluetoothEnabled = bleSource.isReady(),
                            statusMessage = null,
                        )

                        WatchSyncEvent.Scanning -> current.copy(
                            step = WatchConnectionStep.SCANNING,
                            isDemoMode = isDemo,
                            bluetoothSupported = bleSource.isSupported(),
                            bluetoothEnabled = bleSource.isReady(),
                            statusMessage = "Samsung Watch dhoondh rahe hain...",
                            discoveredWatches = emptyList(),
                        )

                        is WatchSyncEvent.DevicesFound -> current.copy(
                            step = WatchConnectionStep.SELECT_DEVICE,
                            isDemoMode = isDemo,
                            discoveredWatches = event.devices,
                            statusMessage = "${event.devices.size} watch mili — connect karne ke liye tap karein",
                        )

                        is WatchSyncEvent.Connecting -> current.copy(
                            step = WatchConnectionStep.CONNECTING,
                            isDemoMode = isDemo,
                            connectedWatchName = event.watch.name,
                            statusMessage = "${event.watch.name} se connect ho raha hai...",
                        )

                        is WatchSyncEvent.Connected -> current.copy(
                            step = WatchConnectionStep.CONNECTED,
                            isDemoMode = isDemo,
                            connectedWatchName = event.watch.name,
                            connectedWatchAddress = event.watch.address,
                            batteryPercent = event.batteryPercent,
                            lastSyncLabel = "Abhi sync hua (${timeFormatter.format(Date())})",
                            statusMessage = null,
                        )

                        is WatchSyncEvent.Error -> current.copy(
                            step = WatchConnectionStep.DISCONNECTED,
                            isDemoMode = isDemo,
                            bluetoothSupported = bleSource.isSupported(),
                            bluetoothEnabled = bleSource.isReady(),
                            statusMessage = event.message,
                        )
                    }
                }
            }
        }

        telemetryObserverJob = viewModelScope.launch {
            combine(source.telemetryStream, _activeWorkout) { packet, workout ->
                packet to workout
            }.collect { (packet, workout) ->
                _watchState.update { state ->
                    state.copy(
                        batteryPercent = packet.batteryPercent ?: state.batteryPercent,
                        lastSyncLabel = "Sync: ${timeFormatter.format(Date(packet.timestampMillis))}",
                    )
                }

                if (workout.isActive && !workout.isPaused && packet.heartRateBpm != null) {
                    _activeWorkout.update { it.copy(liveBpm = packet.heartRateBpm) }
                }

                val currentToday = todayMetrics.value
                if (currentToday != null) {
                    firestoreRepository.applyLiveWatchTelemetry(
                        userId = currentUserId,
                        currentMetrics = currentToday,
                        bpm = packet.heartRateBpm,
                        additionalSteps = packet.stepDelta,
                        spo2Percent = packet.spo2Percent,
                        stressScore = packet.stressScore,
                    )
                }
            }
        }
    }

    fun startWatchScan() {
        val activeSource: WatchSyncSource =
            if (appPreferences.value.isDemoWatchMode) demoSource else bleSource
        _watchState.update {
            it.copy(
                bluetoothSupported = bleSource.isSupported(),
                bluetoothEnabled = bleSource.isReady(),
            )
        }
        activeSource.startScan()
    }

    fun connectToWatch(watch: DiscoveredWatch) {
        val activeSource: WatchSyncSource =
            if (appPreferences.value.isDemoWatchMode || watch.isSimulated) demoSource else bleSource
        activeSource.connect(watch)
        viewModelScope.launch {
            firestoreRepository.setPairedWatch(currentUserId, watch.name, watch.address)
        }
    }

    fun disconnectWatch() {
        viewModelScope.launch {
            if (appPreferences.value.isDemoWatchMode) {
                firestoreRepository.setDemoWatchMode(currentUserId, false)
            }
            bleSource.disconnect()
            demoSource.disconnect()
        }
    }

    fun setDemoWatchMode(enabled: Boolean) {
        viewModelScope.launch {
            val result = firestoreRepository.setDemoWatchMode(currentUserId, enabled)
            if (result.isSuccess) {
                _snackbarMessage.value = if (enabled) {
                    "Demo Samsung Watch Mode chalu ho gaya!"
                } else {
                    "Demo Watch Mode band kar diya gaya."
                }
            } else {
                _snackbarMessage.value = "Mode badalne mein samasya aayi."
            }
        }
    }

    fun onBluetoothPermissionDenied() {
        _watchState.update {
            it.copy(
                step = WatchConnectionStep.DISCONNECTED,
                statusMessage = "Asli watch scan karne ke liye Bluetooth permission zaroori hai. Aap Demo Watch Mode bhi chalu kar sakte hain.",
            )
        }
    }

    fun toggleDarkMode() {
        viewModelScope.launch {
            firestoreRepository.setDarkMode(currentUserId, !appPreferences.value.isDarkMode)
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            firestoreRepository.setDarkMode(currentUserId, enabled)
        }
    }

    fun addWaterGlass(delta: Int = 1) {
        viewModelScope.launch {
            val result = firestoreRepository.incrementWaterGlass(currentUserId, todayMetrics.value, delta)
            if (result.isFailure) {
                _snackbarMessage.value = "Paani record save nahi ho paya."
            }
        }
    }

    fun selectWorkoutType(type: WorkoutType) {
        if (_activeWorkout.value.isActive) return
        _activeWorkout.update { it.copy(selectedType = type) }
    }

    fun startWorkout() {
        if (_activeWorkout.value.isActive) return
        workoutStartTimeMillis = System.currentTimeMillis()
        val initialBpm = todayMetrics.value?.currentBpm ?: 78
        bpmSampleSum = initialBpm.toLong()
        bpmSampleCount = 1

        _activeWorkout.update {
            it.copy(
                isActive = true,
                isPaused = false,
                elapsedSeconds = 0,
                caloriesBurned = 0,
                liveBpm = initialBpm,
                distanceKm = 0.0,
            )
        }
        launchWorkoutTicker()
    }

    fun togglePauseWorkout() {
        val current = _activeWorkout.value
        if (!current.isActive) return
        val willPause = !current.isPaused
        _activeWorkout.update { it.copy(isPaused = willPause) }
        if (willPause) {
            workoutTimerJob?.cancel()
        } else {
            launchWorkoutTicker()
        }
    }

    fun stopAndSaveWorkout() {
        workoutTimerJob?.cancel()
        val current = _activeWorkout.value
        if (!current.isActive) return

        val duration = current.elapsedSeconds.coerceAtLeast(1)
        val avgBpm = if (bpmSampleCount > 0) (bpmSampleSum / bpmSampleCount).toInt() else current.liveBpm
        val calories = current.caloriesBurned.coerceAtLeast(1)

        viewModelScope.launch {
            val result = firestoreRepository.saveCompletedWorkout(
                userId = currentUserId,
                currentMetrics = todayMetrics.value,
                type = current.selectedType,
                startTimeMillis = workoutStartTimeMillis,
                durationSeconds = duration,
                caloriesBurned = calories,
                avgHeartRate = avgBpm,
                distanceKm = current.distanceKm,
            )
            _snackbarMessage.value = if (result.isSuccess) {
                "${current.selectedType.hinglishTitle} cloud par save ho gaya! ($calories kcal)"
            } else {
                "Workout save karne mein samasya aayi."
            }
        }

        _activeWorkout.value = ActiveWorkoutState(selectedType = current.selectedType)
    }

    fun deleteWorkout(remoteId: String) {
        viewModelScope.launch {
            val result = firestoreRepository.deleteWorkout(currentUserId, remoteId)
            if (result.isFailure) {
                _snackbarMessage.value = "Workout delete nahi ho paya."
            }
        }
    }

    fun saveUserProfile(profile: UserProfile) {
        viewModelScope.launch {
            val result = firestoreRepository.updateProfile(currentUserId, profile)
            _snackbarMessage.value = if (result.isSuccess) {
                "Profile cloud mein save ho gaya!"
            } else {
                "Profile save karne mein samasya aayi."
            }
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun shutdownWatchSources() {
        workoutTimerJob?.cancel()
        watchObserverJob?.cancel()
        telemetryObserverJob?.cancel()
        bleSource.disconnect()
        demoSource.disconnect()
    }

    private fun launchWorkoutTicker() {
        workoutTimerJob?.cancel()
        workoutTimerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000)
                val state = _activeWorkout.value
                if (!state.isActive || state.isPaused) break

                val newSeconds = state.elapsedSeconds + 1
                val weightKg = userProfile.value.weightKg.toDouble()
                val kcalPerSec = (state.selectedType.metValue * 3.5 * weightKg) / (200.0 * 60.0)
                val totalKcal = (kcalPerSec * newSeconds).roundToInt()

                val kmPerHour = when (state.selectedType) {
                    WorkoutType.WALKING -> 4.8
                    WorkoutType.RUNNING -> 8.8
                    WorkoutType.CYCLING -> 16.5
                    WorkoutType.YOGA -> 0.0
                    WorkoutType.HOME_WORKOUT -> 1.5
                }
                val distKm = ((kmPerHour / 3600.0) * newSeconds * 100.0).roundToInt() / 100.0

                val targetExerciseBpm = when (state.selectedType) {
                    WorkoutType.WALKING -> 108
                    WorkoutType.RUNNING -> 142
                    WorkoutType.CYCLING -> 128
                    WorkoutType.YOGA -> 88
                    WorkoutType.HOME_WORKOUT -> 124
                }
                val nextBpm = if (state.liveBpm < targetExerciseBpm) {
                    (state.liveBpm + Random.nextInt(1, 4)).coerceAtMost(targetExerciseBpm + 6)
                } else {
                    (state.liveBpm + Random.nextInt(-2, 3)).coerceIn(72, 172)
                }

                bpmSampleSum += nextBpm
                bpmSampleCount++

                _activeWorkout.update {
                    it.copy(
                        elapsedSeconds = newSeconds,
                        caloriesBurned = totalKcal,
                        liveBpm = nextBpm,
                        distanceKm = distKm,
                    )
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        shutdownWatchSources()
    }

    private companion object {
        const val TAG = "FitSathiVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
