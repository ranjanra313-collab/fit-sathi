package com.example.data.model

data class UserProfile(
    val name: String = "Mitra",
    val age: Int = 34,
    val heightCm: Int = 170,
    val weightKg: Int = 68,
    val dailyStepGoal: Int = 8000,
)

data class AppPreferences(
    val isDarkMode: Boolean = false,
    val isDemoWatchMode: Boolean = false,
    val pairedWatchName: String = "",
    val pairedWatchAddress: String = "",
)

enum class WorkoutType(
    val hinglishTitle: String,
    val subtitle: String,
    val metValue: Double,
    val stepsPerMinute: Int,
) {
    WALKING("Chalna", "Aaram se ya tez walk", 3.5, 105),
    RUNNING("Daudna", "Jogging ya running", 8.0, 155),
    CYCLING("Cycling", "Cycle chalana", 6.5, 20),
    YOGA("Yoga", "Stretching aur pranayam", 2.8, 8),
    HOME_WORKOUT("Ghar Par Workout", "Light exercise & fitness", 5.0, 45),
}

enum class WatchConnectionStep {
    DISCONNECTED,
    SCANNING,
    SELECT_DEVICE,
    CONNECTING,
    CONNECTED,
}

data class DiscoveredWatch(
    val name: String,
    val address: String,
    val rssi: Int,
    val batteryEstimate: Int? = null,
    val isSamsung: Boolean = true,
    val isSimulated: Boolean = false,
)

data class WatchConnectionState(
    val step: WatchConnectionStep = WatchConnectionStep.DISCONNECTED,
    val isDemoMode: Boolean = false,
    val connectedWatchName: String? = null,
    val connectedWatchAddress: String? = null,
    val batteryPercent: Int = 0,
    val lastSyncLabel: String = "Abhi sync nahi hua",
    val bluetoothSupported: Boolean = true,
    val bluetoothEnabled: Boolean = true,
    val statusMessage: String? = null,
    val discoveredWatches: List<DiscoveredWatch> = emptyList(),
)

data class DailyFitnessMetrics(
    val dateKey: String,
    val dayShortLabel: String,
    val steps: Int,
    val activeMinutes: Int,
    val distanceKm: Double,
    val activeCalories: Int,
    val totalCalories: Int,
    val currentBpm: Int,
    val restingBpm: Int,
    val minBpm: Int,
    val maxBpm: Int,
    val hourlyBpm: List<Int>,
    val sleepMinutes: Int,
    val deepMinutes: Int,
    val lightMinutes: Int,
    val remMinutes: Int,
    val spo2Percent: Int,
    val stressScore: Int,
    val waterGlasses: Int,
) {
    val sleepQualityLabel: String
        get() = when {
            sleepMinutes >= 420 -> "Bahut Badhiya (Good)"
            sleepMinutes >= 330 -> "Theek Hai (Normal)"
            else -> "Thodi Kam Neend"
        }

    val spo2StatusLabel: String
        get() = when {
            spo2Percent >= 95 -> "Sab Theek Hai (Normal)"
            spo2Percent >= 92 -> "Dhyan Dein"
            else -> "Doctor Se Puchein"
        }

    val stressStatusLabel: String
        get() = when {
            stressScore <= 35 -> "Bahut Badhiya (Good)"
            stressScore <= 60 -> "Sab Theek Hai (Normal)"
            else -> "Thoda Aaram Karein"
        }
}

data class WorkoutSession(
    val id: Long = 0,
    val remoteId: String = "",
    val type: WorkoutType,
    val startTimeMillis: Long,
    val durationSeconds: Int,
    val caloriesBurned: Int,
    val avgHeartRate: Int,
    val distanceKm: Double,
)

data class ActiveWorkoutState(
    val selectedType: WorkoutType = WorkoutType.WALKING,
    val isActive: Boolean = false,
    val isPaused: Boolean = false,
    val elapsedSeconds: Int = 0,
    val caloriesBurned: Int = 0,
    val liveBpm: Int = 78,
    val distanceKm: Double = 0.0,
)
