package com.willyshare.willykez.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import android.net.wifi.p2p.WifiP2pDevice
import android.os.Environment
import android.os.PowerManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.willyshare.willykez.core.ConnectionDiagnostics
import com.willyshare.willykez.core.LinkState
import com.willyshare.willykez.core.SessionPhase
import com.willyshare.willykez.core.SessionSnapshot
import com.willyshare.willykez.core.TransferDirection
import com.willyshare.willykez.core.TransferProgress
import com.willyshare.willykez.core.TransportKind
import com.willyshare.willykez.core.FileTransferStatus
import com.willyshare.willykez.data.FileItemEntity
import com.willyshare.willykez.data.StoragePrefs
import com.willyshare.willykez.data.TransferEntity
import com.willyshare.willykez.data.TransferRepository
import com.willyshare.willykez.net.BleNearbyDevice
import com.willyshare.willykez.net.BleNearbyManager
import com.willyshare.willykez.net.FileReceiveServer
import com.willyshare.willykez.net.FileSenderClient
import com.willyshare.willykez.net.LocalBleInfo
import com.willyshare.willykez.net.LocalFileNode
import com.willyshare.willykez.net.LocalFileSystem
import com.willyshare.willykez.net.NetworkUtils
import com.willyshare.willykez.net.QrPairing
import com.willyshare.willykez.net.ReceiveTarget
import com.willyshare.willykez.net.SafFileWriter
import com.willyshare.willykez.net.SendableFile
import com.willyshare.willykez.net.StorageRoot
import com.willyshare.willykez.net.TRANSFER_PORT
import com.willyshare.willykez.net.TransferOptions
import com.willyshare.willykez.net.WifiDirectManager
import com.willyshare.willykez.net.performPinHandshake
import com.willyshare.willykez.net.protocol.SessionControlRegistry
import com.willyshare.willykez.service.SparkTransferService
import com.willyshare.willykez.util.NotificationHelper
import com.willyshare.willykez.util.RecentDevicesStore
import com.willyshare.willykez.util.TransferCancelBus
import com.willyshare.willykez.util.UpdateChecker
import com.willyshare.willykez.util.UpdateInfo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.nio.channels.SocketChannel
import java.util.UUID

enum class TargetSource { WIFI_DIRECT, QR_PAIR, NONE }

private const val HANDSHAKE_UI_TIMEOUT_MS = 30_000L
private const val CONNECT_WATCHDOG_MS = 16_000L

class PulseViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext get() = getApplication<Application>()
    private val repository = TransferRepository(application)
    private val storagePrefs = StoragePrefs(application)
    private val sessionRegistry = SessionControlRegistry()

    // ---- Preferences ----
    val receiveTreeUri: StateFlow<String?> = storagePrefs.receiveTreeUri
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val bleFastDiscoveryEnabled: StateFlow<Boolean> = storagePrefs.bleFastDiscoveryEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)
    val deviceAlias: StateFlow<String> = storagePrefs.deviceAlias
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")
    val autoResumeEnabled: StateFlow<Boolean> = storagePrefs.autoResumeEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)
    val verifyChecksumEnabled: StateFlow<Boolean> = storagePrefs.verifyChecksumEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)
    val highSpeedMode: StateFlow<Boolean> = storagePrefs.highSpeedDefaultEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    // ---- Networking layer ----
    val wifiDirect = WifiDirectManager(application)
    val thisDeviceName: StateFlow<String> = combine(deviceAlias, wifiDirect.thisDeviceName) { alias, hw ->
        alias.ifBlank { hw }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), android.os.Build.MODEL ?: "This device")

    private val defaultReceiveDir: File
        get() = File(Environment.getExternalStorageDirectory(), "Download/Sharing-Plus").apply { mkdirs() }

    private fun currentTransferOptions() = TransferOptions(
        verifyChecksum = verifyChecksumEnabled.value,
        allowResume = autoResumeEnabled.value,
    )

    private val fileSender = FileSenderClient(
        context = application,
        registry = sessionRegistry,
        onStreamCountChanged = { count -> updateDiagnostics { it.copy(activeStreams = count) } },
    )

    private val fileReceiver = FileReceiveServer(
        targetProvider = {
            val uri = receiveTreeUri.value?.let { Uri.parse(it) }
            if (uri != null && SafFileWriter.isAccessible(appContext, uri)) {
                ReceiveTarget.Tree(appContext, uri)
            } else {
                ReceiveTarget.Plain(defaultReceiveDir)
            }
        },
        optionsProvider = ::currentTransferOptions,
        registry = sessionRegistry,
        onSessionStarted = { sessionId, peerIp, isPullResponse ->
            _session.update { cur ->
                val dir = if (isPullResponse) TransferDirection.SEND else TransferDirection.RECEIVE
                cur.copy(
                    sessionId = sessionId,
                    phase = SessionPhase.TRANSFERRING,
                    direction = dir,
                    peerIp = peerIp.ifBlank { cur.peerIp },
                    transport = if (cur.transport == TransportKind.NONE) TransportKind.WIFI_DIRECT else cur.transport,
                    canRetry = false,
                    statusMessage = if (isPullResponse) "Sending queued files to peer…" else "Receiving files…",
                )
            }
            updateDiagnostics {
                it.copy(sessionId = sessionId, peerAddress = peerIp, lastEventMessage = "Peer session started")
            }
            acquireTransferWakeLock()
        },
        onPullRequested = ::handleIncomingPullRequest,
        onHandshakeRequested = { pin, peerName, isPullIntent, sessionId ->
            if (RecentDevicesStore.isTrustedByName(appContext, peerName)) {
                _session.update { it.copy(peerName = peerName, sessionId = sessionId) }
                true
            } else {
                requestLocalPinConfirm(pin, peerName, isPullIntent, sessionId)
            }
        },
        onStreamCountChanged = { count -> updateDiagnostics { it.copy(activeStreams = count) } },
    )

    val bleNearby = BleNearbyManager(application).apply {
        localInfoProvider = {
            LocalBleInfo(
                name = thisDeviceName.value,
                wifiP2pAddress = wifiDirect.thisDeviceAddress.value,
                readyToReceive = fileReceiver.isListening.value && !fileReceiver.senderConnected.value,
            )
        }
    }

    // ---- Unified session state ----
    private val _session = MutableStateFlow(SessionSnapshot())
    val session: StateFlow<SessionSnapshot> = _session.asStateFlow()

    val linkState: StateFlow<LinkState> = _session.map { it.linkState }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LinkState.IDLE)

    val nearbyBleDevices: StateFlow<List<BleNearbyDevice>> = bleNearby.nearbyDevices
    val discoveredDevices: StateFlow<List<WifiP2pDevice>> = wifiDirect.peers
    val isDiscovering: StateFlow<Boolean> = wifiDirect.isDiscovering
    val wifiDirectError: StateFlow<String?> = wifiDirect.lastError
    val isListening: StateFlow<Boolean> = fileReceiver.isListening
    val senderConnected: StateFlow<Boolean> = fileReceiver.senderConnected
    val hostHasPeer: StateFlow<Boolean> = wifiDirect.hostHasPeer
    val connectedPeerIp: StateFlow<String?> = fileReceiver.lastPeerIp
    val sendProgress: StateFlow<TransferProgress> = fileSender.progress
    val receiveProgress: StateFlow<TransferProgress> = fileReceiver.progress

    val targetIp = MutableStateFlow<String?>(null)
    val targetPort = MutableStateFlow(TRANSFER_PORT)
    val targetName = MutableStateFlow<String?>(null)
    val targetSource = MutableStateFlow(TargetSource.NONE)
    val currentSessionIsPull = MutableStateFlow(false)
    val canRetryCurrentSession = MutableStateFlow(false)
    val myQrPayload = MutableStateFlow<String?>(null)
    val fastConnectStatus = MutableStateFlow<String?>(null)
    val qrGroupState = MutableStateFlow<QrGroupState>(QrGroupState.Idle)
    val isFastConnectSupported: Boolean get() = wifiDirect.isFastConnectSupported
    val connectTimeoutMessage = MutableStateFlow<String?>(null)
    val renamedFileNotice = MutableStateFlow<String?>(null)

    sealed interface QrGroupState {
        data object Idle : QrGroupState
        data object Creating : QrGroupState
        data class Ready(val label: String, val is5Ghz: Boolean) : QrGroupState
        data class Fallback(val message: String) : QrGroupState
        data class Failed(
            val message: String,
            val needsWifi: Boolean = false,
            val needsPermission: Boolean = false,
        ) : QrGroupState
    }

    // ---- Persisted catalog & history ----
    val transfers: StateFlow<List<TransferEntity>> = repository.transfers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allFiles: StateFlow<List<FileItemEntity>> = repository.allFiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isLoadingFiles = MutableStateFlow(false)
    val isLoadingApps = MutableStateFlow(false)
    val selectedCategoryTab = MutableStateFlow("Photos")

    // ---- Folder browser ----
    val storageRoots: List<StorageRoot> by lazy { LocalFileSystem.storageRoots(appContext) }
    val browsePathStack = MutableStateFlow<List<String>>(emptyList())
    val browseEntries = MutableStateFlow<List<LocalFileNode>>(emptyList())
    val browseLoading = MutableStateFlow(false)
    val browseSelectedFiles = MutableStateFlow<Set<String>>(emptySet())
    val browseSelectedFolders = MutableStateFlow<Set<String>>(emptySet())
    val browseSelectionSummary = MutableStateFlow(0 to 0L)

    // ---- Shared-in files & cart summary ----
    val pendingSharedFiles = MutableStateFlow<List<SendableFile>>(emptyList())

    val hasPendingCart: StateFlow<Boolean> = combine(
        allFiles, browseSelectionSummary, pendingSharedFiles
    ) { files, browseSummary, shared ->
        files.any { it.isSelected } || browseSummary.first > 0 || shared.isNotEmpty()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    data class PendingCartSummary(
        val count: Int,
        val totalBytes: Long,
        val previewNames: List<String>,
        val previewSources: List<Pair<String?, String>>,
    )

    val pendingCartSummary: StateFlow<PendingCartSummary> = combine(
        allFiles, browseSelectionSummary, pendingSharedFiles
    ) { files, browseSummary, shared ->
        val selected = files.filter { it.isSelected }
        val count = selected.size + browseSummary.first + shared.size
        val bytes = selected.sumOf { it.sizeBytes } + browseSummary.second + shared.sumOf { it.sizeBytes }
        val previewNames = (selected.map { it.name } + shared.map { it.name }).take(6)
        val previewSources = (selected.map { it.displaySource() to it.category } + shared.map { null to "Documents" }).take(6)
        PendingCartSummary(count, bytes, previewNames, previewSources)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PendingCartSummary(0, 0, emptyList(), emptyList()))

    // ---- Recent / Trusted devices ----
    private val _recentDevices = MutableStateFlow(RecentDevicesStore.load(appContext))
    val recentDevices: StateFlow<List<RecentDevicesStore.RecentDevice>> = _recentDevices.asStateFlow()
    private var pendingConnectDevice: WifiP2pDevice? = null

    // ---- PIN Confirmation ----
    data class PendingPinConfirmation(
        val pin: String,
        val peerLabel: String,
        val isIncoming: Boolean,
        val isPullIntent: Boolean,
    )

    val pinConfirmation = MutableStateFlow<PendingPinConfirmation?>(null)
    private var pinDeferred: CompletableDeferred<Boolean>? = null
    private var activeHandshakeChannel: SocketChannel? = null

    // ---- Manual update checker ----
    val updateInfo = MutableStateFlow<UpdateInfo?>(null)
    val isCheckingUpdate = MutableStateFlow(false)
    val hasCheckedUpdate = MutableStateFlow(false)

    private var transferJob: Job? = null
    private var connectWatchdogJob: Job? = null
    private var pendingQrJoin = false
    private var hasLoadedDeviceFiles = false
    private var transferWakeLock: PowerManager.WakeLock? = null

    init {
        wifiDirect.onLinkLost = {
            if (_session.value.isActiveTransfer) {
                updateDiagnostics { it.copy(lastEventMessage = "Wi-Fi link dropped — retrying") }
                _session.update { it.copy(phase = SessionPhase.RECONNECTING, statusMessage = "Link dropped — waiting to resume…") }
            } else if (_session.value.phase == SessionPhase.CONNECTED || _session.value.phase == SessionPhase.CONNECTING_P2P) {
                targetIp.value = null
                targetSource.value = TargetSource.NONE
                _session.update {
                    it.copy(
                        phase = SessionPhase.IDLE,
                        transport = TransportKind.NONE,
                        statusMessage = "Peer disconnected",
                    )
                }
            }
        }
        wifiDirect.start()
        observeNetworking()
        startReceiving()
        prefetchDeviceFilesIfPermitted()
    }

    private fun observeNetworking() {
        viewModelScope.launch {
            wifiDirect.connectionInfo.collect { info ->
                if (info != null && info.groupFormed && !info.isGroupOwner && info.groupOwnerAddress != null) {
                    connectWatchdogJob?.cancel()
                    connectTimeoutMessage.value = null
                    val ip = info.groupOwnerAddress.hostAddress
                    targetIp.value = ip
                    targetPort.value = TRANSFER_PORT
                    targetSource.value = TargetSource.WIFI_DIRECT
                    val transport = if (highSpeedMode.value && isFastConnectSupported) TransportKind.WIFI_DIRECT_5GHZ else TransportKind.WIFI_DIRECT
                    _session.update {
                        it.copy(
                            phase = if (it.isActiveTransfer) it.phase else SessionPhase.CONNECTED,
                            peerIp = ip,
                            peerName = targetName.value ?: it.peerName ?: "Nearby device",
                            transport = transport,
                            statusMessage = "Connected over ${transport.label}",
                        )
                    }
                    updateDiagnostics {
                        it.copy(transport = transport, peerAddress = ip.orEmpty(), p2pGroupOwner = false, lastEventMessage = "P2P link ready")
                    }
                    NotificationHelper.notifyConnectionStatus(appContext, true, targetName.value)
                    pendingConnectDevice?.let { device ->
                        RecentDevicesStore.recordConnection(appContext, device.deviceName, device.deviceAddress)
                        _recentDevices.value = RecentDevicesStore.load(appContext)
                        pendingConnectDevice = null
                    }
                    if (!hasPendingCart.value && !pendingQrJoin && transferJob == null) {
                        startPullSession { }
                    }
                }
            }
        }
        viewModelScope.launch {
            wifiDirect.hostHasPeer.collect { hasPeer ->
                if (hasPeer) {
                    _session.update {
                        it.copy(
                            phase = if (it.isActiveTransfer) it.phase else SessionPhase.CONNECTED,
                            transport = if (highSpeedMode.value && isFastConnectSupported) TransportKind.WIFI_DIRECT_5GHZ else TransportKind.WIFI_DIRECT,
                            statusMessage = "Peer joined your group",
                        )
                    }
                    updateDiagnostics { it.copy(p2pGroupOwner = true, lastEventMessage = "Peer joined group") }
                    NotificationHelper.notifyConnectionStatus(appContext, true, "Nearby device")
                }
            }
        }
        viewModelScope.launch {
            bleFastDiscoveryEnabled.collect { enabled ->
                if (enabled) bleNearby.start() else bleNearby.stop()
            }
        }
        viewModelScope.launch {
            TransferCancelBus.cancelRequested.collect { cancelTransferSession() }
        }
        viewModelScope.launch {
            sendProgress.collect { progress -> syncProgressIntoSession(progress, isSending = true) }
        }
        viewModelScope.launch {
            receiveProgress.collect { progress -> syncProgressIntoSession(progress, isSending = false) }
        }
    }

    private fun syncProgressIntoSession(progress: TransferProgress, isSending: Boolean) {
        if (progress.sessionId.isBlank()) return
        val current = _session.value
        val matchesDirection = (isSending && current.direction == TransferDirection.SEND) ||
            (!isSending && current.direction == TransferDirection.RECEIVE) ||
            current.sessionId == progress.sessionId
        if (!matchesDirection && current.isActiveTransfer) return

        val phase = when {
            progress.isComplete && progress.error == null -> SessionPhase.COMPLETED
            progress.error == "Cancelled" -> SessionPhase.CANCELLED
            progress.error != null -> SessionPhase.FAILED
            progress.isConnecting -> SessionPhase.PREPARING
            progress.activeAttempt > 1 -> SessionPhase.RECONNECTING
            progress.files.any { it.status == FileTransferStatus.VERIFYING } -> SessionPhase.VERIFYING
            progress.files.isNotEmpty() || progress.overallTotal > 0L -> SessionPhase.TRANSFERRING
            else -> current.phase
        }

        _session.update {
            it.copy(
                sessionId = progress.sessionId,
                phase = phase,
                direction = if (isSending) TransferDirection.SEND else TransferDirection.RECEIVE,
                progress = progress,
                statusMessage = when (phase) {
                    SessionPhase.RECONNECTING -> "Reconnecting (${progress.activeAttempt}/${progress.maxAttempts})…"
                    SessionPhase.VERIFYING -> "Verifying integrity…"
                    SessionPhase.COMPLETED -> if (progress.verifiedCount > 0) "Verified ${progress.verifiedCount}/${progress.files.size} files" else "Transfer complete"
                    SessionPhase.CANCELLED -> "Transfer cancelled"
                    SessionPhase.FAILED -> progress.error ?: "Transfer interrupted"
                    else -> it.statusMessage
                },
            )
        }

        if (phase == SessionPhase.TRANSFERRING || phase == SessionPhase.RECONNECTING) {
            NotificationHelper.updateProgress(appContext, isSending = isSending, progress = progress)
        } else if (phase == SessionPhase.COMPLETED || phase == SessionPhase.CANCELLED || phase == SessionPhase.FAILED) {
            releaseTransferWakeLock()
            NotificationHelper.restoreIdleListening(appContext)
        }
    }

    private fun updateDiagnostics(transform: (ConnectionDiagnostics) -> ConnectionDiagnostics) {
        _session.update {
            it.copy(
                diagnostics = transform(it.diagnostics).copy(
                    checksumEnabled = verifyChecksumEnabled.value,
                    autoResumeEnabled = autoResumeEnabled.value,
                    lastUpdatedMs = System.currentTimeMillis(),
                )
            )
        }
    }

    // ---- Preferences actions ----
    fun receiveDestinationLabel(uriString: String?): String {
        val treeUri = uriString?.let { Uri.parse(it) }
        return if (treeUri != null && SafFileWriter.isAccessible(appContext, treeUri)) {
            SafFileWriter.displayName(appContext, treeUri)
        } else {
            "Download/Sharing-Plus (default)"
        }
    }

    fun setReceiveDestination(treeUri: Uri?) {
        viewModelScope.launch { storagePrefs.setReceiveTreeUri(treeUri?.toString()) }
    }

    fun setBleFastDiscoveryEnabled(enabled: Boolean) {
        viewModelScope.launch { storagePrefs.setBleFastDiscoveryEnabled(enabled) }
        if (enabled) bleNearby.start() else bleNearby.stop()
    }

    fun setDeviceAlias(alias: String) {
        viewModelScope.launch { storagePrefs.setDeviceAlias(alias) }
    }

    fun setAutoResumeEnabled(enabled: Boolean) {
        viewModelScope.launch { storagePrefs.setAutoResumeEnabled(enabled) }
    }

    fun setVerifyChecksumEnabled(enabled: Boolean) {
        viewModelScope.launch { storagePrefs.setVerifyChecksumEnabled(enabled) }
    }

    fun setHighSpeedMode(enabled: Boolean) {
        viewModelScope.launch { storagePrefs.setHighSpeedDefaultEnabled(enabled) }
        refreshMyQrPayload(preferHighSpeed = enabled)
    }

    fun refreshBle() {
        if (bleFastDiscoveryEnabled.value) bleNearby.start()
    }

    // ---- Discovery & connection ----
    fun startPeerDiscovery() {
        wifiDirect.refreshOwnDeviceInfo()
        wifiDirect.startDiscovery()
        if (_session.value.phase == SessionPhase.IDLE) {
            _session.update { it.copy(phase = SessionPhase.DISCOVERING, statusMessage = "Scanning for nearby devices…") }
        }
    }

    fun stopPeerDiscovery() {
        wifiDirect.stopDiscovery()
        if (_session.value.phase == SessionPhase.DISCOVERING) {
            _session.update { it.copy(phase = SessionPhase.IDLE, statusMessage = null) }
        }
    }

    fun connectToPeer(device: WifiP2pDevice, onStatus: (String) -> Unit) {
        targetName.value = device.deviceName
        pendingConnectDevice = device
        _session.update {
            it.copy(
                phase = SessionPhase.CONNECTING_P2P,
                peerName = device.deviceName,
                transport = TransportKind.WIFI_DIRECT,
                statusMessage = "Connecting to ${device.deviceName}…",
            )
        }
        wifiDirect.connect(device) { ok, msg ->
            onStatus(msg)
            if (ok) armConnectWatchdog()
            else _session.update { it.copy(phase = SessionPhase.FAILED, statusMessage = msg) }
        }
    }

    fun connectToBleDevice(device: BleNearbyDevice, onStatus: (String) -> Unit) {
        val address = device.wifiP2pAddress
        if (address == null) {
            onStatus("Still identifying ${device.name}…")
            return
        }
        targetName.value = device.name
        _session.update {
            it.copy(
                phase = SessionPhase.CONNECTING_P2P,
                peerName = device.name,
                transport = TransportKind.BLE_BOOTSTRAP,
                statusMessage = "Linking to ${device.name}…",
            )
        }
        wifiDirect.connectByAddress(address, device.name) { ok, msg ->
            onStatus(msg)
            if (ok) armConnectWatchdog()
            else _session.update { it.copy(phase = SessionPhase.FAILED, statusMessage = msg) }
        }
    }

    fun connectToRecentDevice(device: RecentDevicesStore.RecentDevice, onStatus: (String) -> Unit) {
        targetName.value = device.name
        _session.update {
            it.copy(
                phase = SessionPhase.CONNECTING_P2P,
                peerName = device.name,
                transport = TransportKind.WIFI_DIRECT,
                statusMessage = "Reconnecting to ${device.name}…",
            )
        }
        wifiDirect.connectByAddress(device.address, device.name) { ok, msg ->
            onStatus(msg)
            if (ok) armConnectWatchdog()
            else _session.update { it.copy(phase = SessionPhase.FAILED, statusMessage = msg) }
        }
    }

    private fun armConnectWatchdog() {
        connectWatchdogJob?.cancel()
        connectTimeoutMessage.value = null
        connectWatchdogJob = viewModelScope.launch {
            delay(CONNECT_WATCHDOG_MS)
            if (targetSource.value != TargetSource.WIFI_DIRECT && _session.value.phase == SessionPhase.CONNECTING_P2P) {
                wifiDirect.disconnect()
                pendingConnectDevice = null
                val msg = "Connection timed out. Move closer and retry."
                connectTimeoutMessage.value = msg
                _session.update { it.copy(phase = SessionPhase.FAILED, statusMessage = msg) }
            }
        }
    }

    fun prepareSendToConnectedPeer() {
        val ip = connectedPeerIp.value ?: return
        targetIp.value = ip
        targetPort.value = TRANSFER_PORT
        targetName.value = targetName.value ?: _session.value.peerName ?: "Connected device"
        targetSource.value = TargetSource.WIFI_DIRECT
        _session.update {
            it.copy(phase = SessionPhase.CONNECTED, peerIp = ip, statusMessage = "Ready to send back")
        }
    }

    fun resetConnection() {
        transferJob?.cancel()
        transferJob = null
        connectWatchdogJob?.cancel()
        connectTimeoutMessage.value = null
        sessionRegistry.cancelAll()
        wifiDirect.stopDiscovery()
        wifiDirect.disconnect()
        wifiDirect.stopGroup()
        targetIp.value = null
        targetName.value = null
        targetSource.value = TargetSource.NONE
        fastConnectStatus.value = null
        fileReceiver.clearLastPeer()
        releaseTransferWakeLock()
        NotificationHelper.restoreIdleListening(appContext)
        _session.value = SessionSnapshot()
    }

    fun dismissTerminalSession() {
        if (_session.value.isTerminal) {
            _session.update { it.copy(phase = SessionPhase.IDLE, statusMessage = null, direction = TransferDirection.NONE) }
        }
    }

    // ---- QR Pairing ----
    fun refreshMyQrPayload(preferHighSpeed: Boolean = highSpeedMode.value) {
        val ip = NetworkUtils.getLocalIpAddress()
        val suffix = UUID.randomUUID().toString().replace("-", "").take(4).uppercase()
        val networkName = "DIRECT-SP-$suffix"
        val passphrase = UUID.randomUUID().toString().replace("-", "").take(12)
        // Always show a valid same-Wi-Fi fallback code right away if we have a LAN IP
        if (ip != null && myQrPayload.value == null) {
            myQrPayload.value = QrPairing.buildPayload(thisDeviceName.value, ip, TRANSFER_PORT)
        }
        qrGroupState.value = QrGroupState.Creating
        fastConnectStatus.value = "Preparing direct link…"
        wifiDirect.createFastGroup(networkName, passphrase, preferHighSpeed = preferHighSpeed) { result ->
            val currentIp = NetworkUtils.getLocalIpAddress() ?: ip
            fastConnectStatus.value = result.message
            when {
                result.success && !result.networkName.isNullOrBlank() && !result.passphrase.isNullOrBlank() -> {
                    myQrPayload.value = QrPairing.buildFastConnectPayload(
                        thisDeviceName.value,
                        currentIp ?: "192.168.49.1",
                        TRANSFER_PORT,
                        result.networkName,
                        result.passphrase,
                    )
                    qrGroupState.value = QrGroupState.Ready(result.message, result.is5Ghz)
                }
                result.success && currentIp != null -> {
                    myQrPayload.value = QrPairing.buildPayload(thisDeviceName.value, currentIp, TRANSFER_PORT)
                    qrGroupState.value = QrGroupState.Fallback("Direct group ready — using local Wi-Fi code")
                }
                currentIp != null -> {
                    myQrPayload.value = QrPairing.buildPayload(thisDeviceName.value, currentIp, TRANSFER_PORT)
                    qrGroupState.value = QrGroupState.Fallback("${result.message} — using same-Wi-Fi fallback")
                }
                else -> {
                    myQrPayload.value = null
                    qrGroupState.value = QrGroupState.Failed(
                        message = result.message,
                        needsWifi = result.needsWifi,
                        needsPermission = result.needsPermission,
                    )
                }
            }
        }
    }

    fun applyScannedPayload(raw: String): Boolean {
        val parsed = QrPairing.parsePayload(raw) ?: return false
        targetName.value = parsed.deviceName
        targetIp.value = parsed.ip
        targetPort.value = parsed.port
        targetSource.value = TargetSource.QR_PAIR
        val transport = if (parsed.isFastConnect) TransportKind.QR_FAST else TransportKind.QR_LAN
        _session.update {
            it.copy(
                phase = SessionPhase.CONNECTING_P2P,
                peerName = parsed.deviceName,
                peerIp = parsed.ip,
                transport = transport,
                statusMessage = "Pairing with ${parsed.deviceName}…",
            )
        }
        if (parsed.isFastConnect && wifiDirect.isFastConnectSupported) {
            pendingQrJoin = true
            wifiDirect.joinFastGroup(parsed.fastConnectNetworkName!!, parsed.fastConnectPassphrase!!) { ok, message ->
                fastConnectStatus.value = message
                pendingQrJoin = false
                if (ok) armConnectWatchdog()
            }
        }
        return true
    }

    // ---- Handshake ----
    private suspend fun requestLocalPinConfirm(
        pin: String,
        peerLabel: String,
        isPullIntent: Boolean,
        sessionId: String,
    ): Boolean {
        val deferred = CompletableDeferred<Boolean>()
        pinDeferred = deferred
        _session.update {
            it.copy(
                sessionId = sessionId,
                phase = SessionPhase.HANDSHAKING,
                peerName = peerLabel,
                statusMessage = "Confirm code $pin with $peerLabel",
            )
        }
        pinConfirmation.value = PendingPinConfirmation(pin, peerLabel, isIncoming = true, isPullIntent = isPullIntent)
        val result = withTimeoutOrNull(HANDSHAKE_UI_TIMEOUT_MS) { deferred.await() } ?: false
        pinConfirmation.value = null
        pinDeferred = null
        if (!result && _session.value.phase == SessionPhase.HANDSHAKING) {
            _session.update { it.copy(phase = SessionPhase.IDLE, statusMessage = "Pairing declined") }
        }
        return result
    }

    private fun showWaitingForPeer(pin: String, peerLabel: String, isPullIntent: Boolean, sessionId: String) {
        _session.update {
            it.copy(
                sessionId = sessionId,
                phase = SessionPhase.HANDSHAKING,
                peerName = peerLabel,
                statusMessage = "Waiting for $peerLabel to confirm $pin…",
            )
        }
        pinConfirmation.value = PendingPinConfirmation(pin, peerLabel, isIncoming = false, isPullIntent = isPullIntent)
    }

    private fun clearPinPrompt() {
        pinConfirmation.value = null
        activeHandshakeChannel = null
    }

    fun respondToPinConfirmation(accept: Boolean) {
        pinDeferred?.complete(accept)
    }

    fun cancelPendingHandshake() {
        runCatching { activeHandshakeChannel?.close() }
        clearPinPrompt()
        _session.update { it.copy(phase = SessionPhase.CANCELLED, statusMessage = "Handshake cancelled") }
    }

    // ---- Transfers ----
    fun startReceiving() {
        SparkTransferService.start(appContext)
        fileReceiver.start { relPath, savedPath, size -> recordReceivedFile(relPath, savedPath, size) }
    }

    private fun handleIncomingPullRequest(
        sessionId: String,
        channel: SocketChannel,
        verifyChecksum: Boolean,
        allowResume: Boolean,
    ) {
        val (selected, fromBrowser, fromShareIntent) = runBlocking { resolveCurrentCart() }
        val sendables = selected.map { SendableFile(Uri.parse(it.uri), it.name, it.sizeBytes) } +
            fromBrowser + fromShareIntent
        if (sendables.isEmpty()) {
            runCatching { channel.close() }
            return
        }
        SparkTransferService.start(appContext)
        acquireTransferWakeLock()
        try {
            val ok = fileSender.pushOverAcceptedChannel(
                sessionId = sessionId,
                channel = channel,
                files = sendables,
                verifyChecksum = verifyChecksum,
                allowResume = allowResume,
            )
            if (ok) runBlocking { recordSentHistory(selected, fromBrowser, fromShareIntent) }
        } finally {
            releaseTransferWakeLock()
        }
    }

    fun startTransferSession(onComplete: (Boolean) -> Unit = {}) {
        val ip = targetIp.value ?: return onComplete(false)
        val sessionId = UUID.randomUUID().toString()
        currentSessionIsPull.value = false
        canRetryCurrentSession.value = true
        sessionRegistry.markActive(sessionId)
        SparkTransferService.start(appContext)
        acquireTransferWakeLock()

        _session.update {
            it.copy(
                sessionId = sessionId,
                phase = SessionPhase.PREPARING,
                direction = TransferDirection.SEND,
                peerIp = ip,
                canRetry = true,
                statusMessage = "Starting secure handshake…",
            )
        }

        transferJob?.cancel()
        transferJob = viewModelScope.launch {
            var success = false
            try {
                val (selected, fromBrowser, fromShareIntent) = resolveCurrentCart()
                val sendables = selected.map { SendableFile(Uri.parse(it.uri), it.name, it.sizeBytes) } +
                    fromBrowser + fromShareIntent
                if (sendables.isEmpty()) {
                    _session.update { it.copy(phase = SessionPhase.FAILED, statusMessage = "No files selected to send") }
                    return@launch
                }
                val handshakeOk = performPinHandshake(
                    hostIp = ip,
                    port = targetPort.value,
                    myDeviceName = thisDeviceName.value,
                    isPull = false,
                    sessionId = sessionId,
                    onChannelReady = { ch -> activeHandshakeChannel = ch },
                    onWaitingForPeer = { pin ->
                        showWaitingForPeer(pin, targetName.value ?: "device", isPullIntent = false, sessionId = sessionId)
                    },
                )
                clearPinPrompt()
                if (!handshakeOk) {
                    _session.update { it.copy(phase = SessionPhase.CANCELLED, statusMessage = "Pairing was declined or timed out") }
                    return@launch
                }
                success = withContext(Dispatchers.IO) {
                    fileSender.send(
                        sessionId = sessionId,
                        hostIp = ip,
                        port = targetPort.value,
                        files = sendables,
                        options = currentTransferOptions(),
                        onAttemptChanged = { attempt ->
                            updateDiagnostics { it.copy(sessionId = sessionId, retryCount = attempt - 1) }
                        },
                    )
                }
                if (success) recordSentHistory(selected, fromBrowser, fromShareIntent)
            } catch (_: kotlinx.coroutines.CancellationException) {
                sessionRegistry.cancel(sessionId)
            } catch (t: Throwable) {
                _session.update { it.copy(phase = SessionPhase.FAILED, statusMessage = t.message ?: "Transfer failed") }
            } finally {
                releaseTransferWakeLock()
                transferJob = null
                onComplete(success)
            }
        }
    }

    fun startPullSession(onComplete: (Boolean) -> Unit = {}) {
        val ip = targetIp.value ?: return onComplete(false)
        val sessionId = UUID.randomUUID().toString()
        currentSessionIsPull.value = true
        canRetryCurrentSession.value = true
        sessionRegistry.markActive(sessionId)
        SparkTransferService.start(appContext)
        acquireTransferWakeLock()

        _session.update {
            it.copy(
                sessionId = sessionId,
                phase = SessionPhase.PREPARING,
                direction = TransferDirection.RECEIVE,
                peerIp = ip,
                canRetry = true,
                statusMessage = "Connecting to receive…",
            )
        }

        transferJob?.cancel()
        transferJob = viewModelScope.launch {
            var success = false
            try {
                val handshakeOk = performPinHandshake(
                    hostIp = ip,
                    port = targetPort.value,
                    myDeviceName = thisDeviceName.value,
                    isPull = true,
                    sessionId = sessionId,
                    onChannelReady = { ch -> activeHandshakeChannel = ch },
                    onWaitingForPeer = { pin ->
                        showWaitingForPeer(pin, targetName.value ?: "device", isPullIntent = true, sessionId = sessionId)
                    },
                )
                clearPinPrompt()
                if (!handshakeOk) {
                    _session.update { it.copy(phase = SessionPhase.CANCELLED, statusMessage = "Pairing was declined or timed out") }
                    return@launch
                }
                success = withContext(Dispatchers.IO) {
                    fileReceiver.pullFrom(
                        sessionId = sessionId,
                        hostIp = ip,
                        port = targetPort.value,
                        options = currentTransferOptions(),
                        onAttemptChanged = { attempt ->
                            updateDiagnostics { it.copy(sessionId = sessionId, retryCount = attempt - 1) }
                        },
                        onFileReceived = { relPath, savedPath, size ->
                            recordReceivedFile(relPath, savedPath, size)
                        },
                    )
                }
            } catch (_: kotlinx.coroutines.CancellationException) {
                sessionRegistry.cancel(sessionId)
            } catch (t: Throwable) {
                _session.update { it.copy(phase = SessionPhase.FAILED, statusMessage = t.message ?: "Receive failed") }
            } finally {
                releaseTransferWakeLock()
                transferJob = null
                onComplete(success)
            }
        }
    }

    fun cancelTransferSession() {
        val activeId = _session.value.sessionId.takeIf { it.isNotBlank() }
        if (activeId != null) sessionRegistry.cancel(activeId) else sessionRegistry.cancelAll()
        transferJob?.cancel()
        transferJob = null
        fileReceiver.disconnectSession(activeId)
        clearPinPrompt()
        releaseTransferWakeLock()
        NotificationHelper.restoreIdleListening(appContext)
        _session.update { it.copy(phase = SessionPhase.CANCELLED, statusMessage = "Transfer cancelled") }
    }

    // ---- File catalog & browsing ----
    fun loadDeviceFiles(force: Boolean = false) {
        if (hasLoadedDeviceFiles && !force) return
        hasLoadedDeviceFiles = true
        viewModelScope.launch {
            isLoadingFiles.value = true
            repository.refreshFastMedia()
            isLoadingFiles.value = false
            isLoadingApps.value = true
            repository.refreshApps()
            isLoadingApps.value = false
        }
    }

    private fun prefetchDeviceFilesIfPermitted() {
        val granted = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            listOf(
                android.Manifest.permission.READ_MEDIA_IMAGES,
                android.Manifest.permission.READ_MEDIA_VIDEO,
                android.Manifest.permission.READ_MEDIA_AUDIO,
            ).any { ContextCompat.checkSelfPermission(appContext, it) == android.content.pm.PackageManager.PERMISSION_GRANTED }
        } else {
            ContextCompat.checkSelfPermission(appContext, android.Manifest.permission.READ_EXTERNAL_STORAGE) == android.content.pm.PackageManager.PERMISSION_GRANTED
        }
        if (granted) loadDeviceFiles()
    }

    fun toggleFileSelection(fileId: String, currentSelected: Boolean) {
        viewModelScope.launch { repository.toggleSelection(fileId, !currentSelected) }
    }

    fun setCategorySelection(category: String, selected: Boolean) {
        viewModelScope.launch { repository.setCategorySelection(category, selected) }
    }

    fun clearSelections() {
        viewModelScope.launch { repository.clearSelections() }
    }

    fun clearAllPendingCart() {
        viewModelScope.launch { repository.clearSelections() }
        clearBrowseSelection()
        pendingSharedFiles.value = emptyList()
    }

    fun setPendingSharedFiles(files: List<SendableFile>) {
        pendingSharedFiles.value = files
    }

    fun browseIntoRoot(root: StorageRoot) {
        browsePathStack.value = listOf(root.path)
        loadBrowseEntries(root.path)
    }

    fun browseInto(node: LocalFileNode) {
        if (!node.isDirectory) return
        browsePathStack.value = browsePathStack.value + node.path
        loadBrowseEntries(node.path)
    }

    fun browseUp(): Boolean {
        val stack = browsePathStack.value
        if (stack.isEmpty()) return false
        val next = stack.dropLast(1)
        browsePathStack.value = next
        if (next.isEmpty()) browseEntries.value = emptyList() else loadBrowseEntries(next.last())
        return true
    }

    fun browseJumpTo(depth: Int) {
        val stack = browsePathStack.value
        if (depth < 0 || depth >= stack.size) return
        val next = stack.take(depth + 1)
        browsePathStack.value = next
        loadBrowseEntries(next.last())
    }

    private fun loadBrowseEntries(path: String) {
        viewModelScope.launch {
            browseLoading.value = true
            browseEntries.value = withContext(Dispatchers.IO) { LocalFileSystem.listChildren(path) }
            browseLoading.value = false
        }
    }

    fun toggleBrowseFile(path: String) {
        val cur = browseSelectedFiles.value
        browseSelectedFiles.value = if (path in cur) cur - path else cur + path
        refreshBrowseSelectionSummary()
    }

    fun toggleBrowseFolder(path: String) {
        val cur = browseSelectedFolders.value
        browseSelectedFolders.value = if (path in cur) cur - path else cur + path
        refreshBrowseSelectionSummary()
    }

    fun setBrowseSelectionForCurrentFolder(selected: Boolean) {
        val entries = browseEntries.value
        if (selected) {
            browseSelectedFiles.value = browseSelectedFiles.value + entries.filter { !it.isDirectory }.map { it.path }
            browseSelectedFolders.value = browseSelectedFolders.value + entries.filter { it.isDirectory }.map { it.path }
        } else {
            val currentPaths = entries.map { it.path }.toSet()
            browseSelectedFiles.value = browseSelectedFiles.value - currentPaths
            browseSelectedFolders.value = browseSelectedFolders.value - currentPaths
        }
        refreshBrowseSelectionSummary()
    }

    fun clearBrowseSelection() {
        browseSelectedFiles.value = emptySet()
        browseSelectedFolders.value = emptySet()
        browseSelectionSummary.value = 0 to 0L
    }

    private fun refreshBrowseSelectionSummary() {
        val files = browseSelectedFiles.value
        val folders = browseSelectedFolders.value
        viewModelScope.launch {
            val summary = withContext(Dispatchers.IO) {
                var count = files.size
                var bytes = files.sumOf { File(it).length() }
                folders.forEach { folder ->
                    val (fc, fb) = LocalFileSystem.folderSummary(folder)
                    count += fc
                    bytes += fb
                }
                count to bytes
            }
            browseSelectionSummary.value = summary
        }
    }

    private suspend fun resolveBrowseSendables(): List<SendableFile> = withContext(Dispatchers.IO) {
        val fromFiles = browseSelectedFiles.value.map { path ->
            val f = File(path)
            SendableFile(Uri.fromFile(f), f.name, f.length())
        }
        val fromFolders = browseSelectedFolders.value.flatMap { folderPath ->
            val root = File(folderPath)
            LocalFileSystem.collectFilesRecursively(folderPath).map { f ->
                val rel = f.relativeTo(root).path.replace(File.separatorChar, '/')
                val relativePath = if (rel.isBlank()) root.name else "${root.name}/$rel"
                SendableFile(Uri.fromFile(f), f.name, f.length(), relativePath)
            }
        }
        fromFiles + fromFolders
    }

    private suspend fun resolveCurrentCart(): Triple<List<FileItemEntity>, List<SendableFile>, List<SendableFile>> =
        Triple(allFiles.value.filter { it.isSelected }, resolveBrowseSendables(), pendingSharedFiles.value)

    // ---- History & Trust ----
    private suspend fun recordSentHistory(
        selected: List<FileItemEntity>,
        fromBrowser: List<SendableFile>,
        fromShareIntent: List<SendableFile>,
    ) {
        val peer = targetName.value ?: _session.value.peerName ?: "Nearby device"
        selected.forEach { f ->
            repository.recordTransfer(
                TransferEntity(
                    id = UUID.randomUUID().toString(),
                    fileName = f.name,
                    category = mapPickerCategory(f.category),
                    sizeBytes = f.sizeBytes,
                    timestamp = System.currentTimeMillis(),
                    deviceName = peer,
                    isSend = true,
                    status = "COMPLETED",
                    sourceUri = f.uri,
                )
            )
        }
        (fromBrowser + fromShareIntent).forEach { f ->
            repository.recordTransfer(
                TransferEntity(
                    id = UUID.randomUUID().toString(),
                    fileName = f.name,
                    category = categoryForFile(f.name),
                    sizeBytes = f.sizeBytes,
                    timestamp = System.currentTimeMillis(),
                    deviceName = peer,
                    isSend = true,
                    status = "COMPLETED",
                    sourceUri = f.uri.toString(),
                )
            )
        }
        repository.clearSelections()
        clearBrowseSelection()
        pendingSharedFiles.value = emptyList()
    }

    private fun recordReceivedFile(originalRelPath: String, savedPath: String, size: Long) {
        val fileName = if (savedPath.startsWith("content://")) {
            Uri.parse(savedPath).lastPathSegment?.substringAfterLast('/') ?: "received_file"
        } else File(savedPath).name
        val originalName = originalRelPath.substringAfterLast('/')
        if (fileName != originalName) {
            renamedFileNotice.value = "Saved as \"$fileName\" (\"$originalName\" already existed)"
        }
        val peer = targetName.value ?: _session.value.peerName ?: "Nearby device"
        viewModelScope.launch {
            repository.recordTransfer(
                TransferEntity(
                    id = UUID.randomUUID().toString(),
                    fileName = fileName,
                    category = categoryForFile(fileName),
                    sizeBytes = size,
                    timestamp = System.currentTimeMillis(),
                    deviceName = peer,
                    isSend = false,
                    status = "COMPLETED",
                    savedPath = savedPath,
                )
            )
        }
        NotificationHelper.notifyFileReceived(appContext, fileName)
    }

    fun setDeviceTrusted(address: String, trusted: Boolean) {
        RecentDevicesStore.setTrusted(appContext, address, trusted)
        _recentDevices.value = RecentDevicesStore.load(appContext)
    }

    fun deleteTransfer(transfer: TransferEntity) {
        viewModelScope.launch { repository.deleteTransfer(transfer) }
    }

    fun clearAllHistory() {
        viewModelScope.launch { repository.clearHistory() }
    }

    fun checkForUpdate() {
        if (isCheckingUpdate.value) return
        viewModelScope.launch {
            isCheckingUpdate.value = true
            val currentVersion = runCatching {
                appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName ?: "0"
            }.getOrDefault("0")
            updateInfo.value = UpdateChecker.checkForUpdate(currentVersion)
            hasCheckedUpdate.value = true
            isCheckingUpdate.value = false
        }
    }

    // ---- WakeLock ----
    private fun acquireTransferWakeLock() {
        runCatching {
            if (transferWakeLock?.isHeld == true) return
            val pm = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            transferWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SharingPlus:activeTransfer")
            transferWakeLock?.acquire(15 * 60 * 1000L)
        }
    }

    private fun releaseTransferWakeLock() {
        runCatching { transferWakeLock?.let { if (it.isHeld) it.release() } }
    }

    private fun mapPickerCategory(category: String): String = when (category) {
        "Photos" -> "PHOTO"
        "Videos" -> "VIDEO"
        "Documents" -> "DOC"
        "Apps" -> "APP"
        "Audio" -> "AUDIO"
        else -> category.uppercase()
    }

    private fun categoryForFile(name: String): String = when {
        name.endsWith(".jpg", true) || name.endsWith(".png", true) || name.endsWith(".jpeg", true) || name.endsWith(".webp", true) -> "PHOTO"
        name.endsWith(".mp4", true) || name.endsWith(".mov", true) || name.endsWith(".mkv", true) -> "VIDEO"
        name.endsWith(".mp3", true) || name.endsWith(".m4a", true) || name.endsWith(".wav", true) || name.endsWith(".flac", true) -> "AUDIO"
        name.endsWith(".apk", true) -> "APP"
        name.endsWith(".zip", true) || name.endsWith(".rar", true) || name.endsWith(".7z", true) -> "ARCHIVE"
        else -> "DOC"
    }

    override fun onCleared() {
        super.onCleared()
        sessionRegistry.cancelAll()
        wifiDirect.stop()
        fileReceiver.stop()
        bleNearby.stop()
        releaseTransferWakeLock()
        SparkTransferService.stopIfIdle(appContext)
    }
}
