package com.willyshare.willykez.core

/** Coarse link state used by lightweight visual bridges. */
enum class LinkState {
    IDLE,
    RESOLVING,
    CONNECTED,
    TRANSFERRING,
}

/** How the active peer connection was established. */
enum class TransportKind(val label: String) {
    NONE("No link"),
    WIFI_DIRECT("Wi-Fi Direct"),
    WIFI_DIRECT_5GHZ("Wi-Fi 5 GHz"),
    BLE_BOOTSTRAP("BLE → Wi-Fi"),
    QR_FAST("QR Direct"),
    QR_LAN("QR Local"),
}

/** Direction of bytes for the current session. */
enum class TransferDirection {
    NONE,
    SEND,
    RECEIVE,
}

/** Detailed, single-source-of-truth phase of the connection & transfer session. */
enum class SessionPhase {
    IDLE,
    DISCOVERING,
    CONNECTING_P2P,
    HANDSHAKING,
    CONNECTED,
    PREPARING,
    TRANSFERRING,
    RECONNECTING,
    VERIFYING,
    PAUSED,
    COMPLETED,
    CANCELLED,
    FAILED,
}

/** Per-file lifecycle inside an active transfer session. */
enum class FileTransferStatus {
    QUEUED,
    RESUMING,
    TRANSFERRING,
    VERIFYING,
    VERIFIED,
    FAILED,
    CANCELLED,
}

/** Real-time per-file state emitted by both sender and receiver. */
data class FileProgressItem(
    val key: String,
    val name: String,
    val totalBytes: Long,
    val transferredBytes: Long = 0L,
    val resumedFromBytes: Long = 0L,
    val speedBytesPerSec: Double = 0.0,
    val isComplete: Boolean = false,
    val verified: Boolean = false,
    val status: FileTransferStatus = FileTransferStatus.QUEUED,
    val error: String? = null,
)

/** Aggregate progress & telemetry for a single session. */
data class TransferProgress(
    val sessionId: String = "",
    val files: List<FileProgressItem> = emptyList(),
    val overallBytes: Long = 0L,
    val overallTotal: Long = 0L,
    val overallSpeed: Double = 0.0,
    val peakSpeed: Double = 0.0,
    val speedSamples: List<Float> = emptyList(), // MB/s samples for live sparkline
    val isConnecting: Boolean = false,
    val isComplete: Boolean = false,
    val activeAttempt: Int = 1,
    val maxAttempts: Int = 3,
    val verifiedCount: Int = 0,
    val resumedFilesCount: Int = 0,
    val startedAtMs: Long = 0L,
    val finishedAtMs: Long = 0L,
    val error: String? = null,
) {
    val fraction: Float
        get() = if (overallTotal > 0L) (overallBytes.toFloat() / overallTotal).coerceIn(0f, 1f) else 0f

    val percent: Int
        get() = (fraction * 100f).toInt().coerceIn(0, 100)

    val completedFileCount: Int
        get() = files.count { it.isComplete }

    val elapsedSeconds: Long
        get() {
            if (startedAtMs <= 0L) return 0L
            val end = if (finishedAtMs > 0L) finishedAtMs else System.currentTimeMillis()
            return ((end - startedAtMs) / 1000L).coerceAtLeast(0L)
        }
}

/** Live connection diagnostics exposed to the UI for transparency and troubleshooting. */
data class ConnectionDiagnostics(
    val sessionId: String = "",
    val transport: TransportKind = TransportKind.NONE,
    val peerAddress: String = "",
    val activeStreams: Int = 0,
    val retryCount: Int = 0,
    val checksumEnabled: Boolean = true,
    val autoResumeEnabled: Boolean = true,
    val p2pGroupOwner: Boolean? = null,
    val lastEventMessage: String = "Ready",
    val lastUpdatedMs: Long = 0L,
)

/** Unified snapshot representing the entire active session at any instant. */
data class SessionSnapshot(
    val sessionId: String = "",
    val phase: SessionPhase = SessionPhase.IDLE,
    val direction: TransferDirection = TransferDirection.NONE,
    val transport: TransportKind = TransportKind.NONE,
    val peerName: String? = null,
    val peerIp: String? = null,
    val canRetry: Boolean = false,
    val statusMessage: String? = null,
    val progress: TransferProgress = TransferProgress(),
    val diagnostics: ConnectionDiagnostics = ConnectionDiagnostics(),
) {
    val isActiveTransfer: Boolean
        get() = phase == SessionPhase.PREPARING ||
            phase == SessionPhase.TRANSFERRING ||
            phase == SessionPhase.RECONNECTING ||
            phase == SessionPhase.VERIFYING

    val isTerminal: Boolean
        get() = phase == SessionPhase.COMPLETED ||
            phase == SessionPhase.CANCELLED ||
            phase == SessionPhase.FAILED

    val linkState: LinkState
        get() = when (phase) {
            SessionPhase.IDLE, SessionPhase.DISCOVERING -> LinkState.IDLE
            SessionPhase.CONNECTING_P2P, SessionPhase.HANDSHAKING -> LinkState.RESOLVING
            SessionPhase.CONNECTED, SessionPhase.PAUSED,
            SessionPhase.COMPLETED, SessionPhase.CANCELLED, SessionPhase.FAILED -> LinkState.CONNECTED
            SessionPhase.PREPARING, SessionPhase.TRANSFERRING,
            SessionPhase.RECONNECTING, SessionPhase.VERIFYING -> LinkState.TRANSFERRING
        }
}
