package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.DailyFitnessMetrics
import com.example.data.model.UserProfile
import com.example.data.model.WorkoutSession
import com.example.data.model.WorkoutType
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

class FirestoreFitnessRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val dateKeyFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val dayLabelFormatter = SimpleDateFormat("EEE", Locale.US)

    fun todayDateKey(): String = dateKeyFormatter.format(Calendar.getInstance().time)

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserProfile(userId: String): Flow<UserProfileDoc?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserProfileDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeLast7Days(userId: String): Flow<List<DailyFitnessMetrics>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/daily_summaries"
        emitAll(
            db.collection("users").document(uid).collection("daily_summaries")
                .orderBy("dateKey", Query.Direction.DESCENDING)
                .limit(7)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DailySummaryDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedBy { it.dateKey }.map { it.toDomain() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeWorkouts(userId: String): Flow<List<WorkoutSession>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/workouts"
        emitAll(
            db.collection("users").document(uid).collection("workouts")
                .orderBy("startTimeMillis", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WorkoutSessionDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).map { it.toDomain() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserSeeded(userId: String, displayName: String?): Result<Unit> {
        val userPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }

            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            if (!userSnap.exists()) {
                val safeName = displayName?.trim()?.takeIf { it.isNotEmpty() }?.take(50) ?: "Mitra"
                val profilePayload = mapOf(
                    "userId" to uid,
                    "name" to safeName,
                    "age" to 34,
                    "heightCm" to 170,
                    "weightKg" to 68,
                    "dailyStepGoal" to 8000,
                    "darkModeEnabled" to false,
                    "demoWatchModeEnabled" to false,
                    "pairedWatchName" to "",
                    "pairedWatchAddress" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                userRef.set(profilePayload).await()
            }

            val summariesCol = userRef.collection("daily_summaries")
            val todayKey = todayDateKey()
            val todaySnap = summariesCol.document(todayKey).get().await()
            val existingCount = summariesCol.limit(1).get().await().size()

            if (existingCount == 0) {
                val calendar = Calendar.getInstance()
                val presetSteps = listOf(6420, 8350, 5180, 9120, 7640, 8890, 5430)
                val presetSleep = listOf(410, 445, 375, 460, 405, 430, 425)
                val presetSpo2 = listOf(98, 99, 97, 98, 98, 99, 98)
                val presetStress = listOf(32, 26, 44, 24, 35, 29, 28)

                val batch = db.batch()
                for (offset in 6 downTo 0) {
                    val dayCal = (calendar.clone() as Calendar).apply {
                        add(Calendar.DAY_OF_YEAR, -offset)
                    }
                    val idx = 6 - offset
                    val key = dateKeyFormatter.format(dayCal.time)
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
                    val label = if (offset == 0) "Aaj" else toHinglishDay(dayLabelFormatter.format(dayCal.time))

                    val docPayload = mapOf(
                        "userId" to uid,
                        "dateKey" to key,
                        "dayShortLabel" to label,
                        "steps" to steps,
                        "activeMinutes" to activeMin,
                        "distanceKm" to distKm,
                        "activeCalories" to activeKcal,
                        "totalCalories" to totalKcal,
                        "currentBpm" to 76,
                        "restingBpm" to 64,
                        "minBpm" to 58,
                        "maxBpm" to 128,
                        "hourlyBpm" to hourly,
                        "sleepMinutes" to sleepMin,
                        "deepMinutes" to deepMin,
                        "lightMinutes" to lightMin,
                        "remMinutes" to remMin,
                        "spo2Percent" to presetSpo2[idx],
                        "stressScore" to presetStress[idx],
                        "waterGlasses" to if (offset == 0) 4 else 7,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    batch.set(summariesCol.document(key), docPayload)
                }
                batch.commit().await()
            } else if (!todaySnap.exists()) {
                val todayPayload = mapOf(
                    "userId" to uid,
                    "dateKey" to todayKey,
                    "dayShortLabel" to "Aaj",
                    "steps" to 0,
                    "activeMinutes" to 0,
                    "distanceKm" to 0.0,
                    "activeCalories" to 0,
                    "totalCalories" to 1380,
                    "currentBpm" to 74,
                    "restingBpm" to 64,
                    "minBpm" to 60,
                    "maxBpm" to 92,
                    "hourlyBpm" to listOf(64, 62, 61, 65, 70, 74, 78, 76),
                    "sleepMinutes" to 420,
                    "deepMinutes" to 100,
                    "lightMinutes" to 230,
                    "remMinutes" to 90,
                    "spo2Percent" to 98,
                    "stressScore" to 28,
                    "waterGlasses" to 0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                summariesCol.document(todayKey).set(todayPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(userId: String, profile: UserProfile): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val safeName = profile.name.trim().ifEmpty { "Mitra" }.take(50)
            db.collection("users").document(uid).update(
                mapOf(
                    "name" to safeName,
                    "age" to profile.age.coerceIn(10, 110),
                    "heightCm" to profile.heightCm.coerceIn(90, 240),
                    "weightKg" to profile.weightKg.coerceIn(25, 250),
                    "dailyStepGoal" to profile.dailyStepGoal.coerceIn(1000, 50000),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setDarkMode(userId: String, enabled: Boolean): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            db.collection("users").document(uid).update(
                mapOf(
                    "darkModeEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setDemoWatchMode(userId: String, enabled: Boolean): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            db.collection("users").document(uid).update(
                mapOf(
                    "demoWatchModeEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setPairedWatch(userId: String, name: String, address: String): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            db.collection("users").document(uid).update(
                mapOf(
                    "pairedWatchName" to name.take(80),
                    "pairedWatchAddress" to address.take(64),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun incrementWaterGlass(userId: String, currentMetrics: DailyFitnessMetrics?, delta: Int): Result<Unit> {
        val todayKey = todayDateKey()
        val docPath = "users/$userId/daily_summaries/$todayKey"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val currentGlasses = currentMetrics?.waterGlasses ?: 0
            val updatedGlasses = (currentGlasses + delta).coerceIn(0, 30)
            db.collection("users").document(uid)
                .collection("daily_summaries").document(todayKey)
                .update(
                    mapOf(
                        "waterGlasses" to updatedGlasses,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun applyLiveWatchTelemetry(
        userId: String,
        currentMetrics: DailyFitnessMetrics,
        bpm: Int?,
        additionalSteps: Int,
        spo2Percent: Int?,
        stressScore: Int?,
    ): Result<Unit> {
        val todayKey = currentMetrics.dateKey.ifBlank { todayDateKey() }
        val docPath = "users/$userId/daily_summaries/$todayKey"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }

            val newSteps = (currentMetrics.steps + additionalSteps).coerceIn(0, 200000)
            val newDist = ((newSteps * 0.00076) * 100.0).roundToInt() / 100.0
            val newActiveCal = (newSteps * 0.042).roundToInt().coerceIn(0, 50000)
            val newTotalCal = (newActiveCal + 1380).coerceIn(0, 60000)
            val newActiveMin = (newSteps / 98).coerceAtLeast(currentMetrics.activeMinutes).coerceIn(0, 1440)

            val validBpm = bpm?.takeIf { it in 35..220 }
            val newCurrentBpm = validBpm ?: currentMetrics.currentBpm
            val newMinBpm = minOf(currentMetrics.minBpm, newCurrentBpm).coerceIn(30, 220)
            val newMaxBpm = maxOf(currentMetrics.maxBpm, newCurrentBpm).coerceIn(30, 240)
            val updatedHourly = currentMetrics.hourlyBpm.toMutableList().apply {
                if (isEmpty()) add(newCurrentBpm) else this[lastIndex] = newCurrentBpm
            }.takeLast(24)

            db.collection("users").document(uid)
                .collection("daily_summaries").document(todayKey)
                .update(
                    mapOf(
                        "steps" to newSteps,
                        "distanceKm" to newDist,
                        "activeCalories" to newActiveCal,
                        "totalCalories" to newTotalCal,
                        "activeMinutes" to newActiveMin,
                        "currentBpm" to newCurrentBpm,
                        "minBpm" to newMinBpm,
                        "maxBpm" to newMaxBpm,
                        "hourlyBpm" to updatedHourly,
                        "spo2Percent" to (spo2Percent ?: currentMetrics.spo2Percent).coerceIn(70, 100),
                        "stressScore" to (stressScore ?: currentMetrics.stressScore).coerceIn(0, 100),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveCompletedWorkout(
        userId: String,
        currentMetrics: DailyFitnessMetrics?,
        type: WorkoutType,
        startTimeMillis: Long,
        durationSeconds: Int,
        caloriesBurned: Int,
        avgHeartRate: Int,
        distanceKm: Double,
    ): Result<Unit> {
        val workoutRef = db.collection("users").document(userId).collection("workouts").document()
        val docPath = workoutRef.path
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }

            val safeDuration = durationSeconds.coerceIn(1, 86400)
            val safeCalories = caloriesBurned.coerceIn(0, 20000)
            val safeAvgBpm = avgHeartRate.coerceIn(30, 240)
            val safeDist = distanceKm.coerceIn(0.0, 500.0)

            val workoutPayload = mapOf(
                "userId" to uid,
                "workoutTypeName" to type.name,
                "startTimeMillis" to startTimeMillis.coerceAtLeast(1L),
                "durationSeconds" to safeDuration,
                "caloriesBurned" to safeCalories,
                "avgHeartRate" to safeAvgBpm,
                "distanceKm" to safeDist,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            workoutRef.set(workoutPayload).await()

            if (currentMetrics != null) {
                val addedMins = (safeDuration / 60).coerceAtLeast(1)
                val addedSteps = ((safeDuration / 60.0) * type.stepsPerMinute).roundToInt()
                val newSteps = (currentMetrics.steps + addedSteps).coerceIn(0, 200000)
                val newDist = (((currentMetrics.distanceKm + safeDist) * 100.0).roundToInt() / 100.0).coerceIn(0.0, 500.0)
                val newActiveCal = (currentMetrics.activeCalories + safeCalories).coerceIn(0, 50000)

                db.collection("users").document(uid)
                    .collection("daily_summaries").document(currentMetrics.dateKey)
                    .update(
                        mapOf(
                            "steps" to newSteps,
                            "activeMinutes" to (currentMetrics.activeMinutes + addedMins).coerceIn(0, 1440),
                            "distanceKm" to newDist,
                            "activeCalories" to newActiveCal,
                            "totalCalories" to (newActiveCal + 1380).coerceIn(0, 60000),
                            "maxBpm" to maxOf(currentMetrics.maxBpm, safeAvgBpm).coerceIn(30, 240),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteWorkout(userId: String, workoutDocId: String): Result<Unit> {
        val docPath = "users/$userId/workouts/$workoutDocId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(workoutDocId.isNotBlank()) { "Workout ID must not be blank" }
            db.collection("users").document(uid)
                .collection("workouts").document(workoutDocId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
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
}
