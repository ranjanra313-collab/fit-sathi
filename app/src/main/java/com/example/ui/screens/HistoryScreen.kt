package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.DailyFitnessMetrics
import com.example.ui.components.FitCard
import com.example.ui.components.StatusPill
import com.example.ui.components.WeeklyBarChart
import com.example.ui.components.formatIndianOrPlainNumber
import com.example.ui.components.formatMinutesToHoursMins
import com.example.ui.theme.LocalFitnessColors
import kotlin.math.roundToInt

@Composable
fun HistoryScreen(
    last7Days: List<DailyFitnessMetrics>,
    dailyStepGoal: Int,
    modifier: Modifier = Modifier,
) {
    val fitnessColors = LocalFitnessColors.current
    var selectedDayIndex by remember(last7Days.size) {
        mutableIntStateOf((last7Days.size - 1).coerceAtLeast(0))
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                Text(
                    text = "Pichhle 7 Din Ki Report",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = "Kisi bhi din ke bar par tap karke detail dekhein",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (last7Days.isEmpty()) {
            item {
                FitCard(modifier = Modifier.widthIn(max = 720.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Default.BarChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Data load ho raha hai...", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        } else {
            val safeIndex = selectedDayIndex.coerceIn(0, last7Days.lastIndex)
            val selectedDay = last7Days[safeIndex]
            val avgSteps = (last7Days.map { it.steps }.average()).roundToInt()
            val avgSleepMin = (last7Days.map { it.sleepMinutes }.average()).roundToInt()
            val totalWeekKcal = last7Days.sumOf { it.activeCalories }

            // Weekly Overview Summary + Selected Day Spotlight
            item {
                FitCard(
                    modifier = Modifier.widthIn(max = 720.dp),
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${selectedDay.dayShortLabel} (${selectedDay.dateKey})",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        StatusPill(
                            text = "Chuna Hua Din",
                            textColor = MaterialTheme.colorScheme.primary,
                            backgroundColor = MaterialTheme.colorScheme.surface,
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DaySpotlightChip("Steps", formatIndianOrPlainNumber(selectedDay.steps), Modifier.weight(1f))
                        DaySpotlightChip("Active kcal", "${selectedDay.activeCalories}", Modifier.weight(1f))
                        DaySpotlightChip("Neend", formatMinutesToHoursMins(selectedDay.sleepMinutes), Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "7-Din Average: ${formatIndianOrPlainNumber(avgSteps)} steps/din • Total Active: ${formatIndianOrPlainNumber(totalWeekKcal)} kcal • Avg Neend: ${formatMinutesToHoursMins(avgSleepMin)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 1. 7-Day Steps Bar Chart
            item {
                FitCard(modifier = Modifier.widthIn(max = 720.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.DirectionsWalk,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("7 Din Ke Steps", style = MaterialTheme.typography.titleLarge)
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    WeeklyBarChart(
                        labels = last7Days.map { it.dayShortLabel },
                        values = last7Days.map { it.steps.toFloat() },
                        valueFormatter = { v ->
                            if (v >= 1000f) String.format(java.util.Locale.US, "%.1fk", v / 1000f) else v.toInt().toString()
                        },
                        barColor = MaterialTheme.colorScheme.primary,
                        selectedIndex = safeIndex,
                        onSelectIndex = { selectedDayIndex = it },
                        goalValue = dailyStepGoal.toFloat(),
                    )
                }
            }

            // 2. 7-Day Calories Bar Chart
            item {
                FitCard(modifier = Modifier.widthIn(max = 720.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.LocalFireDepartment,
                            contentDescription = null,
                            tint = fitnessColors.calorie,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("7 Din Ki Calories (Active)", style = MaterialTheme.typography.titleLarge)
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    WeeklyBarChart(
                        labels = last7Days.map { it.dayShortLabel },
                        values = last7Days.map { it.activeCalories.toFloat() },
                        valueFormatter = { v -> "${v.toInt()}" },
                        barColor = fitnessColors.calorie,
                        selectedIndex = safeIndex,
                        onSelectIndex = { selectedDayIndex = it },
                    )
                }
            }

            // 3. 7-Day Sleep Bar Chart
            item {
                FitCard(modifier = Modifier.widthIn(max = 720.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Bedtime,
                            contentDescription = null,
                            tint = fitnessColors.sleep,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("7 Din Ki Neend (Ghante)", style = MaterialTheme.typography.titleLarge)
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    WeeklyBarChart(
                        labels = last7Days.map { it.dayShortLabel },
                        values = last7Days.map { it.sleepMinutes / 60f },
                        valueFormatter = { v -> String.format(java.util.Locale.US, "%.1fh", v) },
                        barColor = fitnessColors.sleep,
                        selectedIndex = safeIndex,
                        onSelectIndex = { selectedDayIndex = it },
                        goalValue = 7.5f,
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun DaySpotlightChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}
