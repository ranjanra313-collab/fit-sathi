package com.example.data.local

import com.example.data.model.DailyFitnessMetrics
import com.example.data.model.WorkoutSession
import com.example.data.model.WorkoutType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

class FitnessRepository(private val dao: FitnessDao) {

    private val dateKeyFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val dayLabelFormatter = SimpleDateFormat("EEE", Locale.US)

    fun todayDateKey(): String = dateKeyFormatter.format(Calendar.getInstance().time)

    fun observeLast7Days(): Flow<List<DailyFitnessMetrics>> =
        dao.observeLast7Days().map { list ->
            list.sortedBy { it.dateKey }.map { it.toDomain() }
        }

    fun observeTodayMetrics(): Flow<DailyFitnessMetrics?> =
        dao.observeDay(todayDateKey()).map { it?.toDomain() }

    fun observeWorkouts(): Flow<List<WorkoutSession>> =
        dao.observeWorkouts().map { list -> list.map { it.toDomain() } }

    suspend fun ensureInitialDataSeeded() {
        val todayKey = todayDateKey()
        val existingToday = dao.getDaySync(todayKey)
        if (dao.countDays() == 0) {
            val calendar = Calendar.getInstance()
            val seedDays = mutableListOf<DailySummaryEntity>()
            val presetSteps = listOf(6420, 8350, 5180, 9120, 7640, 8890, 5430)
            val presetSleep = listOf(410, 445, 375, 460, 405, 430, 425)
            val presetSpo2 = listOf(98, 99, 97, 98, 98, 99, 98)
            val presetStress = listOf(32, 26, 44, 24, 35, 29, 28)

            for (offset in 6 downTo 0) {
                val dayCal = (calendar.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, -offset)
                }
                val idx = 6 - offset
                val steps = presetSteps[idx]
                val distKm = ((steps * 0.00076) * 100.0).roundToInt() / 100.0
                val activeMin = (steps / 98).coerceAtLeast(15)
                val activeKcal = (steps * 0.042).roundToInt()
                val totalKcal = activeKcal + 1380
                val sleepMin = presetSleep[idx]
                val deepMin = (sleepMin * 0.24).roundToInt()
                val remMin = (sleepMin * 0.21).roundToInt()
                val lightMin = (sleepMin - deepMin - remMin).coerceAtLeast(0)
                val hourly = listOf(62, 60, 59, 61, 68, 76, 84, 88, 82, 79, 85, 76)

                seedDays.add(
                    DailySummaryEntity(
                        dateKey = dateKeyFormatter.format(dayCal.time),
                        dayShortLabel = if (offset == 0) "Aaj" else toHinglishDay(dayLabelFormatter.format(dayCal.time)),
                        steps = steps,
                        activeMinutes = activeMin,
                        distanceKm = distKm,
                        activeCalories = activeKcal,
                        totalCalories = totalKcal,
                        currentBpm = 76,
                        restingBpm = 64,
                        minBpm = 58,
                        maxBpm = 128,
                        hourlyBpmCsv = hourly.joinToString(","),
                        sleepMinutes = sleepMin,
                        deepMinutes = deepMin,
                        lightMinutes = lightMin,
                        remMinutes = remMin,
                        spo2Percent = presetSpo2[idx],
                        stressScore = presetStress[idx],
                        waterGlasses = if (offset == 0) 4 else 7,
                    )
                )
            }
            dao.upsertDays(seedDays)
        } else if (existingToday == null) {
            dao.upsertDay(
                DailySummaryEntity(
                    dateKey = todayKey,
                    dayShortLabel = "Aaj",
                    steps = 0,
                    activeMinutes = 0,
                    distanceKm = 0.0,
                    activeCalories = 0,
                    totalCalories = 1250,
                    currentBpm = 74,
                    restingBpm = 64,
                    minBpm = 60,
                    maxBpm = 92,
                    hourlyBpmCsv = "64,62,61,65,70,74,78,76",
                    sleepMinutes = 420,
                    deepMinutes = 100,
                    lightMinutes = 230,
                    remMinutes = 90,
                    spo2Percent = 98,
                    stressScore = 28,
                    waterGlasses = 0,
                )
            )
        }
    }

    suspend fun incrementWaterGlass(delta: Int = 1) {
        val todayKey = todayDateKey()
        val current = dao.getDaySync(todayKey) ?: return
        val updated = (current.waterGlasses + delta).coerceIn(0, 16)
        dao.upsertDay(current.copy(waterGlasses = updated))
    }

    suspend fun applyLiveWatchTelemetry(
        bpm: Int?,
        additionalSteps: Int = 0,
        spo2Percent: Int? = null,
        stressScore: Int? = null,
    ) {
        val todayKey = todayDateKey()
        val current = dao.getDaySync(todayKey) ?: return
        val newSteps = current.steps + additionalSteps
        val newDist = ((newSteps * 0.00076) * 100.0).roundToInt() / 100.0
        val newActiveCal = (newSteps * 0.042).roundToInt()
        val newTotalCal = newActiveCal + 1380
        val newActiveMin = (newSteps / 98).coerceAtLeast(current.activeMinutes)

        val validBpm = bpm?.takeIf { it in 35..220 }
        val newMinBpm = if (validBpm != null) minOf(current.minBpm, validBpm) else current.minBpm
        val newMaxBpm = if (validBpm != null) maxOf(current.maxBpm, validBpm) else current.maxBpm
        val existingHourly = current.hourlyBpmCsv
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .toMutableList()
        if (validBpm != null) {
            if (existingHourly.isEmpty()) {
                existingHourly.add(validBpm)
            } else {
                existingHourly[existingHourly.lastIndex] = validBpm
            }
        }

        dao.upsertDay(
            current.copy(
                steps = newSteps,
                distanceKm = newDist,
                activeCalories = newActiveCal,
                totalCalories = newTotalCal,
                activeMinutes = newActiveMin,
                currentBpm = validBpm ?: current.currentBpm,
                minBpm = newMinBpm,
                maxBpm = newMaxBpm,
                hourlyBpmCsv = existingHourly.joinToString(","),
                spo2Percent = spo2Percent ?: current.spo2Percent,
                stressScore = stressScore ?: current.stressScore,
            )
        )
    }

    suspend fun saveCompletedWorkout(
        type: WorkoutType,
        startTimeMillis: Long,
        durationSeconds: Int,
        caloriesBurned: Int,
        avgHeartRate: Int,
        distanceKm: Double,
    ) {
        dao.insertWorkout(
            WorkoutSessionEntity(
                workoutTypeName = type.name,
                startTimeMillis = startTimeMillis,
                durationSeconds = durationSeconds,
                caloriesBurned = caloriesBurned,
                avgHeartRate = avgHeartRate,
                distanceKm = distanceKm,
            )
        )
        val todayKey = todayDateKey()
        val current = dao.getDaySync(todayKey)
        if (current != null) {
            val addedMins = (durationSeconds / 60).coerceAtLeast(1)
            val addedSteps = ((durationSeconds / 60.0) * type.stepsPerMinute).roundToInt()
            val newSteps = current.steps + addedSteps
            val newDist = ((current.distanceKm + distanceKm) * 100.0).roundToInt() / 100.0
            val newActiveCal = current.activeCalories + caloriesBurned
            dao.upsertDay(
                current.copy(
                    steps = newSteps,
                    activeMinutes = current.activeMinutes + addedMins,
                    distanceKm = newDist,
                    activeCalories = newActiveCal,
                    totalCalories = newActiveCal + 1380,
                    maxBpm = maxOf(current.maxBpm, avgHeartRate),
                )
            )
        }
    }

    suspend fun deleteWorkout(id: Long) {
        dao.deleteWorkout(id)
    }

    private fun toHinglishDay(engDay: String): String = when (engDay.lowercase(Locale.US)) {
        "mon" -> "Som"
        "tue" -> "Mangal"
        "wed" -> "Budh"
        "thu" -> "Guru"
        "fri" -> "Shukra"
        "sat" -> "Shani"
        "sun" -> "Ravi"
        else -> engDay
    }

    private fun DailySummaryEntity.toDomain(): DailyFitnessMetrics {
        val hourly = hourlyBpmCsv.split(",").mapNotNull { it.trim().toIntOrNull() }
            .ifEmpty { listOf(currentBpm) }
        return DailyFitnessMetrics(
            dateKey = dateKey,
            dayShortLabel = dayShortLabel,
            steps = steps,
            activeMinutes = activeMinutes,
            distanceKm = distanceKm,
            activeCalories = activeCalories,
            totalCalories = totalCalories,
            currentBpm = currentBpm,
            restingBpm = restingBpm,
            minBpm = minBpm,
            maxBpm = maxBpm,
            hourlyBpm = hourly,
            sleepMinutes = sleepMinutes,
            deepMinutes = deepMinutes,
            lightMinutes = lightMinutes,
            remMinutes = remMinutes,
            spo2Percent = spo2Percent,
            stressScore = stressScore,
            waterGlasses = waterGlasses,
        )
    }

    private fun WorkoutSessionEntity.toDomain(): WorkoutSession {
        val type = WorkoutType.entries.firstOrNull { it.name == workoutTypeName } ?: WorkoutType.WALKING
        return WorkoutSession(
            id = id,
            type = type,
            startTimeMillis = startTimeMillis,
            durationSeconds = durationSeconds,
            caloriesBurned = caloriesBurned,
            avgHeartRate = avgHeartRate,
            distanceKm = distanceKm,
        )
    }
}
