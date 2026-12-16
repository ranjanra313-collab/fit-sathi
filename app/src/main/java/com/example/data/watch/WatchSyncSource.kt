package com.example.data.watch

import com.example.data.model.DiscoveredWatch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

data class WatchTelemetryPacket(
    val heartRateBpm: Int? = null,
    val batteryPercent: Int? = null,
    val stepDelta: Int = 0,
    val spo2Percent: Int? = null,
    val stressScore: Int? = null,
    val timestampMillis: Long = System.currentTimeMillis(),
)

sealed interface WatchSyncEvent {
    data object Idle : WatchSyncEvent
    data object Scanning : WatchSyncEvent
    data class DevicesFound(val devices: List<DiscoveredWatch>) : WatchSyncEvent
    data class Connecting(val watch: DiscoveredWatch) : WatchSyncEvent
    data class Connected(val watch: DiscoveredWatch, val batteryPercent: Int) : WatchSyncEvent
    data class Error(val message: String) : WatchSyncEvent
}

/**
 * Modular interface for smartwatch & health sync providers:
 * - [BleWatchSyncSource] for direct Android Bluetooth LE (Heart Rate & Battery GATT profiles)
 * - [SimulatedSamsungWatchSource] for Demo Samsung Watch Mode
 * - [HealthConnectSyncAdapter] ready for Android Health Connect / Samsung Health integration
 */
interface WatchSyncSource {
    val syncEvent: StateFlow<WatchSyncEvent>
    val telemetryStream: Flow<WatchTelemetryPacket>

    fun isSupported(): Boolean
    fun isReady(): Boolean
    fun startScan()
    fun stopScan()
    fun connect(watch: DiscoveredWatch)
    fun disconnect()
}
