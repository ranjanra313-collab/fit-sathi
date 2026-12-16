package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_summaries")
data class DailySummaryEntity(
    @PrimaryKey val dateKey: String, // yyyy-MM-dd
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
    val hourlyBpmCsv: String,
    val sleepMinutes: Int,
    val deepMinutes: Int,
    val lightMinutes: Int,
    val remMinutes: Int,
    val spo2Percent: Int,
    val stressScore: Int,
    val waterGlasses: Int,
)
