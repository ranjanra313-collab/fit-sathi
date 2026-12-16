package com.example.data.remote

import androidx.annotation.Keep
import com.example.data.model.AppPreferences
import com.example.data.model.DailyFitnessMetrics
import com.example.data.model.UserProfile
import com.example.data.model.WorkoutSession
import com.example.data.model.WorkoutType
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    val userId: String = "",
    val name: String = "Mitra",
    val age: Long = 34L,
    val heightCm: Long = 170L,
    val weightKg: Long = 68L,
    val dailyStepGoal: Long = 8000L,
    val darkModeEnabled: Boolean = false,
    val demoWatchModeEnabled: Boolean = false,
    val pairedWatchName: String = "",
    val pairedWatchAddress: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toUserProfile(): UserProfile = UserProfile(
        name = name.ifBlank { "Mitra" },
        age = age.toInt().coerceIn(10, 110),
        heightCm = heightCm.toInt().coerceIn(90, 240),
        weightKg = weightKg.toInt().coerceIn(25, 250),
        dailyStepGoal = dailyStepGoal.toInt().coerceIn(1000, 50000),
    )

    fun toAppPreferences(): AppPreferences = AppPreferences(
        isDarkMode = darkModeEnabled,
        isDemoWatchMode = demoWatchModeEnabled,
        pairedWatchName = pairedWatchName,
        pairedWatchAddress = pairedWatchAddress,
    )
}

@Keep
@IgnoreExtraProperties
data class DailySummaryDoc(
    val userId: String = "",
    val dateKey: String = "",
    val dayShortLabel: String = "Aaj",
    val steps: Long = 0L,
    val activeMinutes: Long = 0L,
    val distanceKm: Double = 0.0,
    val activeCalories: Long = 0L,
    val totalCalories: Long = 1380L,
    val currentBpm: Long = 74L,
    val restingBpm: Long = 64L,
    val minBpm: Long = 60L,
    val maxBpm: Long = 96L,
    val hourlyBpm: List<Long> = listOf(64L, 68L, 72L, 76L),
    val sleepMinutes: Long = 420L,
    val deepMinutes: Long = 100L,
    val lightMinutes: Long = 230L,
    val remMinutes: Long = 90L,
    val spo2Percent: Long = 98L,
    val stressScore: Long = 28L,
    val waterGlasses: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toDomain(): DailyFitnessMetrics = DailyFitnessMetrics(
        dateKey = dateKey,
        dayShortLabel = dayShortLabel,
        steps = steps.toInt(),
        activeMinutes = activeMinutes.toInt(),
        distanceKm = distanceKm,
        activeCalories = activeCalories.toInt(),
        totalCalories = totalCalories.toInt(),
        currentBpm = currentBpm.toInt(),
        restingBpm = restingBpm.toInt(),
        minBpm = minBpm.toInt(),
        maxBpm = maxBpm.toInt(),
        hourlyBpm = hourlyBpm.map { it.toInt() }.ifEmpty { listOf(currentBpm.toInt()) },
        sleepMinutes = sleepMinutes.toInt(),
        deepMinutes = deepMinutes.toInt(),
        lightMinutes = lightMinutes.toInt(),
        remMinutes = remMinutes.toInt(),
        spo2Percent = spo2Percent.toInt(),
        stressScore = stressScore.toInt(),
        waterGlasses = waterGlasses.toInt(),
    )
}

@Keep
@IgnoreExtraProperties
data class WorkoutSessionDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val workoutTypeName: String = WorkoutType.WALKING.name,
    val startTimeMillis: Long = 0L,
    val durationSeconds: Long = 1L,
    val caloriesBurned: Long = 0L,
    val avgHeartRate: Long = 78L,
    val distanceKm: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toDomain(): WorkoutSession {
        val safeType = WorkoutType.entries.firstOrNull { it.name == workoutTypeName }
            ?: WorkoutType.WALKING
        return WorkoutSession(
            id = id.hashCode().toLong(),
            remoteId = id,
            type = safeType,
            startTimeMillis = startTimeMillis,
            durationSeconds = durationSeconds.toInt(),
            caloriesBurned = caloriesBurned.toInt(),
            avgHeartRate = avgHeartRate.toInt(),
            distanceKm = distanceKm,
        )
    }
}
