package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "workout_sessions")
data class WorkoutSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutTypeName: String,
    val startTimeMillis: Long,
    val durationSeconds: Int,
    val caloriesBurned: Int,
    val avgHeartRate: Int,
    val distanceKm: Double,
)
