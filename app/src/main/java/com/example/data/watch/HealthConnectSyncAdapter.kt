package com.example.data.watch

/**
 * Modular extension point for future Android Health Connect & Samsung Health SDK integration.
 * Keeping this adapter separate from UI & Room allows plugging in official Health Connect
 * permissions and Steps/HeartRate/Sleep record readers without touching screens or ViewModels.
 */
interface HealthConnectSyncBridge {
    fun isHealthConnectAvailable(): Boolean
    suspend fun pullTodayStepsAndSleep(): WatchTelemetryPacket?
}

class StubHealthConnectSyncBridge : HealthConnectSyncBridge {
    override fun isHealthConnectAvailable(): Boolean = false

    override suspend fun pullTodayStepsAndSleep(): WatchTelemetryPacket? = null
}
