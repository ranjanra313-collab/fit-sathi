package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bloodtype
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.DailyFitnessMetrics
import com.example.data.model.DiscoveredWatch
import com.example.data.model.UserProfile
import com.example.data.model.WatchConnectionState
import com.example.ui.components.FitCard
import com.example.ui.components.HourlyHeartRateChart
import com.example.ui.components.SleepStageBar
import com.example.ui.components.StatusPill
import com.example.ui.components.StepProgressRing
import com.example.ui.components.WatchConnectionCard
import com.example.ui.components.formatIndianOrPlainNumber
import com.example.ui.components.formatMinutesToHoursMins
import com.example.ui.theme.LocalFitnessColors

@Composable
fun HomeScreen(
    userProfile: UserProfile,
    todayMetrics: DailyFitnessMetrics?,
    watchState: WatchConnectionState,
    isDarkMode: Boolean,
    onToggleDarkMode: () -> Unit,
    onStartWatchScan: () -> Unit,
    onSelectWatch: (DiscoveredWatch) -> Unit,
    onDisconnectWatch: () -> Unit,
    onToggleDemoMode: (Boolean) -> Unit,
    onBluetoothPermissionDenied: () -> Unit,
    onAddWaterGlass: (Int) -> Unit,
    onOpenWatchTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fitnessColors = LocalFitnessColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Greeting & Theme Toggle Header
        item {
            Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Namaste, ${userProfile.name}!",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Secure & Fast",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        IconButton(
                            onClick = onToggleDarkMode,
                            modifier = Modifier.testTag("theme_toggle_button"),
                        ) {
                            Icon(
                                imageVector = if (isDarkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = "Light ya Dark mode badlein",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }

        // Prominent Samsung Watch Connect Card
        item {
            WatchConnectionCard(
                watchState = watchState,
                onStartScan = onStartWatchScan,
                onSelectWatch = onSelectWatch,
                onDisconnect = onDisconnectWatch,
                onToggleDemoMode = onToggleDemoMode,
                onPermissionsDenied = onBluetoothPermissionDenied,
                onOpenWatchTab = onOpenWatchTab,
                modifier = Modifier.widthIn(max = 720.dp),
            )
        }

        val metrics = todayMetrics
        if (metrics != null) {
            // 1. Steps & Distance Circular Progress Ring
            item {
                FitCard(modifier = Modifier.widthIn(max = 720.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Aaj Ke Steps",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        StatusPill(
                            text = "Target: ${formatIndianOrPlainNumber(userProfile.dailyStepGoal)}",
                            textColor = MaterialTheme.colorScheme.primary,
                            backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        StepProgressRing(
                            steps = metrics.steps,
                            goal = userProfile.dailyStepGoal,
                            progressColor = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MiniMetricTile(
                            icon = Icons.AutoMirrored.Filled.DirectionsWalk,
                            tint = MaterialTheme.colorScheme.primary,
                            bg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            value = String.format(java.util.Locale.US, "%.2f km", metrics.distanceKm),
                            label = "Chale",
                            modifier = Modifier.weight(1f),
                        )
                        MiniMetricTile(
                            icon = Icons.Default.Timer,
                            tint = fitnessColors.calorie,
                            bg = fitnessColors.calorieContainer.copy(alpha = 0.65f),
                            value = "${metrics.activeMinutes} min",
                            label = "Active Time",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 2. Heart Rate Card (Live BPM + Rest/Min/Max + Hourly Graph)
            item {
                FitCard(modifier = Modifier.widthIn(max = 720.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(fitnessColors.heartContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Favorite,
                                    contentDescription = null,
                                    tint = fitnessColors.heart,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Dil Ki Dhadkan",
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text(
                                    text = "Heart Rate (BPM)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "${metrics.currentBpm}",
                                style = MaterialTheme.typography.displayMedium,
                                color = fitnessColors.heart,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "BPM",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 6.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BpmStatChip("Aaram (Rest)", "${metrics.restingBpm} BPM", Modifier.weight(1f))
                        BpmStatChip("Kam (Min)", "${metrics.minBpm} BPM", Modifier.weight(1f))
                        BpmStatChip("Zyada (Max)", "${metrics.maxBpm} BPM", Modifier.weight(1f))
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HourlyHeartRateChart(
                        values = metrics.hourlyBpm,
                        lineColor = fitnessColors.heart,
                    )
                }
            }

            // 3. Calories Burned Card
            item {
                FitCard(modifier = Modifier.widthIn(max = 720.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(fitnessColors.calorieContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = fitnessColors.calorie,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Calories Burn Hui", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "Aaj ki Active + Total Energy",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            text = "${formatIndianOrPlainNumber(metrics.totalCalories)} kcal",
                            style = MaterialTheme.typography.headlineMedium,
                            color = fitnessColors.calorie,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    val activeRatio = (metrics.activeCalories.toFloat() / 600f).coerceIn(0.05f, 1f)
                    LinearProgressIndicator(
                        progress = { activeRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                            .clip(RoundedCornerShape(50)),
                        color = fitnessColors.calorie,
                        trackColor = fitnessColors.calorieContainer,
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Active Burn: ${metrics.activeCalories} kcal",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Resting: ${metrics.totalCalories - metrics.activeCalories} kcal",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // 4. Sleep Tracker Card
            item {
                FitCard(modifier = Modifier.widthIn(max = 720.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(fitnessColors.sleepContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bedtime,
                                    contentDescription = null,
                                    tint = fitnessColors.sleep,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Neend (Sleep)", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    text = formatMinutesToHoursMins(metrics.sleepMinutes),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = fitnessColors.sleep,
                                )
                            }
                        }

                        StatusPill(
                            text = metrics.sleepQualityLabel,
                            textColor = fitnessColors.sleep,
                            backgroundColor = fitnessColors.sleepContainer,
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    SleepStageBar(
                        deepMinutes = metrics.deepMinutes,
                        lightMinutes = metrics.lightMinutes,
                        remMinutes = metrics.remMinutes,
                        deepColor = fitnessColors.sleep,
                        lightColor = fitnessColors.sleep.copy(alpha = 0.45f),
                        remColor = MaterialTheme.colorScheme.primary,
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        SleepLegendItem("Gehri (Deep)", formatMinutesToHoursMins(metrics.deepMinutes), fitnessColors.sleep)
                        SleepLegendItem("Halki (Light)", formatMinutesToHoursMins(metrics.lightMinutes), fitnessColors.sleep.copy(alpha = 0.55f))
                        SleepLegendItem("REM", formatMinutesToHoursMins(metrics.remMinutes), MaterialTheme.colorScheme.primary)
                    }
                }
            }

            // 5. SpO2 & Stress Cards (Side-by-Side)
            item {
                Row(
                    modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FitCard(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Bloodtype,
                                contentDescription = null,
                                tint = fitnessColors.water,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Oxygen (SpO2)", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "${metrics.spo2Percent}%",
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        StatusPill(
                            text = metrics.spo2StatusLabel,
                            textColor = if (metrics.spo2Percent >= 95) fitnessColors.good else fitnessColors.warning,
                            backgroundColor = if (metrics.spo2Percent >= 95) fitnessColors.goodContainer else fitnessColors.warningContainer,
                        )
                    }

                    FitCard(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.SelfImprovement,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Stress Level", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "${metrics.stressScore}/100",
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        StatusPill(
                            text = metrics.stressStatusLabel,
                            textColor = if (metrics.stressScore <= 60) fitnessColors.good else fitnessColors.warning,
                            backgroundColor = if (metrics.stressScore <= 60) fitnessColors.goodContainer else fitnessColors.warningContainer,
                        )
                    }
                }
            }

            // 6. Water Intake (+1 Glass Counter)
            item {
                FitCard(modifier = Modifier.widthIn(max = 720.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(fitnessColors.waterContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WaterDrop,
                                    contentDescription = null,
                                    tint = fitnessColors.water,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Paani Piya (Water)", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    text = "${metrics.waterGlasses} / 8 Glass aaj piye",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            IconButton(
                                onClick = { onAddWaterGlass(-1) },
                                enabled = metrics.waterGlasses > 0,
                                modifier = Modifier.testTag("remove_water_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Remove,
                                    contentDescription = "1 glass kam karein",
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Visual 8 glass indicators
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        repeat(8) { idx ->
                            val filled = idx < metrics.waterGlasses
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (filled) fitnessColors.water else fitnessColors.waterContainer
                                    )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = { onAddWaterGlass(1) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("add_water_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = fitnessColors.water,
                            contentColor = Color.White,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Default.WaterDrop,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "+1 Glass Paani",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun MiniMetricTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    bg: Color,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = bg,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun BpmStatChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SleepLegendItem(
    title: String,
    duration: String,
    color: Color,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(duration, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}
