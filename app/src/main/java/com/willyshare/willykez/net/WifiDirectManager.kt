package com.willyshare.willykez.net

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.WpsInfo
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pGroup
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Explicit Wi-Fi Direct lifecycle state for clean UI & session coordination. */
enum class P2pState {
    IDLE,
    DISCOVERING,
    CONNECTING,
    GROUP_OWNER_WAITING,
    GROUP_OWNER_LINKED,
    CONNECTED_CLIENT,
    ERROR,
}

/**
 * Hardened wrapper around Android's WifiP2pManager with explicit disconnect detection,
 * bounded BUSY retries, duplicate-start protection, and proper channel cleanup.
 */
class WifiDirectManager(private val context: Context) {

    private val manager: WifiP2pManager? =
        context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var channel: WifiP2pManager.Channel? = null
    private var receiver: BroadcastReceiver? = null
    private var started = false

    private val _state = MutableStateFlow(P2pState.IDLE)
    val state: StateFlow<P2pState> = _state.asStateFlow()

    private val _isWifiP2pEnabled = MutableStateFlow(false)
    val isWifiP2pEnabled: StateFlow<Boolean> = _isWifiP2pEnabled.asStateFlow()

    private val _peers = MutableStateFlow<List<WifiP2pDevice>>(emptyList())
    val peers: StateFlow<List<WifiP2pDevice>> = _peers.asStateFlow()

    private val _connectionInfo = MutableStateFlow<WifiP2pInfo?>(null)
    val connectionInfo: StateFlow<WifiP2pInfo?> = _connectionInfo.asStateFlow()

    private val _thisDeviceName = MutableStateFlow(Build.MODEL ?: "This device")
    val thisDeviceName: StateFlow<String> = _thisDeviceName.asStateFlow()

    private val _thisDeviceAddress = MutableStateFlow<String?>(null)
    val thisDeviceAddress: StateFlow<String?> = _thisDeviceAddress.asStateFlow()

    private val _isDiscovering = MutableStateFlow(false)
    val isDiscovering: StateFlow<Boolean> = _isDiscovering.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _groupInfo = MutableStateFlow<WifiP2pGroup?>(null)
    val groupInfo: StateFlow<WifiP2pGroup?> = _groupInfo.asStateFlow()

    private val _hostHasPeer = MutableStateFlow(false)
    val hostHasPeer: StateFlow<Boolean> = _hostHasPeer.asStateFlow()

    val isFastConnectSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
    val isSupported: Boolean get() = manager != null

    /** Called whenever an active P2P group transitions from formed to disconnected. */
    var onLinkLost: (() -> Unit)? = null

    private val macRegex = Regex("^([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}$")
    private val placeholderAddresses = setOf("02:00:00:00:00:00", "00:00:00:00:00:00", "ff:ff:ff:ff:ff:ff")

    fun isWellFormedDeviceAddress(address: String?): Boolean =
        !address.isNullOrBlank() && macRegex.matches(address) && address.lowercase() !in placeholderAddresses

    fun start() {
        if (started) return
        val mgr = manager ?: return
        started = true
        channel = mgr.initialize(context, context.mainLooper) {
            _lastError.value = "Wi-Fi Direct channel disconnected"
            _state.value = P2pState.ERROR
        }

        val filter = IntentFilter().apply {
            addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION)
        }

