package com.example.data.watch

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.example.data.model.DiscoveredWatch
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class BleWatchSyncSource(private val context: Context) : WatchSyncSource {

    companion object {
        val HEART_RATE_SERVICE_UUID: UUID = UUID.fromString("0000180d-0000-1000-8000-00805f9b34fb")
        val HEART_RATE_MEASUREMENT_UUID: UUID = UUID.fromString("00002a37-0000-1000-8000-00805f9b34fb")
        val BATTERY_SERVICE_UUID: UUID = UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb")
        val BATTERY_LEVEL_UUID: UUID = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb")
        val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
        private const val SCAN_TIMEOUT_MS = 10_000L
    }

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? get() = bluetoothManager?.adapter
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _syncEvent = MutableStateFlow<WatchSyncEvent>(WatchSyncEvent.Idle)
    override val syncEvent: StateFlow<WatchSyncEvent> = _syncEvent.asStateFlow()

    private val _telemetryStream = MutableSharedFlow<WatchTelemetryPacket>(
        replay = 0,
        extraBufferCapacity = 32,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    override val telemetryStream: Flow<WatchTelemetryPacket> = _telemetryStream

    private val discoveredMap = linkedMapOf<String, Pair<BluetoothDevice, DiscoveredWatch>>()
    private var activeGatt: BluetoothGatt? = null
    private var activeWatch: DiscoveredWatch? = null
    private var lastKnownBattery: Int = 85

    override fun isSupported(): Boolean = bluetoothAdapter != null

    override fun isReady(): Boolean = bluetoothAdapter?.isEnabled == true

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val deviceName = try {
                result.scanRecord?.deviceName ?: device.name
            } catch (_: SecurityException) {
                null
            } ?: return

            val looksLikeSamsungOrFitness =
                deviceName.contains("Galaxy", ignoreCase = true) ||
                    deviceName.contains("Samsung", ignoreCase = true) ||
                    deviceName.contains("Watch", ignoreCase = true) ||
                    deviceName.contains("Fit", ignoreCase = true) ||
                    deviceName.contains("Band", ignoreCase = true) ||
                    result.scanRecord?.serviceUuids?.any {
                        it.uuid == HEART_RATE_SERVICE_UUID
                    } == true

            if (!looksLikeSamsungOrFitness) return

            val isSamsung = deviceName.contains("Galaxy", ignoreCase = true) ||
                deviceName.contains("Samsung", ignoreCase = true)

            val watch = DiscoveredWatch(
                name = deviceName,
                address = device.address,
                rssi = result.rssi,
                batteryEstimate = null,
                isSamsung = isSamsung,
                isSimulated = false,
            )
            discoveredMap[device.address] = device to watch
            _syncEvent.value = WatchSyncEvent.DevicesFound(
                discoveredMap.values
                    .map { it.second }
                    .sortedByDescending { if (it.isSamsung) 1000 + it.rssi else it.rssi }
            )
        }

        override fun onScanFailed(errorCode: Int) {
            _syncEvent.value = WatchSyncEvent.Error(
                "Bluetooth scan shuru nahi ho paya (Code $errorCode). Demo Watch Mode try karein."
            )
        }
    }

    @SuppressLint("MissingPermission")
    override fun startScan() {
        val adapter = bluetoothAdapter
        if (adapter == null) {
            _syncEvent.value = WatchSyncEvent.Error(
                "Is phone/emulator mein Bluetooth hardware nahi mila. Demo Samsung Watch Mode chalu karein!"
            )
            return
        }
        if (!adapter.isEnabled) {
            _syncEvent.value = WatchSyncEvent.Error(
                "Phone ka Bluetooth band hai. Kripya Bluetooth ON karein ya Demo Mode chalu karein."
            )
            return
        }
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            _syncEvent.value = WatchSyncEvent.Error(
                "BLE Scanner uplabdh nahi hai. Demo Samsung Watch Mode chalu karein."
            )
            return
        }

        discoveredMap.clear()

        // Include already-bonded Samsung / Watch devices first for instant 1-tap convenience
        try {
            adapter.bondedDevices?.forEach { bonded ->
                val name = bonded.name ?: return@forEach
                if (name.contains("Galaxy", true) ||
                    name.contains("Samsung", true) ||
                    name.contains("Watch", true) ||
                    name.contains("Fit", true)
                ) {
                    val watch = DiscoveredWatch(
                        name = name,
                        address = bonded.address,
                        rssi = -52,
                        isSamsung = true,
                        isSimulated = false,
                    )
                    discoveredMap[bonded.address] = bonded to watch
                }
            }
        } catch (_: SecurityException) {
            _syncEvent.value = WatchSyncEvent.Error("Bluetooth permission zaroori hai.")
            return
        }

        _syncEvent.value = if (discoveredMap.isNotEmpty()) {
            WatchSyncEvent.DevicesFound(discoveredMap.values.map { it.second })
        } else {
            WatchSyncEvent.Scanning
        }

        try {
            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build()
            scanner.startScan(null, settings, scanCallback)
            mainHandler.removeCallbacksAndMessages(null)
            mainHandler.postDelayed({
                stopScan()
                if (discoveredMap.isEmpty() && _syncEvent.value is WatchSyncEvent.Scanning) {
                    _syncEvent.value = WatchSyncEvent.Error(
                        "Koi Samsung Watch paas nahi mili. Watch ka Bluetooth ON rakhein ya Demo Mode chalu karein."
                    )
                }
            }, SCAN_TIMEOUT_MS)
        } catch (_: SecurityException) {
            _syncEvent.value = WatchSyncEvent.Error("Bluetooth Scan permission allow karein.")
        }
    }

    @SuppressLint("MissingPermission")
    override fun stopScan() {
        mainHandler.removeCallbacksAndMessages(null)
        try {
            bluetoothAdapter?.bluetoothLeScanner?.stopScan(scanCallback)
        } catch (_: Exception) {
        }
    }

    @SuppressLint("MissingPermission")
    override fun connect(watch: DiscoveredWatch) {
        stopScan()
        val device = discoveredMap[watch.address]?.first ?: try {
            bluetoothAdapter?.getRemoteDevice(watch.address)
        } catch (_: Exception) {
            null
        }

        if (device == null) {
            _syncEvent.value = WatchSyncEvent.Error("Watch device nahi mila. Dobara scan karein.")
            return
        }

        activeWatch = watch
        _syncEvent.value = WatchSyncEvent.Connecting(watch)

        try {
            activeGatt?.close()
            activeGatt = device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        } catch (_: SecurityException) {
            _syncEvent.value = WatchSyncEvent.Error("Bluetooth Connect permission zaroori hai.")
        }
    }

    @SuppressLint("MissingPermission")
    override fun disconnect() {
        stopScan()
        try {
            activeGatt?.disconnect()
            activeGatt?.close()
        } catch (_: Exception) {
        }
        activeGatt = null
        activeWatch = null
        _syncEvent.value = WatchSyncEvent.Idle
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                val watch = activeWatch ?: DiscoveredWatch("Samsung Watch", gatt.device.address, -55)
                _syncEvent.value = WatchSyncEvent.Connected(watch, lastKnownBattery)
                gatt.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                activeGatt?.close()
                activeGatt = null
                _syncEvent.value = WatchSyncEvent.Idle
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) return

            val batteryChar = gatt.getService(BATTERY_SERVICE_UUID)
                ?.getCharacteristic(BATTERY_LEVEL_UUID)
            if (batteryChar != null) {
                gatt.readCharacteristic(batteryChar)
            }

            val hrChar = gatt.getService(HEART_RATE_SERVICE_UUID)
                ?.getCharacteristic(HEART_RATE_MEASUREMENT_UUID)
            if (hrChar != null) {
                enableNotifications(gatt, hrChar)
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            if (status == BluetoothGatt.GATT_SUCCESS && characteristic.uuid == BATTERY_LEVEL_UUID) {
                val level = characteristic.value?.firstOrNull()?.toInt()?.and(0xFF) ?: return
                lastKnownBattery = level.coerceIn(0, 100)
                activeWatch?.let {
                    _syncEvent.value = WatchSyncEvent.Connected(it, lastKnownBattery)
                }
                _telemetryStream.tryEmit(WatchTelemetryPacket(batteryPercent = lastKnownBattery))
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
        ) {
            if (characteristic.uuid == HEART_RATE_MEASUREMENT_UUID) {
                val data = characteristic.value ?: return
                if (data.isEmpty()) return
                val flags = data[0].toInt()
                val isUint16 = (flags and 0x01) != 0
                val bpm = if (isUint16 && data.size >= 3) {
                    ((data[2].toInt() and 0xFF) shl 8) or (data[1].toInt() and 0xFF)
                } else if (data.size >= 2) {
                    data[1].toInt() and 0xFF
                } else {
                    return
                }
                if (bpm in 35..220) {
                    _telemetryStream.tryEmit(WatchTelemetryPacket(heartRateBpm = bpm))
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun enableNotifications(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
        gatt.setCharacteristicNotification(characteristic, true)
        val descriptor = characteristic.getDescriptor(CCCD_UUID) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
        } else {
            @Suppress("DEPRECATION")
            descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            @Suppress("DEPRECATION")
            gatt.writeDescriptor(descriptor)
        }
    }
}
