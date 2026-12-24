package com.willyshare.willykez.net

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattServer
import android.bluetooth.BluetoothGattServerCallback
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.BluetoothLeAdvertiser
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelUuid
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.nio.charset.StandardCharsets
import java.util.Collections
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class BleNearbyDevice(
    val bleAddress: String,
    val name: String,
    val wifiP2pAddress: String?,
    val lastSeenAtMs: Long,
    val rssi: Int,
    val readyToReceive: Boolean = true,
)

data class LocalBleInfo(
    val name: String,
    val wifiP2pAddress: String?,
    val readyToReceive: Boolean,
)

/**
 * Hardened BLE discovery/bootstrap layer with Android 13+ onCharacteristicRead support,
 * tracked GATT client cleanup on stop, and bounded restart retries.
 */
class BleNearbyManager(private val context: Context) {

    companion object {
        private val SERVICE_UUID: UUID = UUID.fromString("8e6f2f2e-3a11-4bde-9a3d-8f6a7b6e5b21")
        private val CHARACTERISTIC_UUID: UUID = UUID.fromString("8e6f2f2f-3a11-4bde-9a3d-8f6a7b6e5b21")
        private val PARCEL_SERVICE_UUID = ParcelUuid(SERVICE_UUID)

        private const val STALE_MS = 15_000L
        private const val PRUNE_INTERVAL_MS = 3_000L
        private const val READY_REFRESH_MS = 8_000L
        private const val MAX_GATT_ATTEMPTS_PER_SIGHTING = 2
        private const val GATT_OP_TIMEOUT_MS = 6_000L
        private const val MAX_RESTART_ATTEMPTS = 3
        private const val RESTART_BASE_DELAY_MS = 2_000L
    }

    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter
    private var advertiser: BluetoothLeAdvertiser? = null
    private var scanner: BluetoothLeScanner? = null
    private var gattServer: BluetoothGattServer? = null
    private var advertiseCallback: AdvertiseCallback? = null
    private var scanCallback: ScanCallback? = null

    private var scope: CoroutineScope? = null
    private var pruneJob: Job? = null

    private val _nearbyDevices = MutableStateFlow<List<BleNearbyDevice>>(emptyList())
    val nearbyDevices: StateFlow<List<BleNearbyDevice>> = _nearbyDevices.asStateFlow()

    private val _isActive = MutableStateFlow(false)
    val isActive: StateFlow<Boolean> = _isActive.asStateFlow()

    private val deviceMap = ConcurrentHashMap<String, BleNearbyDevice>()
    private val gattAttempts = ConcurrentHashMap<String, Int>()
    private val gattResolvedAt = ConcurrentHashMap<String, Long>()
    private val activeGatts: MutableSet<BluetoothGatt> =
        Collections.newSetFromMap(ConcurrentHashMap<BluetoothGatt, Boolean>())
    private var scanRetryCount = 0
    private var advertiseRetryCount = 0

    var localInfoProvider: () -> LocalBleInfo = { LocalBleInfo(Build.MODEL ?: "Device", null, true) }

