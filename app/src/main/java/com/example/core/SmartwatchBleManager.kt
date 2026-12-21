package com.example.core

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class DiscoveredSmartwatch(
    val address: String,
    val name: String,
    val rssi: Int,
    val brandHint: String
)

data class SmartwatchState(
    val isScanning: Boolean = false,
    val isConnecting: Boolean = false,
    val isConnected: Boolean = false,
    val connectedName: String? = null,
    val connectedAddress: String? = null,
    val liveHeartRateBpm: Int? = null,
    val batteryPercent: Int? = null,
    val statusMessage: String = "Ready to scan nearby smartwatches & BLE heart-rate bands.",
    val discoveredDevices: List<DiscoveredSmartwatch> = emptyList(),
    val bluetoothEnabled: Boolean = false
)

/**
 * Real Android BLE GATT client supporting standard Heart Rate Service (0x180D / 0x2A37)
 * and Battery Service (0x180F / 0x2A19) for Samsung Galaxy Watch, Wear OS, Garmin, Polar,
 * Fitbit, Amazfit/Xiaomi, WHOOP, and standard BLE fitness bands.
 */
class SmartwatchBleManager(
    context: Context,
    private val onHeartRateReading: (HeartRateReading) -> Unit
) {
    private val appCtx = context.applicationContext ?: context
    private val mainHandler = Handler(Looper.getMainLooper())
    private val btManager = appCtx.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val btAdapter: BluetoothAdapter? get() = btManager?.adapter
    private val scanner: BluetoothLeScanner? get() = btAdapter?.bluetoothLeScanner

    private var activeGatt: BluetoothGatt? = null
    private val seenMap = LinkedHashMap<String, DiscoveredSmartwatch>()
    private var scanCallback: ScanCallback? = null

    private val _state = MutableStateFlow(
        SmartwatchState(bluetoothEnabled = btAdapter?.isEnabled == true)
    )
    val state: StateFlow<SmartwatchState> = _state.asStateFlow()

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    fun hasPermissions(): Boolean {
        return requiredPermissions().all { perm ->
            ContextCompat.checkSelfPermission(appCtx, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        if (!hasPermissions()) {
            _state.value = _state.value.copy(
                statusMessage = "Bluetooth permission required to discover smartwatches."
            )
            return
        }
        val adapter = btAdapter
        if (adapter == null || !adapter.isEnabled) {
            _state.value = _state.value.copy(
                bluetoothEnabled = false,
                isScanning = false,
                statusMessage = "Turn on Bluetooth on your phone to scan for watches."
            )
            return
        }
        val leScanner = scanner
        if (leScanner == null) {
            _state.value = _state.value.copy(
                isScanning = false,
                statusMessage = "BLE scanner not available on this device."
            )
            return
        }

        stopScan()
        seenMap.clear()

        // Include already-paired Bluetooth watches first for instant UX
        runCatching {
            adapter.bondedDevices?.forEach { dev ->
                val n = dev.name.orEmpty()
                if (n.isNotBlank()) {
                    seenMap[dev.address] = DiscoveredSmartwatch(
                        address = dev.address,
                        name = n,
                        rssi = -55,
                        brandHint = inferBrand(n)
                    )
                }
            }
        }

        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                runCatching {
                    val dev = result.device ?: return
                    val rawName = dev.name?.takeIf { it.isNotBlank() }
                        ?: result.scanRecord?.deviceName?.takeIf { it.isNotBlank() }
                        ?: return
                    val entry = DiscoveredSmartwatch(
                        address = dev.address,
                        name = rawName,
                        rssi = result.rssi,
                        brandHint = inferBrand(rawName)
                    )
                    seenMap[dev.address] = entry
                    _state.value = _state.value.copy(
                        discoveredDevices = seenMap.values.sortedByDescending { it.rssi },
                        bluetoothEnabled = true
                    )
                }
            }

            override fun onScanFailed(errorCode: Int) {
                _state.value = _state.value.copy(
                    isScanning = false,
                    statusMessage = "BLE scan error ($errorCode). Check Bluetooth & try again."
                )
            }
        }

        scanCallback = cb
        runCatching {
            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build()
            leScanner.startScan(null, settings, cb)
            _state.value = _state.value.copy(
                isScanning = true,
                bluetoothEnabled = true,
                discoveredDevices = seenMap.values.toList(),
                statusMessage = "Scanning for Samsung, Wear OS, Garmin, Polar, Fitbit & BLE watches…"
            )
            mainHandler.postDelayed({
                if (_state.value.isScanning) stopScan()
            }, 12_000L)
        }.onFailure { err ->
            _state.value = _state.value.copy(
                isScanning = false,
                statusMessage = err.localizedMessage ?: "Could not start Bluetooth scan."
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        val cb = scanCallback
        scanCallback = null
        if (cb != null && hasPermissions()) {
            runCatching { scanner?.stopScan(cb) }
        }
        if (_state.value.isScanning) {
            val count = _state.value.discoveredDevices.size
            _state.value = _state.value.copy(
                isScanning = false,
                statusMessage = if (count > 0) {
                    "Found $count Bluetooth device${if (count == 1) "" else "s"}. Tap one to connect."
                } else {
                    "No smartwatches found nearby. Ensure Bluetooth HR broadcast is enabled."
                }
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun connect(deviceInfo: DiscoveredSmartwatch) {
        if (!hasPermissions()) {
            _state.value = _state.value.copy(statusMessage = "Bluetooth permission required.")
            return
        }
        stopScan()
        disconnect()

        val adapter = btAdapter ?: return
        val device: BluetoothDevice = runCatching { adapter.getRemoteDevice(deviceInfo.address) }.getOrNull()
            ?: run {
                _state.value = _state.value.copy(statusMessage = "Unable to resolve device address.")
                return
            }

        _state.value = _state.value.copy(
            isConnecting = true,
            connectedName = deviceInfo.name,
            connectedAddress = deviceInfo.address,
            statusMessage = "Connecting to ${deviceInfo.name}…"
        )

        val gattCallback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                    _state.value = _state.value.copy(
                        isConnecting = false,
                        isConnected = true,
                        statusMessage = "Connected to ${deviceInfo.name}. Discovering Heart Rate & Battery…"
                    )
                    runCatching { gatt.discoverServices() }
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    runCatching { gatt.close() }
                    if (activeGatt == gatt) activeGatt = null
                    _state.value = _state.value.copy(
                        isConnecting = false,
                        isConnected = false,
                        liveHeartRateBpm = null,
                        batteryPercent = null,
                        statusMessage = "Disconnected from ${deviceInfo.name}."
                    )
                }
            }

            override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    _state.value = _state.value.copy(statusMessage = "Could not discover GATT services.")
                    return
                }
                val hrChar = gatt.getService(HR_SERVICE_UUID)?.getCharacteristic(HR_MEASUREMENT_UUID)
                if (hrChar != null) {
                    runCatching {
                        gatt.setCharacteristicNotification(hrChar, true)
                        val desc = hrChar.getDescriptor(CLIENT_CONFIG_UUID)
                        if (desc != null) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                gatt.writeDescriptor(desc, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                            } else {
                                @Suppress("DEPRECATION")
                                desc.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                                @Suppress("DEPRECATION")
                                gatt.writeDescriptor(desc)
                            }
                        }
                    }
                    _state.value = _state.value.copy(
                        statusMessage = "Streaming live Heart Rate from ${deviceInfo.name}."
                    )
                } else {
                    _state.value = _state.value.copy(
                        statusMessage = "Connected to ${deviceInfo.name}. Standard HR Broadcast (0x180D) not active on watch."
                    )
                }

                // Also request battery level if exposed
                val batChar = gatt.getService(BATTERY_SERVICE_UUID)?.getCharacteristic(BATTERY_LEVEL_UUID)
                if (batChar != null) {
                    runCatching { gatt.readCharacteristic(batChar) }
                }
            }

            @Deprecated("Legacy callback for Android 8-12")
            override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
                @Suppress("DEPRECATION")
                handleCharacteristicUpdate(characteristic.uuid, characteristic.value, deviceInfo.name)
            }

            override fun onCharacteristicChanged(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                value: ByteArray
            ) {
                handleCharacteristicUpdate(characteristic.uuid, value, deviceInfo.name)
            }

            @Deprecated("Legacy callback for Android 8-12")
            override fun onCharacteristicRead(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                status: Int
            ) {
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    @Suppress("DEPRECATION")
                    handleCharacteristicUpdate(characteristic.uuid, characteristic.value, deviceInfo.name)
                }
            }

            override fun onCharacteristicRead(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                value: ByteArray,
                status: Int
            ) {
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    handleCharacteristicUpdate(characteristic.uuid, value, deviceInfo.name)
                }
            }
        }

        runCatching {
            activeGatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                device.connectGatt(appCtx, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
            } else {
                device.connectGatt(appCtx, false, gattCallback)
            }
        }.onFailure { err ->
            _state.value = _state.value.copy(
                isConnecting = false,
                statusMessage = err.localizedMessage ?: "Failed to connect."
            )
        }
    }

    private fun handleCharacteristicUpdate(uuid: UUID, bytes: ByteArray?, deviceName: String) {
        if (bytes == null || bytes.isEmpty()) return
        when (uuid) {
            HR_MEASUREMENT_UUID -> {
                val flags = bytes[0].toInt() and 0xFF
                val is16Bit = (flags and 0x01) != 0
                val bpm = if (is16Bit && bytes.size >= 3) {
                    ((bytes[2].toInt() and 0xFF) shl 8) or (bytes[1].toInt() and 0xFF)
                } else if (bytes.size >= 2) {
                    bytes[1].toInt() and 0xFF
                } else {
                    return
                }
                if (bpm in 25..245) {
                    _state.value = _state.value.copy(liveHeartRateBpm = bpm)
                    onHeartRateReading(HeartRateReading(bpm, deviceName, System.currentTimeMillis()))
                }
            }
            BATTERY_LEVEL_UUID -> {
                val level = (bytes[0].toInt() and 0xFF).coerceIn(0, 100)
                _state.value = _state.value.copy(batteryPercent = level)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        val gatt = activeGatt
        activeGatt = null
        if (gatt != null) {
            runCatching {
                gatt.disconnect()
                gatt.close()
            }
        }
        _state.value = _state.value.copy(
            isConnecting = false,
            isConnected = false,
            liveHeartRateBpm = null,
            batteryPercent = null,
            statusMessage = "Disconnected."
        )
    }

    fun release() {
        mainHandler.removeCallbacksAndMessages(null)
        stopScan()
        disconnect()
    }

    private fun inferBrand(name: String): String {
        val low = name.lowercase()
        return when {
            "galaxy" in low || "samsung" in low || "gear" in low -> "Samsung"
            "pixel" in low || "wear" in low -> "Wear OS"
            "garmin" in low || "forerunner" in low || "fenix" in low -> "Garmin"
            "polar" in low -> "Polar"
            "fitbit" in low || "charge" in low || "versa" in low -> "Fitbit"
            "amazfit" in low || "xiaomi" in low || "mi band" in low || "redmi" in low -> "Amazfit / Xiaomi"
            "huawei" in low || "gt " in low -> "Huawei"
            "whoop" in low -> "WHOOP"
            "apple" in low -> "Apple (Limited)"
            else -> "BLE Fitness"
        }
    }

    companion object {
        val HR_SERVICE_UUID: UUID = UUID.fromString("0000180d-0000-1000-8000-00805f9b34fb")
        val HR_MEASUREMENT_UUID: UUID = UUID.fromString("00002a37-0000-1000-8000-00805f9b34fb")
        val BATTERY_SERVICE_UUID: UUID = UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb")
        val BATTERY_LEVEL_UUID: UUID = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb")
        val CLIENT_CONFIG_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }
}