        val br = object : BroadcastReceiver() {
            @SuppressLint("MissingPermission")
            override fun onReceive(ctx: Context, intent: Intent) {
                when (intent.action) {
                    WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION -> {
                        val p2pState = intent.getIntExtra(WifiP2pManager.EXTRA_WIFI_STATE, -1)
                        _isWifiP2pEnabled.value = p2pState == WifiP2pManager.WIFI_P2P_STATE_ENABLED
                    }
                    WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> {
                        val ch = channel ?: return
                        try {
                            mgr.requestPeers(ch) { peerList ->
                                _peers.value = peerList.deviceList.toList()
                            }
                        } catch (_: SecurityException) {
                            _lastError.value = "Nearby devices permission required"
                        }
                    }
                    WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> {
                        val ch = channel ?: return
                        val wasConnected = _connectionInfo.value?.groupFormed == true
                        try {
                            mgr.requestConnectionInfo(ch) { info ->
                                _connectionInfo.value = info
                                if (info == null || !info.groupFormed) {
                                    _hostHasPeer.value = false
                                    if (!_isDiscovering.value) _state.value = P2pState.IDLE
                                    if (wasConnected) onLinkLost?.invoke()
                                } else if (!info.isGroupOwner) {
                                    _state.value = P2pState.CONNECTED_CLIENT
                                }
                            }
                            mgr.requestGroupInfo(ch) { group ->
                                _groupInfo.value = group
                                val hasPeer = group?.isGroupOwner == true && group.clientList.isNotEmpty()
                                _hostHasPeer.value = hasPeer
                                if (group?.isGroupOwner == true) {
                                    _state.value = if (hasPeer) P2pState.GROUP_OWNER_LINKED else P2pState.GROUP_OWNER_WAITING
                                }
                            }
                        } catch (_: SecurityException) {
                        }
                    }
                    WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION -> {
                        val device = IntentCompat.getParcelableExtra(
                            intent,
                            WifiP2pManager.EXTRA_WIFI_P2P_DEVICE,
                            WifiP2pDevice::class.java,
                        )
                        if (!device?.deviceName.isNullOrBlank()) {
                            _thisDeviceName.value = device!!.deviceName
                        }
                        if (!device?.deviceAddress.isNullOrBlank()) {
                            _thisDeviceAddress.value = device!!.deviceAddress
                        }
                    }
                }
            }
        }
        receiver = br
        ContextCompat.registerReceiver(context, br, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        refreshOwnDeviceInfo()
    }

    @SuppressLint("MissingPermission")
    fun refreshOwnDeviceInfo() {
        val mgr = manager ?: return
        val ch = channel ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        try {
            mgr.requestDeviceInfo(ch) { device ->
                if (!device?.deviceName.isNullOrBlank()) _thisDeviceName.value = device!!.deviceName
                if (!device?.deviceAddress.isNullOrBlank()) _thisDeviceAddress.value = device!!.deviceAddress
            }
        } catch (_: SecurityException) {
        }
    }

    private fun refreshGroupInfo() {
        val mgr = manager ?: return
        val ch = channel ?: return
        try {
            mgr.requestGroupInfo(ch) { group ->
                _groupInfo.value = group
                val hasPeer = group?.isGroupOwner == true && group.clientList.isNotEmpty()
                _hostHasPeer.value = hasPeer
                if (group?.isGroupOwner == true) {
                    _state.value = if (hasPeer) P2pState.GROUP_OWNER_LINKED else P2pState.GROUP_OWNER_WAITING
                }
            }
        } catch (_: SecurityException) {
        }
    }

