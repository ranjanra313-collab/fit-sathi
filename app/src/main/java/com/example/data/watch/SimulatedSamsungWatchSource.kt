package com.example.data.watch

import com.example.data.model.DiscoveredWatch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

class SimulatedSamsungWatchSource : WatchSyncSource {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val demoDevices = listOf(
        DiscoveredWatch(
            name = "Galaxy Watch7 (44mm)",
            address = "SM-R940-DEMO-01",
            rssi = -46,
            batteryEstimate = 84,
            isSamsung = true,
            isSimulated = true,
        ),
        DiscoveredWatch(
            name = "Galaxy Fit3",
            address = "SM-R390-DEMO-02",
            rssi = -54,
            batteryEstimate = 92,
            isSamsung = true,
            isSimulated = true,
        ),
        DiscoveredWatch(
            name = "Galaxy Watch6 Classic",
            address = "SM-R960-DEMO-03",
            rssi = -61,
            batteryEstimate = 71,
            isSamsung = true,
            isSimulated = true,
        ),
    )

    private val _syncEvent = MutableStateFlow<WatchSyncEvent>(WatchSyncEvent.Idle)
    override val syncEvent: StateFlow<WatchSyncEvent> = _syncEvent.asStateFlow()

    private val _telemetryStream = MutableSharedFlow<WatchTelemetryPacket>(
        replay = 0,
        extraBufferCapacity = 32,
    )
    override val telemetryStream: Flow<WatchTelemetryPacket> = _telemetryStream

    private var scanJob: Job? = null
    private var streamJob: Job? = null
    private var currentBattery = 84

    override fun isSupported(): Boolean = true
    override fun isReady(): Boolean = true

    override fun startScan() {
        scanJob?.cancel()
        scanJob = scope.launch {
            _syncEvent.value = WatchSyncEvent.Scanning
            delay(900)
            _syncEvent.value = WatchSyncEvent.DevicesFound(demoDevices)
        }
    }

    override fun stopScan() {
        scanJob?.cancel()
    }

    override fun connect(watch: DiscoveredWatch) {
        scanJob?.cancel()
        streamJob?.cancel()
        currentBattery = watch.batteryEstimate ?: 84
        streamJob = scope.launch {
            _syncEvent.value = WatchSyncEvent.Connecting(watch)
            delay(650)
            _syncEvent.value = WatchSyncEvent.Connected(watch, currentBattery)

            var tick = 0
            var bpm = 76
            while (isActive) {
                bpm = (bpm + Random.nextInt(-3, 4)).coerceIn(66, 94)
                val stepDelta = if (tick % 2 == 0) Random.nextInt(3, 9) else 0
                val spo2 = if (tick % 5 == 0) Random.nextInt(97, 100) else null
                val stress = if (tick % 6 == 0) Random.nextInt(22, 36) else null
                _telemetryStream.emit(
                    WatchTelemetryPacket(
                        heartRateBpm = bpm,
                        batteryPercent = currentBattery,
                        stepDelta = stepDelta,
                        spo2Percent = spo2,
                        stressScore = stress,
                    )
                )
                tick++
                delay(3000)
            }
        }
    }

    fun connectDefaultWatchImmediately() {
        connect(demoDevices.first())
    }

    override fun disconnect() {
        scanJob?.cancel()
        streamJob?.cancel()
        _syncEvent.value = WatchSyncEvent.Idle
    }
}
