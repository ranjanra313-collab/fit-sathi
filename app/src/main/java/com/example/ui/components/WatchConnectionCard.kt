package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.BluetoothSearching
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.DiscoveredWatch
import com.example.data.model.WatchConnectionState
import com.example.data.model.WatchConnectionStep
import com.example.ui.theme.LocalFitnessColors

@Composable
fun rememberBleScanLauncher(
    onPermissionsGranted: () -> Unit,
    onPermissionsDenied: () -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val requiredPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT,
        )
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val allGranted = results.values.all { it }
        if (allGranted) onPermissionsGranted() else onPermissionsDenied()
    }

    return {
        val hasAll = requiredPermissions.all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
        if (hasAll) {
            onPermissionsGranted()
        } else {
            launcher.launch(requiredPermissions)
        }
    }
}

@Composable
fun WatchConnectionCard(
    watchState: WatchConnectionState,
    onStartScan: () -> Unit,
    onSelectWatch: (DiscoveredWatch) -> Unit,
    onDisconnect: () -> Unit,
    onToggleDemoMode: (Boolean) -> Unit,
    onPermissionsDenied: () -> Unit,
    showHeroImage: Boolean = false,
    onOpenWatchTab: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val fitnessColors = LocalFitnessColors.current
    val launchBleScan = rememberBleScanLauncher(
        onPermissionsGranted = onStartScan,
        onPermissionsDenied = onPermissionsDenied,
    )

    val cardContainer = if (watchState.step == WatchConnectionStep.CONNECTED) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    FitCard(
        modifier = modifier,
        containerColor = cardContainer,
        borderColor = if (watchState.step == WatchConnectionStep.CONNECTED) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
        },
    ) {
        if (showHeroImage) {
            Image(
                painter = painterResource(id = R.drawable.img_galaxy_watch_hero_1797445390042),
                contentDescription = "Samsung Galaxy Watch illustration",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp)
                    .clip(RoundedCornerShape(18.dp)),
                contentScale = ContentScale.Crop,
            )
            Spacer(modifier = Modifier.height(14.dp))
        }

        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(
                            if (watchState.step == WatchConnectionStep.CONNECTED) {
                                fitnessColors.goodContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            }
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (watchState.step == WatchConnectionStep.CONNECTED) {
                            Icons.Default.BluetoothConnected
                        } else {
                            Icons.Default.Watch
                        },
                        contentDescription = null,
                        tint = if (watchState.step == WatchConnectionStep.CONNECTED) {
                            fitnessColors.good
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (watchState.step == WatchConnectionStep.CONNECTED) {
                            watchState.connectedWatchName ?: "Samsung Watch"
                        } else {
                            "Samsung Watch Jodein"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (watchState.step == WatchConnectionStep.CONNECTED) {
                            watchState.lastSyncLabel
                        } else {
                            "Galaxy Watch & Galaxy Fit ke liye"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (watchState.step == WatchConnectionStep.CONNECTED) {
                StatusPill(
                    text = if (watchState.isDemoMode) "Connected (Demo)" else "Connected",
                    textColor = fitnessColors.good,
                    backgroundColor = fitnessColors.goodContainer,
                    icon = Icons.Default.CheckCircle,
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Connected Details
        if (watchState.step == WatchConnectionStep.CONNECTED) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.BatteryChargingFull,
                            contentDescription = "Watch battery",
                            tint = fitnessColors.good,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Watch Battery",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "${watchState.batteryPercent}%",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = onDisconnect,
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("disconnect_watch_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.LinkOff,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Disconnect")
                }
            }
        } else {
            // 3-Step Guided Pairing Indicator
            PairingStepIndicator(currentStep = watchState.step)

            Spacer(modifier = Modifier.height(12.dp))

            watchState.statusMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Step 1 / Action Button
            when (watchState.step) {
                WatchConnectionStep.DISCONNECTED -> {
                    Button(
                        onClick = {
                            if (watchState.isDemoMode) onStartScan() else launchBleScan()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("scan_watch_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.BluetoothSearching,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Step 1: Watch Scan Karein",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                WatchConnectionStep.SCANNING -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Paas ki Samsung Watch dhoondh rahe hain...",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }

                WatchConnectionStep.SELECT_DEVICE -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        watchState.discoveredWatches.forEach { watch ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onSelectWatch(watch) }
                                    .testTag("discovered_watch_${watch.address}"),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Watch,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(26.dp),
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = watch.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = if (watch.isSimulated) "Demo Samsung Watch" else "Bluetooth Signal: ${watch.rssi} dBm",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                    ) {
                                        Text(
                                            text = "Connect",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        )
                                    }
                                }
                            }
                        }
                        TextButton(
                            onClick = {
                                if (watchState.isDemoMode) onStartScan() else launchBleScan()
                            },
                            modifier = Modifier
                                .align(Alignment.End)
                                .height(48.dp),
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Dobara Scan Karein")
                        }
                    }
                }

                WatchConnectionStep.CONNECTING -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Watch se turant connect ho raha hai...",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }

                WatchConnectionStep.CONNECTED -> Unit
            }
        }

        // Demo Samsung Watch Mode Toggle — always easy to toggle
        Spacer(modifier = Modifier.height(12.dp))
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Demo Samsung Watch Mode",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Bina watch ke live smartwatch data test karein",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Switch(
                    checked = watchState.isDemoMode,
                    onCheckedChange = onToggleDemoMode,
                    modifier = Modifier.testTag("demo_watch_switch"),
                )
            }
        }

        AnimatedVisibility(visible = onOpenWatchTab != null && watchState.step != WatchConnectionStep.CONNECTED) {
            if (onOpenWatchTab != null) {
                TextButton(
                    onClick = onOpenWatchTab,
                    modifier = Modifier
                        .align(Alignment.End)
                        .height(48.dp),
                ) {
                    Text("Watch & Profile Tab Kholein →")
                }
            }
        }
    }
}

@Composable
private fun PairingStepIndicator(currentStep: WatchConnectionStep) {
    val activeIdx = when (currentStep) {
        WatchConnectionStep.DISCONNECTED, WatchConnectionStep.SCANNING -> 1
        WatchConnectionStep.SELECT_DEVICE -> 2
        WatchConnectionStep.CONNECTING, WatchConnectionStep.CONNECTED -> 3
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        StepBadge(number = "1", label = "Scan Watch", active = activeIdx == 1, done = activeIdx > 1, modifier = Modifier.weight(1f))
        StepBadge(number = "2", label = "Watch Chunein", active = activeIdx == 2, done = activeIdx > 2, modifier = Modifier.weight(1f))
        StepBadge(number = "3", label = "Connect", active = activeIdx == 3, done = false, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun StepBadge(
    number: String,
    label: String,
    active: Boolean,
    done: Boolean,
    modifier: Modifier = Modifier,
) {
    val bg = when {
        active -> MaterialTheme.colorScheme.primaryContainer
        done -> LocalFitnessColors.current.goodContainer
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    }
    val fg = when {
        active -> MaterialTheme.colorScheme.primary
        done -> LocalFitnessColors.current.good
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = bg,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "$number.",
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}