    @SuppressLint("MissingPermission")
    fun startDiscovery() {
        val mgr = manager ?: return
        val ch = channel ?: return
        try {
            mgr.discoverPeers(ch, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    _isDiscovering.value = true
                    _lastError.value = null
                    if (_connectionInfo.value?.groupFormed != true) {
                        _state.value = P2pState.DISCOVERING
                    }
                }

                override fun onFailure(reason: Int) {
                    _isDiscovering.value = false
                    _lastError.value = "Discovery failed (code $reason)"
                    if (_connectionInfo.value?.groupFormed != true) {
                        _state.value = P2pState.ERROR
                    }
                }
            })
        } catch (_: SecurityException) {
            _lastError.value = "Nearby devices permission required"
            _state.value = P2pState.ERROR
        }
    }

    fun stopDiscovery() {
        val mgr = manager ?: return
        val ch = channel ?: return
        _isDiscovering.value = false
        try {
            mgr.stopPeerDiscovery(ch, null)
        } catch (_: Exception) {
        }
        if (_state.value == P2pState.DISCOVERING) _state.value = P2pState.IDLE
    }

    fun connect(device: WifiP2pDevice, onResult: (Boolean, String) -> Unit) {
        connectToAddress(device.deviceAddress, device.deviceName, onResult)
    }

    fun connectByAddress(address: String, displayName: String, onResult: (Boolean, String) -> Unit) {
        connectToAddress(address, displayName, onResult)
    }

    @SuppressLint("MissingPermission")
    private fun connectToAddress(
        address: String,
        displayName: String,
        onResult: (Boolean, String) -> Unit,
        attempt: Int = 1,
    ) {
        val mgr = manager ?: return onResult(false, "Wi-Fi Direct not supported")
        val ch = channel ?: return onResult(false, "Wi-Fi Direct not initialized")
        if (!isWellFormedDeviceAddress(address)) {
            onResult(false, "Still reading $displayName's Wi-Fi address — try again")
            return
        }
        _state.value = P2pState.CONNECTING
        val config = WifiP2pConfig().apply {
            deviceAddress = address
            wps.setup = WpsInfo.PBC
            groupOwnerIntent = 0
        }
        try {
            mgr.connect(ch, config, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    onResult(true, "Connecting to $displayName…")
                }

                override fun onFailure(reason: Int) {
                    if (reason == WifiP2pManager.BUSY && attempt < 3) {
                        mainHandler.postDelayed({
                            connectToAddress(address, displayName, onResult, attempt + 1)
                        }, 900L * attempt)
                    } else {
                        _state.value = P2pState.ERROR
                        val msg = "Connection failed (code $reason)"
                        _lastError.value = msg
                        onResult(false, msg)
                    }
                }
            })
        } catch (_: SecurityException) {
            _state.value = P2pState.ERROR
            onResult(false, "Missing permission to connect")
        }
    }

    /** Outcome of creating a Wi-Fi Direct group for QR pairing. */
    data class FastGroupResult(
        val success: Boolean,
        val message: String,
        val networkName: String? = null,
        val passphrase: String? = null,
        val is5Ghz: Boolean = false,
        val needsWifi: Boolean = false,
        val needsPermission: Boolean = false,
    )

    private fun isWifiEnabled(): Boolean {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? android.net.wifi.WifiManager
        return wm?.isWifiEnabled != false
    }

    private fun is5GhzSupported(): Boolean {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? android.net.wifi.WifiManager
        return wm?.is5GHzBandSupported == true
    }

    private fun describeP2pError(reason: Int): String = when (reason) {
        WifiP2pManager.P2P_UNSUPPORTED -> "Wi-Fi Direct isn't supported on this device"
        WifiP2pManager.BUSY -> "Wi-Fi Direct is busy — tap Retry in a moment"
        WifiP2pManager.NO_SERVICE_REQUESTS -> "No pending service requests"
        else -> "Couldn't start direct group (code $reason)"
    }

    @SuppressLint("MissingPermission")
    fun createFastGroup(
        networkName: String,
        passphrase: String,
        preferHighSpeed: Boolean,
        onResult: (FastGroupResult) -> Unit,
    ) {
        val mgr = manager ?: return onResult(
            FastGroupResult(false, "Wi-Fi Direct isn't supported on this device")
        )
        val ch = channel ?: return onResult(
            FastGroupResult(false, "Wi-Fi Direct isn't ready yet — tap Retry")
        )
        if (!isWifiEnabled()) {
            return onResult(
                FastGroupResult(false, "Turn on Wi-Fi to create a pairing group", needsWifi = true)
            )
        }
        _hostHasPeer.value = false

        var finished = false
        fun finish(result: FastGroupResult) {
            if (finished) return
            finished = true
            mainHandler.post { onResult(result) }
        }

        fun completeWithGroupInfo(
            fallbackName: String?,
            fallbackPass: String?,
            is5Ghz: Boolean,
            label: String,
        ) {
            _state.value = P2pState.GROUP_OWNER_WAITING
            try {
                mgr.requestGroupInfo(ch) { group ->
                    _groupInfo.value = group
                    val realName = group?.networkName?.takeIf { it.isNotBlank() } ?: fallbackName
                    val realPass = group?.passphrase?.takeIf { it.isNotBlank() } ?: fallbackPass
                    val actual5Ghz = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && group != null) {
                        group.frequency >= 5000 || is5Ghz
                    } else is5Ghz
                    finish(
                        FastGroupResult(
                            success = true,
                            message = label,
                            networkName = realName,
                            passphrase = realPass,
                            is5Ghz = actual5Ghz,
                        )
                    )
                }
            } catch (_: SecurityException) {
                finish(
                    FastGroupResult(
                        success = true,
                        message = label,
                        networkName = fallbackName,
                        passphrase = fallbackPass,
                        is5Ghz = is5Ghz,
                    )
                )
            }
        }

        fun tryPlainGroup(attempt: Int = 1) {
            try {
                mgr.createGroup(ch, object : WifiP2pManager.ActionListener {
                    override fun onSuccess() {
                        // Brief settle so requestGroupInfo reads the newly assigned SSID/passphrase
                        mainHandler.postDelayed({
                            completeWithGroupInfo(
                                fallbackName = null,
                                fallbackPass = null,
                                is5Ghz = false,
                                label = "Direct group ready",
                            )
                        }, 300L)
                    }

                    override fun onFailure(reason: Int) {
                        if ((reason == WifiP2pManager.BUSY || reason == WifiP2pManager.ERROR) && attempt < 2) {
                            mainHandler.postDelayed({ tryPlainGroup(attempt + 1) }, 750L)
                        } else {
                            finish(
                                FastGroupResult(
                                    success = false,
                                    message = describeP2pError(reason),
                                    needsWifi = !isWifiEnabled(),
                                )
                            )
                        }
                    }
                })
            } catch (_: SecurityException) {
                finish(FastGroupResult(false, "Allow Nearby devices permission to host a direct link", needsPermission = true))
            }
        }

        fun tryCustomConfig(band: Int, label: String, onFallback: () -> Unit, attempt: Int = 1) {
            if (!isFastConnectSupported) {
                onFallback()
                return
            }
            try {
                val config = WifiP2pConfig.Builder()
                    .setNetworkName(networkName)
                    .setPassphrase(passphrase)
                    .enablePersistentMode(false)
                    .setGroupOperatingBand(band)
                    .build()
                mgr.createGroup(ch, config, object : WifiP2pManager.ActionListener {
                    override fun onSuccess() {
                        mainHandler.postDelayed({
                            completeWithGroupInfo(
                                fallbackName = networkName,
                                fallbackPass = passphrase,
                                is5Ghz = band == WifiP2pConfig.GROUP_OWNER_BAND_5GHZ,
                                label = label,
                            )
                        }, 250L)
                    }

                    override fun onFailure(reason: Int) {
                        if (reason == WifiP2pManager.BUSY && attempt < 2) {
                            mainHandler.postDelayed({ tryCustomConfig(band, label, onFallback, attempt + 1) }, 650L)
                        } else {
                            onFallback()
                        }
                    }
                })
            } catch (_: SecurityException) {
                finish(FastGroupResult(false, "Allow Nearby devices permission to host a direct link", needsPermission = true))
            } catch (_: IllegalArgumentException) {
                onFallback()
            } catch (_: IllegalStateException) {
                onFallback()
            }
        }

        fun launchCreationLadder() {
            val use5Ghz = isFastConnectSupported && preferHighSpeed && is5GhzSupported()
            when {
                use5Ghz -> tryCustomConfig(
                    band = WifiP2pConfig.GROUP_OWNER_BAND_5GHZ,
                    label = "5 GHz direct group ready",
                    onFallback = {
                        tryCustomConfig(
                            band = WifiP2pConfig.GROUP_OWNER_BAND_AUTO,
                            label = "Direct group ready (2.4 GHz)",
                            onFallback = { tryPlainGroup() },
                        )
                    },
                )
                isFastConnectSupported -> tryCustomConfig(
                    band = WifiP2pConfig.GROUP_OWNER_BAND_AUTO,
                    label = "Direct group ready",
                    onFallback = { tryPlainGroup() },
                )
                else -> tryPlainGroup()
            }
        }

        fun teardownExistingAndCreate() {
            try {
                mgr.requestGroupInfo(ch) { existingGroup ->
                    if (existingGroup != null) {
                        mgr.removeGroup(ch, object : WifiP2pManager.ActionListener {
                            override fun onSuccess() {
                                mainHandler.postDelayed({ launchCreationLadder() }, 450L)
                            }
                            override fun onFailure(reason: Int) {
                                mainHandler.postDelayed({ launchCreationLadder() }, 450L)
                            }
                        })
                    } else {
                        launchCreationLadder()
                    }
                }
            } catch (_: SecurityException) {
                finish(FastGroupResult(false, "Allow Nearby devices permission to host a direct link", needsPermission = true))
            }
        }

        // Stop active peer discovery first — calling createGroup() while scanning reliably
        // triggers WifiP2pManager.ERROR (code 0) or BUSY (code 2) on Samsung/MediaTek chips.
        if (_isDiscovering.value) {
            _isDiscovering.value = false
            try {
                mgr.stopPeerDiscovery(ch, object : WifiP2pManager.ActionListener {
                    override fun onSuccess() {
                        mainHandler.postDelayed({ teardownExistingAndCreate() }, 250L)
                    }
                    override fun onFailure(reason: Int) {
                        mainHandler.postDelayed({ teardownExistingAndCreate() }, 250L)
                    }
                })
            } catch (_: SecurityException) {
                teardownExistingAndCreate()
            }
        } else {
            teardownExistingAndCreate()
        }
    }

    @SuppressLint("MissingPermission")
    fun joinFastGroup(networkName: String, passphrase: String, onResult: (Boolean, String) -> Unit) {
        val mgr = manager ?: return onResult(false, "Wi-Fi Direct isn't supported on this device")
        val ch = channel ?: return onResult(false, "Wi-Fi Direct isn't ready yet")
        if (!isFastConnectSupported) {
            return onResult(false, "High-speed mode requires Android 10+")
        }
        if (!isWifiEnabled()) {
            return onResult(false, "Turn on Wi-Fi to join this pairing code")
        }
        _state.value = P2pState.CONNECTING
        val config = WifiP2pConfig.Builder()
            .setNetworkName(networkName)
            .setPassphrase(passphrase)
            .build()

        fun proceedToJoin(attempt: Int = 1) {
            try {
                mgr.connect(ch, config, object : WifiP2pManager.ActionListener {
                    override fun onSuccess() {
                        onResult(true, "Joining direct link…")
                    }

                    override fun onFailure(reason: Int) {
                        if ((reason == WifiP2pManager.BUSY || reason == WifiP2pManager.ERROR) && attempt < 3) {
                            mainHandler.postDelayed({ proceedToJoin(attempt + 1) }, 750L * attempt)
                        } else {
                            _state.value = P2pState.ERROR
                            onResult(false, describeP2pError(reason))
                        }
                    }
                })
            } catch (_: SecurityException) {
                _state.value = P2pState.ERROR
                onResult(false, "Allow Nearby devices permission to connect")
            }
        }

        fun teardownAndJoin() {
            try {
                mgr.requestGroupInfo(ch) { existingGroup ->
                    if (existingGroup != null) {
                        mgr.removeGroup(ch, object : WifiP2pManager.ActionListener {
                            override fun onSuccess() {
                                mainHandler.postDelayed({ proceedToJoin() }, 450L)
                            }
                            override fun onFailure(reason: Int) {
                                mainHandler.postDelayed({ proceedToJoin() }, 450L)
                            }
                        })
                    } else {
                        proceedToJoin()
                    }
                }
            } catch (_: SecurityException) {
                onResult(false, "Allow Nearby devices permission to connect")
            }
        }

        if (_isDiscovering.value) {
            _isDiscovering.value = false
            try {
                mgr.stopPeerDiscovery(ch, object : WifiP2pManager.ActionListener {
                    override fun onSuccess() {
                        mainHandler.postDelayed({ teardownAndJoin() }, 250L)
                    }
                    override fun onFailure(reason: Int) {
                        mainHandler.postDelayed({ teardownAndJoin() }, 250L)
                    }
                })
            } catch (_: SecurityException) {
                teardownAndJoin()
            }
        } else {
            teardownAndJoin()
        }
    }

    fun disconnect() {
        val mgr = manager ?: return
        val ch = channel ?: return
        try {
            mgr.removeGroup(ch, null)
        } catch (_: Exception) {
        }
        _connectionInfo.value = null
        _groupInfo.value = null
        _hostHasPeer.value = false
        _state.value = P2pState.IDLE
    }

    fun stopGroup() {
        val mgr = manager ?: return
        val ch = channel ?: return
        try {
            mgr.removeGroup(ch, null)
        } catch (_: Exception) {
        }
        _groupInfo.value = null
        _hostHasPeer.value = false
        if (_connectionInfo.value?.groupFormed != true) {
            _state.value = P2pState.IDLE
        }
    }

    fun stop() {
        if (!started) return
        started = false
        mainHandler.removeCallbacksAndMessages(null)
        stopDiscovery()
        receiver?.let {
            runCatching { context.unregisterReceiver(it) }
        }
        receiver = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            runCatching { channel?.close() }
        }
        channel = null
        _state.value = P2pState.IDLE
    }
}