    val isSupported: Boolean
        get() = adapter != null &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun hasScanPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) hasPermission(android.Manifest.permission.BLUETOOTH_SCAN) else true

    private fun hasAdvertisePermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) hasPermission(android.Manifest.permission.BLUETOOTH_ADVERTISE) else true

    private fun hasConnectPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) hasPermission(android.Manifest.permission.BLUETOOTH_CONNECT) else true

    @SuppressLint("MissingPermission")
    fun start() {
        if (_isActive.value) return
        val ad = adapter ?: return
        val enabled = try { ad.isEnabled } catch (_: SecurityException) { return }
        if (!enabled || !isSupported) return
        if (!hasScanPermission() || !hasAdvertisePermission() || !hasConnectPermission()) return

        val newScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        scope = newScope
        scanRetryCount = 0
        advertiseRetryCount = 0

        startGattServerAndAdvertising()
        startScanning()

        pruneJob = newScope.launch {
            while (true) {
                delay(PRUNE_INTERVAL_MS)
                val now = System.currentTimeMillis()
                var changed = false
                val removed = mutableListOf<String>()
                deviceMap.entries.removeAll { (addr, v) ->
                    val stale = now - v.lastSeenAtMs > STALE_MS
                    if (stale) {
                        changed = true
                        removed.add(addr)
                    }
                    stale
                }
                removed.forEach {
                    gattAttempts.remove(it)
                    gattResolvedAt.remove(it)
                }
                if (changed) _nearbyDevices.value = deviceMap.values.sortedByDescending { it.lastSeenAtMs }
            }
        }
        _isActive.value = true
    }

    @SuppressLint("MissingPermission")
    private fun startGattServerAndAdvertising() {
        if (!hasAdvertisePermission() || !hasConnectPermission()) return
        val mgr = bluetoothManager ?: return
        val ad = adapter ?: return

        val server = try {
            mgr.openGattServer(context, object : BluetoothGattServerCallback() {
                override fun onCharacteristicReadRequest(
                    device: BluetoothDevice,
                    requestId: Int,
                    offset: Int,
                    characteristic: BluetoothGattCharacteristic,
                ) {
                    if (characteristic.uuid != CHARACTERISTIC_UUID) return
                    val info = localInfoProvider()
                    val payload = encodePayload(info.name, info.wifiP2pAddress, info.readyToReceive)
                    val slice = if (offset < payload.size) payload.copyOfRange(offset, payload.size) else ByteArray(0)
                    runCatching {
                        gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, slice)
                    }
                }
            })
        } catch (_: SecurityException) {
            null
        } ?: return
        gattServer = server

        runCatching {
            val characteristic = BluetoothGattCharacteristic(
                CHARACTERISTIC_UUID,
                BluetoothGattCharacteristic.PROPERTY_READ,
                BluetoothGattCharacteristic.PERMISSION_READ,
            )
            val service = BluetoothGattService(SERVICE_UUID, BluetoothGattService.SERVICE_TYPE_PRIMARY)
            service.addCharacteristic(characteristic)
            server.addService(service)
        }

        val leAdvertiser = ad.bluetoothLeAdvertiser ?: return
        advertiser = leAdvertiser
        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
            .setConnectable(true)
            .build()
        val data = AdvertiseData.Builder()
            .setIncludeDeviceName(false)
            .addServiceUuid(PARCEL_SERVICE_UUID)
            .build()

        fun attemptAdvertise() {
            val cb = object : AdvertiseCallback() {
                override fun onStartFailure(errorCode: Int) {
                    if (advertiseRetryCount < MAX_RESTART_ATTEMPTS) {
                        advertiseRetryCount++
                        scope?.launch {
                            delay(RESTART_BASE_DELAY_MS * advertiseRetryCount)
                            attemptAdvertise()
                        }
                    }
                }
            }
            advertiseCallback = cb
            runCatching { leAdvertiser.startAdvertising(settings, data, cb) }
        }
        attemptAdvertise()
    }

    @SuppressLint("MissingPermission")
    private fun startScanning() {
        if (!hasScanPermission() || !hasConnectPermission()) return
        val ad = adapter ?: return
        val leScanner = ad.bluetoothLeScanner ?: return
        scanner = leScanner

        val filters = listOf(ScanFilter.Builder().setServiceUuid(PARCEL_SERVICE_UUID).build())
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()

        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) = onSighted(result)
            override fun onBatchScanResults(results: MutableList<ScanResult>) = results.forEach(::onSighted)
            override fun onScanFailed(errorCode: Int) {
                if (scanRetryCount < MAX_RESTART_ATTEMPTS) {
                    scanRetryCount++
                    scope?.launch {
                        delay(RESTART_BASE_DELAY_MS * scanRetryCount)
                        startScanning()
                    }
                }
            }
        }
        scanCallback = cb
        runCatching { leScanner.startScan(filters, settings, cb) }
    }

    @SuppressLint("MissingPermission")
    private fun onSighted(result: ScanResult) {
        val address = runCatching { result.device.address }.getOrNull() ?: return
        val existing = deviceMap[address]
        val now = System.currentTimeMillis()
        if (existing != null) {
            deviceMap[address] = existing.copy(lastSeenAtMs = now, rssi = result.rssi)
        }
        val attempts = gattAttempts.getOrDefault(address, 0)
        val lastResolved = gattResolvedAt.getOrDefault(address, 0L)
        if (existing?.wifiP2pAddress != null && attempts == 0 && now - lastResolved < READY_REFRESH_MS) {
            _nearbyDevices.value = deviceMap.values.sortedByDescending { it.lastSeenAtMs }
            return
        }
        if (attempts >= MAX_GATT_ATTEMPTS_PER_SIGHTING) return
        gattAttempts[address] = attempts + 1
        if (!hasConnectPermission()) return

        runCatching {
            var gattRef: BluetoothGatt? = null
            val timeoutJob = scope?.launch {
                delay(GATT_OP_TIMEOUT_MS)
                gattRef?.let { closeGatt(it) }
                gattAttempts[address] = 0
            }

            fun handleReadBytes(gatt: BluetoothGatt, status: Int, value: ByteArray?) {
                timeoutJob?.cancel()
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    decodePayload(value)?.let { decoded ->
                        deviceMap[address] = BleNearbyDevice(
                            bleAddress = address,
                            name = decoded.name,
                            wifiP2pAddress = decoded.wifiP2pAddress,
                            lastSeenAtMs = System.currentTimeMillis(),
                            rssi = result.rssi,
                            readyToReceive = decoded.readyToReceive,
                        )
                        gattAttempts[address] = 0
                        gattResolvedAt[address] = System.currentTimeMillis()
                        _nearbyDevices.value = deviceMap.values.sortedByDescending { it.lastSeenAtMs }
                    }
                }
                runCatching { gatt.disconnect() }
            }

            gattRef = result.device.connectGatt(context, false, object : BluetoothGattCallback() {
                override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                    if (newState == BluetoothProfile.STATE_CONNECTED) {
                        runCatching { gatt.discoverServices() }
                    } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                        timeoutJob?.cancel()
                        closeGatt(gatt)
                    }
                }

                override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                    val characteristic = gatt.getService(SERVICE_UUID)?.getCharacteristic(CHARACTERISTIC_UUID)
                    if (characteristic == null || status != BluetoothGatt.GATT_SUCCESS) {
                        timeoutJob?.cancel()
                        runCatching { gatt.disconnect() }
                        return
                    }
                    runCatching { gatt.readCharacteristic(characteristic) }
                }

                override fun onCharacteristicRead(
                    gatt: BluetoothGatt,
                    characteristic: BluetoothGattCharacteristic,
                    value: ByteArray,
                    status: Int,
                ) {
                    handleReadBytes(gatt, status, value)
                }

                @Suppress("DEPRECATION")
                override fun onCharacteristicRead(
                    gatt: BluetoothGatt,
                    characteristic: BluetoothGattCharacteristic,
                    status: Int,
                ) {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                        handleReadBytes(gatt, status, characteristic.value)
                    }
                }
            })
            gattRef?.let { activeGatts.add(it) }
        }
    }

    @SuppressLint("MissingPermission")
    private fun closeGatt(gatt: BluetoothGatt) {
        activeGatts.remove(gatt)
        runCatching { gatt.disconnect() }
        runCatching { gatt.close() }
    }

    private fun encodePayload(name: String, wifiMac: String?, ready: Boolean): ByteArray {
        val safeName = name.take(40).replace("\"", "'")
        val json = "{\"n\":\"$safeName\",\"m\":\"${wifiMac ?: ""}\",\"r\":${if (ready) 1 else 0}}"
        return json.toByteArray(StandardCharsets.UTF_8)
    }

    private fun decodePayload(bytes: ByteArray?): LocalBleInfo? {
        if (bytes == null || bytes.isEmpty()) return null
        return try {
            val json = String(bytes, StandardCharsets.UTF_8)
            val name = Regex("\"n\":\"(.*?)\"").find(json)?.groupValues?.get(1)?.takeIf { it.isNotBlank() } ?: return null
            val mac = Regex("\"m\":\"(.*?)\"").find(json)?.groupValues?.get(1)?.takeIf { it.isNotBlank() }
            val ready = Regex("\"r\":(\\d)").find(json)?.groupValues?.get(1) != "0"
            LocalBleInfo(name, mac, ready)
        } catch (_: Exception) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    fun stop() {
        pruneJob?.cancel()
        pruneJob = null
        scope?.cancel()
        scope = null
        activeGatts.toList().forEach { closeGatt(it) }
        activeGatts.clear()
        runCatching { scanCallback?.let { scanner?.stopScan(it) } }
        runCatching { advertiseCallback?.let { advertiser?.stopAdvertising(it) } }
        runCatching { gattServer?.close() }
        scanCallback = null
        advertiseCallback = null
        gattServer = null
        scanner = null
        advertiser = null
        deviceMap.clear()
        gattAttempts.clear()
        gattResolvedAt.clear()
        _nearbyDevices.value = emptyList()
        _isActive.value = false
    }
}
