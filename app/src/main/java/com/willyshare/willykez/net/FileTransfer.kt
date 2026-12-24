package com.willyshare.willykez.net

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.willyshare.willykez.core.FileProgressItem
import com.willyshare.willykez.core.FileTransferStatus
import com.willyshare.willykez.core.TransferProgress
import com.willyshare.willykez.net.protocol.RelayProtocol
import com.willyshare.willykez.net.protocol.SessionControlRegistry
import com.willyshare.willykez.net.protocol.SpeedTracker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.nio.channels.SocketChannel
import java.nio.charset.StandardCharsets
import java.util.Collections
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.CRC32

const val TRANSFER_PORT = RelayProtocol.TRANSFER_PORT
const val PARALLEL_STREAMS = RelayProtocol.PARALLEL_STREAMS
private const val PROGRESS_THROTTLE_MS = 110L

data class SendableFile(
    val uri: Uri,
    val name: String,
    val sizeBytes: Long,
    /** "MyFolder/sub/file.txt" when picked from a folder; null for flat selection. */
    val relativePath: String? = null,
) {
    val wirePath: String get() = relativePath?.takeIf { it.isNotBlank() } ?: name
}

/** Where received files land: plain folder or a user-chosen SAF tree. */
sealed interface ReceiveTarget {
    data class Plain(val dir: File) : ReceiveTarget
    data class Tree(val context: Context, val treeUri: Uri) : ReceiveTarget
}

/** Transfer options configurable from Settings. */
data class TransferOptions(
    val verifyChecksum: Boolean = true,
    val allowResume: Boolean = true,
)

object NetworkUtils {
    fun getLocalIpAddress(): String? {
        return try {
            val interfaces = Collections.list(NetworkInterface.getNetworkInterfaces())
            for (intf in interfaces) {
                val name = intf.name.lowercase()
                if (!name.contains("wlan") && !name.contains("p2p") && !name.contains("ap")) continue
                for (addr in Collections.list(intf.inetAddresses)) {
                    if (!addr.isLoopbackAddress && addr.hostAddress?.contains(":") == false) {
                        return addr.hostAddress
                    }
                }
            }
            for (intf in interfaces) {
                for (addr in Collections.list(intf.inetAddresses)) {
                    if (!addr.isLoopbackAddress && addr.hostAddress?.contains(":") == false) {
                        return addr.hostAddress
                    }
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }
}

private fun openSocketChannelBounded(
    hostIp: String,
    port: Int,
    readTimeoutMs: Int = RelayProtocol.SOCKET_READ_TIMEOUT_MS,
): SocketChannel {
    var lastError: Throwable? = null
    repeat(RelayProtocol.MAX_CONNECT_ATTEMPTS) { attempt ->
        var channel: SocketChannel? = null
        try {
            channel = SocketChannel.open()
            val s = channel.socket()
            s.tcpNoDelay = true
            s.keepAlive = true
            s.sendBufferSize = RelayProtocol.SOCKET_BUFFER_BYTES
            s.receiveBufferSize = RelayProtocol.SOCKET_BUFFER_BYTES
            s.soTimeout = readTimeoutMs
            s.connect(InetSocketAddress(hostIp, port), RelayProtocol.CONNECT_TIMEOUT_MS)
            return channel
        } catch (t: Throwable) {
            runCatching { channel?.close() }
            lastError = t
            if (attempt < RelayProtocol.MAX_CONNECT_ATTEMPTS - 1) {
                try {
                    Thread.sleep(RelayProtocol.CONNECT_RETRY_BASE_MS * (attempt + 1))
                } catch (_: InterruptedException) {
                    throw t
                }
            }
        }
    }
    throw lastError ?: IOException("Could not connect to $hostIp:$port")
}

private fun sanitizeRelativePath(raw: String): String {
    val segments = raw.split('/', '\\')
        .map { it.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim() }
        .filter { it.isNotBlank() && it != "." && it != ".." }
    return if (segments.isEmpty()) "received_file" else segments.joinToString("/")
}

private fun uniquePlainFile(dir: File, relPath: String): File {
    val destination = File(dir, relPath)
    destination.parentFile?.mkdirs()
    if (!destination.exists()) return destination
    val name = destination.name
    val parent = destination.parentFile ?: dir
    val dot = name.lastIndexOf('.')
    val base = if (dot > 0) name.substring(0, dot) else name
    val ext = if (dot > 0) name.substring(dot) else ""
    var i = 1
    var candidate = File(parent, "$base ($i)$ext")
    while (candidate.exists()) {
        i++
        candidate = File(parent, "$base ($i)$ext")
    }
    return candidate
}

private fun tempPartFile(dir: File, sessionId: String, relPath: String): File {
    val safeKey = "${sessionId.take(12)}_${relPath}".replace(Regex("[^a-zA-Z0-9._-]"), "_")
    val partDir = File(dir, ".relay_part").apply { mkdirs() }
    return File(partDir, "$safeKey.part")
}

private fun computeFileCrcPrefix(file: File, byteCount: Long): Long {
    val crc = CRC32()
    val buf = ByteArray(64 * 1024)
    var remaining = byteCount
    FileInputStream(file).use { input ->
        while (remaining > 0L) {
            val toRead = minOf(buf.size.toLong(), remaining).toInt()
            val n = input.read(buf, 0, toRead)
            if (n <= 0) break
            crc.update(buf, 0, n)
            remaining -= n
        }
    }
    return crc.value
}

/**
 * Dialer side of the match-code confirmation handshake.
 * Sends peerName + 4-digit PIN + intent + sessionId and suspends until accepted/declined or cancelled.
 */
suspend fun performPinHandshake(
    hostIp: String,
    port: Int,
    myDeviceName: String,
    isPull: Boolean,
    sessionId: String = UUID.randomUUID().toString(),
    onChannelReady: (SocketChannel) -> Unit,
    onWaitingForPeer: suspend (pin: String) -> Unit,
): Boolean = withContext(Dispatchers.IO) {
    try {
        val channel = openSocketChannelBounded(hostIp, port, RelayProtocol.HANDSHAKE_TIMEOUT_MS)
        channel.use { ch ->
            onChannelReady(ch)
            val dout = DataOutputStream(BufferedOutputStream(ch.socket().getOutputStream(), 1024))
            val din = DataInputStream(ch.socket().getInputStream())
            val pin = (1000..9999).random().toString()
            dout.writeByte(RelayProtocol.MODE_HANDSHAKE.toInt())
            dout.writeUTF(myDeviceName.take(64))
            dout.writeUTF(pin)
            dout.writeUTF(if (isPull) "PULL" else "PUSH")
            dout.writeUTF(sessionId)
            dout.flush()
            onWaitingForPeer(pin)
            try {
                din.readByte().toInt() == 1
            } catch (_: Throwable) {
                false
            }
        }
    } catch (_: Throwable) {
        false
    }
}

private class SessionProgressAggregator {
    private val items = ConcurrentHashMap<String, FileProgressItem>()
    private val speedTracker = SpeedTracker()
    val flow = MutableStateFlow(TransferProgress())

    @Volatile private var expectedTotalFiles = 0
    @Volatile private var expectedTotalBytes = 0L
    @Volatile private var sessionId = ""
    @Volatile private var startedAtMs = 0L
    @Volatile private var activeAttempt = 1
    @Volatile private var lastEmitMs = 0L

    fun startSession(id: String, totalFiles: Int, totalBytes: Long = 0L, initialItems: List<FileProgressItem> = emptyList()) {
        sessionId = id
        expectedTotalFiles = totalFiles
        expectedTotalBytes = totalBytes
        startedAtMs = System.currentTimeMillis()
        activeAttempt = 1
        lastEmitMs = 0L
        items.clear()
        initialItems.forEach { items[it.key] = it }
        speedTracker.reset(0L)
        flow.value = TransferProgress(
            sessionId = id,
            files = initialItems,
            overallTotal = totalBytes,
            startedAtMs = startedAtMs,
            activeAttempt = 1,
            maxAttempts = RelayProtocol.MAX_SESSION_RETRIES,
        )
    }

    fun setExpectedTotals(totalFiles: Int, totalBytes: Long) {
        if (totalFiles > expectedTotalFiles) expectedTotalFiles = totalFiles
        if (totalBytes > expectedTotalBytes) expectedTotalBytes = totalBytes
    }

    fun setAttempt(attempt: Int) {
        activeAttempt = attempt
        emit(force = true)
    }

    fun setConnecting(connecting: Boolean) {
        flow.value = flow.value.copy(isConnecting = connecting)
    }

    fun updateItem(item: FileProgressItem, force: Boolean = false) {
        items[item.key] = item
        val now = System.currentTimeMillis()
        if (!force && now - lastEmitMs < PROGRESS_THROTTLE_MS) return
        lastEmitMs = now
        emit(force = force)
    }

    fun setError(message: String) {
        flow.value = flow.value.copy(
            error = message,
            isConnecting = false,
            finishedAtMs = System.currentTimeMillis(),
            overallSpeed = 0.0,
        )
    }

    fun markCompleted() {
        val snapshot = items.values.sortedBy { it.key }
        val total = maxOf(expectedTotalBytes, snapshot.sumOf { it.totalBytes })
        val transferred = snapshot.sumOf { it.transferredBytes }
        val spd = speedTracker.record(transferred, force = true)
        flow.value = flow.value.copy(
            sessionId = sessionId,
            files = snapshot,
            overallBytes = total,
            overallTotal = total,
            overallSpeed = 0.0,
            peakSpeed = spd.peakBytesPerSec,
            speedSamples = spd.samplesMbPerSec,
            isConnecting = false,
            isComplete = true,
            activeAttempt = activeAttempt,
            verifiedCount = snapshot.count { it.verified },
            resumedFilesCount = snapshot.count { it.resumedFromBytes > 0L },
            finishedAtMs = System.currentTimeMillis(),
            error = null,
        )
    }

    fun emit(force: Boolean = false) {
        val snapshot = items.values.sortedBy { it.key }
        val totalBytes = maxOf(expectedTotalBytes, snapshot.sumOf { it.totalBytes })
        val transferredBytes = snapshot.sumOf { it.transferredBytes.coerceAtMost(it.totalBytes) }
        val spd = speedTracker.record(transferredBytes, force = force)
        val allDone = expectedTotalFiles > 0 && snapshot.size >= expectedTotalFiles && snapshot.all { it.isComplete }
        flow.value = flow.value.copy(
            sessionId = sessionId,
            files = snapshot,
            overallBytes = transferredBytes,
            overallTotal = totalBytes,
            overallSpeed = if (allDone) 0.0 else spd.currentBytesPerSec,
            peakSpeed = spd.peakBytesPerSec,
            speedSamples = spd.samplesMbPerSec,
            isComplete = allDone && flow.value.error == null,
            activeAttempt = activeAttempt,
            maxAttempts = RelayProtocol.MAX_SESSION_RETRIES,
            verifiedCount = snapshot.count { it.verified },
            resumedFilesCount = snapshot.count { it.resumedFromBytes > 0L },
            finishedAtMs = if (allDone) System.currentTimeMillis() else 0L,
        )
    }
}

/**
 * Hardened server handling both Relay v2 (resumable, CRC32-verified, ACKed) and legacy v1 streams.
 * All accepted channels are registered inside [registry] so cancellation stops every socket cleanly.
 */
class FileReceiveServer(
    private val targetProvider: () -> ReceiveTarget,
    private val optionsProvider: () -> TransferOptions = { TransferOptions() },
    private val registry: SessionControlRegistry = SessionControlRegistry(),
    private val onSessionStarted: (sessionId: String, peerIp: String, isPullResponse: Boolean) -> Unit = { _, _, _ -> },
    private val onPullRequested: (sessionId: String, channel: SocketChannel, verifyChecksum: Boolean, allowResume: Boolean) -> Unit = { _, _, _, _ -> },
    private val onHandshakeRequested: suspend (pin: String, peerName: String, isPullIntent: Boolean, sessionId: String) -> Boolean = { _, _, _, _ -> false },
    private val onStreamCountChanged: (Int) -> Unit = {},
) {
    private val aggregator = SessionProgressAggregator()
    val progress: StateFlow<TransferProgress> = aggregator.flow.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _senderConnected = MutableStateFlow(false)
    val senderConnected: StateFlow<Boolean> = _senderConnected.asStateFlow()

    private val _lastPeerIp = MutableStateFlow<String?>(null)
    val lastPeerIp: StateFlow<String?> = _lastPeerIp.asStateFlow()

    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

    @Volatile private var serverChannel: ServerSocketChannelHolder? = null
    @Volatile private var running = false
    private val pool = Executors.newCachedThreadPool()
    private val activeStreams = AtomicInteger(0)

    // Simple wrapper to keep close clean across restarts
    private class ServerSocketChannelHolder(val channel: java.nio.channels.ServerSocketChannel)

    fun disconnectSession(sessionId: String? = null) {
        val id = sessionId ?: _activeSessionId.value
        if (id != null) {
            registry.cancel(id)
        } else {
            registry.cancelAll()
        }
    }

    fun start(onFileReceived: (String, String, Long) -> Unit) {
        if (running) return
        running = true
        (targetProvider() as? ReceiveTarget.Plain)?.dir?.mkdirs()
        Thread {
            try {
                val server = java.nio.channels.ServerSocketChannel.open()
                server.socket().reuseAddress = true
                server.socket().bind(InetSocketAddress(TRANSFER_PORT))
                serverChannel = ServerSocketChannelHolder(server)
                _isListening.value = true

                while (running) {
                    val client = try {
                        server.accept()
                    } catch (e: Exception) {
                        if (running) aggregator.setError(e.message ?: "Listener stopped")
                        break
                    }
                    val socket = client.socket()
                    socket.tcpNoDelay = true
                    socket.keepAlive = true
                    socket.receiveBufferSize = RelayProtocol.SOCKET_BUFFER_BYTES
                    socket.soTimeout = RelayProtocol.SOCKET_READ_TIMEOUT_MS
                    val peerIp = socket.inetAddress?.hostAddress ?: ""
                    if (peerIp.isNotBlank()) _lastPeerIp.value = peerIp

                    val streamCount = activeStreams.incrementAndGet()
                    _senderConnected.value = true
                    onStreamCountChanged(streamCount)

                    pool.execute {
                        var streamSessionId = ""
                        try {
                            client.use { ch ->
                                val din = DataInputStream(BufferedInputStream(ch.socket().getInputStream(), 64 * 1024))
                                when (din.readByte()) {
                                    RelayProtocol.MODE_HANDSHAKE -> handleHandshake(ch, din)
                                    RelayProtocol.MODE_PULL_V2 -> {
                                        streamSessionId = din.readUTF()
                                        val verifyChecksum = din.readByte().toInt() == 1
                                        val allowResume = din.readByte().toInt() == 1
                                        registry.markActive(streamSessionId)
                                        registry.register(streamSessionId, ch)
                                        _activeSessionId.value = streamSessionId
                                        onSessionStarted(streamSessionId, peerIp, true)
                                        onPullRequested(streamSessionId, ch, verifyChecksum, allowResume)
                                    }
                                    RelayProtocol.MODE_PULL_LEGACY -> {
                                        streamSessionId = UUID.randomUUID().toString()
                                        registry.markActive(streamSessionId)
                                        registry.register(streamSessionId, ch)
                                        onSessionStarted(streamSessionId, peerIp, true)
                                        onPullRequested(streamSessionId, ch, false, false)
                                    }
                                    RelayProtocol.MODE_PUSH_V2 -> {
                                        streamSessionId = din.readUTF()
                                        if (_activeSessionId.value != streamSessionId) {
                                            _activeSessionId.value = streamSessionId
                                            registry.markActive(streamSessionId)
                                            onSessionStarted(streamSessionId, peerIp, false)
                                        }
                                        registry.register(streamSessionId, ch)
                                        receiveV2(ch, din, streamSessionId, onFileReceived)
                                    }
                                    else -> {
                                        streamSessionId = UUID.randomUUID().toString()
                                        _activeSessionId.value = streamSessionId
                                        registry.markActive(streamSessionId)
                                        registry.register(streamSessionId, ch)
                                        onSessionStarted(streamSessionId, peerIp, false)
                                        receiveLegacy(ch, din, streamSessionId, onFileReceived)
                                    }
                                }
                            }
                        } catch (t: Throwable) {
                            if (streamSessionId.isNotBlank() && registry.isCancelled(streamSessionId)) {
                                aggregator.setError("Cancelled")
                            } else if (streamSessionId.isNotBlank()) {
                                aggregator.setError(t.message ?: "Connection interrupted")
                            }
                        } finally {
                            if (streamSessionId.isNotBlank()) registry.unregister(streamSessionId, client)
                            val remaining = activeStreams.decrementAndGet().coerceAtLeast(0)
                            onStreamCountChanged(remaining)
                            if (remaining == 0) _senderConnected.value = false
                        }
                    }
                }
            } catch (e: Exception) {
                aggregator.setError(e.message ?: "Failed to start receive listener")
            } finally {
                _isListening.value = false
            }
        }.apply { isDaemon = true; name = "RelayReceiveServer" }.start()
    }

    private fun handleHandshake(channel: SocketChannel, din: DataInputStream) {
        val peerName = din.readUTF()
        val pin = din.readUTF()
        val isPullIntent = din.readUTF() == "PULL"
        val sessionId = runCatching { din.readUTF() }.getOrDefault(UUID.randomUUID().toString())
        val confirmed = try {
            kotlinx.coroutines.runBlocking { onHandshakeRequested(pin, peerName, isPullIntent, sessionId) }
        } catch (_: Throwable) {
            false
        }
        runCatching {
            val dout = DataOutputStream(channel.socket().getOutputStream())
            dout.writeByte(if (confirmed) 1 else 0)
            dout.flush()
        }
    }

    suspend fun pullFrom(
        sessionId: String,
        hostIp: String,
        port: Int,
        options: TransferOptions = optionsProvider(),
        onAttemptChanged: (Int) -> Unit = {},
        onFileReceived: (String, String, Long) -> Unit,
    ): Boolean = withContext(Dispatchers.IO) {
        _activeSessionId.value = sessionId
        registry.markActive(sessionId)
        aggregator.startSession(sessionId, totalFiles = 0)
        aggregator.setConnecting(true)
        _senderConnected.value = true

        var lastError: Throwable? = null
        try {
            for (attempt in 1..RelayProtocol.MAX_SESSION_RETRIES) {
                currentCoroutineContext().ensureActive()
                if (registry.isCancelled(sessionId)) {
                    aggregator.setError("Cancelled")
                    return@withContext false
                }
                aggregator.setAttempt(attempt)
                onAttemptChanged(attempt)
                try {
                    openSocketChannelBounded(hostIp, port).use { channel ->
                        registry.register(sessionId, channel)
                        try {
                            aggregator.setConnecting(false)
                            val dout = DataOutputStream(BufferedOutputStream(channel.socket().getOutputStream(), 16 * 1024))
                            dout.writeByte(RelayProtocol.MODE_PULL_V2.toInt())
                            dout.writeUTF(sessionId)
                            dout.writeByte(if (options.verifyChecksum) 1 else 0)
                            dout.writeByte(if (options.allowResume) 1 else 0)
                            dout.flush()

                            val din = DataInputStream(BufferedInputStream(channel.socket().getInputStream(), 64 * 1024))
                            val incomingSession = din.readUTF()
                            receiveV2(channel, din, incomingSession.ifBlank { sessionId }, onFileReceived)
                        } finally {
                            registry.unregister(sessionId, channel)
                        }
                    }
                    aggregator.markCompleted()
                    return@withContext true
                } catch (c: CancellationException) {
                    aggregator.setError("Cancelled")
                    return@withContext false
                } catch (t: Throwable) {
                    lastError = t
                    if (registry.isCancelled(sessionId)) {
                        aggregator.setError("Cancelled")
                        return@withContext false
                    }
                    if (attempt < RelayProtocol.MAX_SESSION_RETRIES) {
                        delay(RelayProtocol.CONNECT_RETRY_BASE_MS * attempt * 2)
                    }
                }
            }
            aggregator.setError(lastError?.message ?: "Pull failed")
            false
        } finally {
            _senderConnected.value = false
        }
    }

    private fun receiveV2(
        channel: SocketChannel,
        din: DataInputStream,
        sessionId: String,
        onFileReceived: (String, String, Long) -> Unit,
    ) {
        val totalFiles = din.readInt()
        val totalBytes = din.readLong()
        val streamFileCount = din.readInt()
        val verifyChecksum = din.readByte().toInt() == 1
        val allowResume = din.readByte().toInt() == 1

        if (aggregator.flow.value.sessionId != sessionId) {
            aggregator.startSession(sessionId, totalFiles, totalBytes)
        } else {
            aggregator.setExpectedTotals(totalFiles, totalBytes)
        }
        val dout = DataOutputStream(BufferedOutputStream(channel.socket().getOutputStream(), 4096))
        val target = targetProvider()

        repeat(streamFileCount) {
            if (registry.isCancelled(sessionId)) throw IOException("Cancelled")
            val relPath = sanitizeRelativePath(din.readUTF())
            val size = din.readLong().coerceAtLeast(0L)
            val key = relPath

            // Resume negotiation (supported on plain filesystem targets)
            val partFile = if (allowResume && target is ReceiveTarget.Plain) {
                tempPartFile(target.dir, sessionId, relPath)
            } else null

            val existingBytes = if (partFile != null && partFile.exists() && partFile.length() in 1L..size) {
                partFile.length()
            } else 0L

            val resumeStatus = when {
                existingBytes == size && size > 0L -> RelayProtocol.RESUME_ALREADY_DONE
                existingBytes > 0L -> RelayProtocol.RESUME_FROM_OFFSET
                else -> RelayProtocol.RESUME_FRESH
            }

            dout.writeByte(resumeStatus.toInt())
            dout.writeLong(existingBytes)
            dout.flush()

            val displayName = relPath.substringAfterLast('/')
            val crc = CRC32()
            var received = existingBytes
            var savedPath = ""
            val startTime = System.currentTimeMillis()

            aggregator.updateItem(
                FileProgressItem(
                    key = key,
                    name = displayName,
                    totalBytes = size,
                    transferredBytes = received,
                    resumedFromBytes = existingBytes,
                    status = if (existingBytes > 0L) FileTransferStatus.RESUMING else FileTransferStatus.TRANSFERRING,
                ),
                force = true,
            )

            try {
                if (partFile != null && target is ReceiveTarget.Plain) {
                    if (existingBytes > 0L && verifyChecksum) {
                        crc.update(byteArrayOf()) // no-op guard
                        val preCrc = computeFileCrcPrefix(partFile, existingBytes)
                        // Re-compute by feeding through buffered stream if resuming with checksum
                        crc.reset()
                        val buf = ByteArray(64 * 1024)
                        var left = existingBytes
                        FileInputStream(partFile).use { pre ->
                            while (left > 0L) {
                                val r = pre.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
                                if (r <= 0) break
                                crc.update(buf, 0, r)
                                left -= r
                            }
                        }
                        @Suppress("UNUSED_VARIABLE") val ignored = preCrc
                    }

                    if (resumeStatus != RelayProtocol.RESUME_ALREADY_DONE) {
                        RandomAccessFile(partFile, "rw").use { raf ->
                            raf.seek(existingBytes)
                            val buffer = ByteArray(RelayProtocol.CHUNK_BYTES)
                            while (received < size) {
                                if (registry.isCancelled(sessionId)) throw IOException("Cancelled")
                                val toRead = minOf(buffer.size.toLong(), size - received).toInt()
                                val n = din.read(buffer, 0, toRead)
                                if (n <= 0) throw IOException("Connection dropped while receiving $displayName")
                                raf.write(buffer, 0, n)
                                if (verifyChecksum) crc.update(buffer, 0, n)
                                received += n
                                val elapsed = ((System.currentTimeMillis() - startTime).coerceAtLeast(1L)) / 1000.0
                                aggregator.updateItem(
                                    FileProgressItem(
                                        key = key,
                                        name = displayName,
                                        totalBytes = size,
                                        transferredBytes = received,
                                        resumedFromBytes = existingBytes,
                                        speedBytesPerSec = (received - existingBytes) / elapsed,
                                        status = FileTransferStatus.TRANSFERRING,
                                    )
                                )
                            }
                        }
                    }

                    val expectedCrc = din.readLong()
                    aggregator.updateItem(
                        FileProgressItem(
                            key = key,
                            name = displayName,
                            totalBytes = size,
                            transferredBytes = size,
                            resumedFromBytes = existingBytes,
                            status = FileTransferStatus.VERIFYING,
                        ),
                        force = true,
                    )

                    if (verifyChecksum && crc.value != expectedCrc) {
                        runCatching { partFile.delete() }
                        dout.writeByte(RelayProtocol.ACK_CHECKSUM_FAIL.toInt())
                        dout.flush()
                        throw IOException("Checksum mismatch for $displayName")
                    }

                    val destFile = uniquePlainFile(target.dir, relPath)
                    if (!partFile.renameTo(destFile)) {
                        partFile.copyTo(destFile, overwrite = true)
                        partFile.delete()
                    }
                    savedPath = destFile.absolutePath
                } else {
                    // Safe SAF OutputStream path (never casts to FileOutputStream!)
                    val (out, uriStr) = openSinkSafely(target, relPath)
                    savedPath = uriStr
                    var completed = false
                    try {
                        BufferedOutputStream(out, RelayProtocol.CHUNK_BYTES).use { bos ->
                            val buffer = ByteArray(RelayProtocol.CHUNK_BYTES)
                            while (received < size) {
                                if (registry.isCancelled(sessionId)) throw IOException("Cancelled")
                                val toRead = minOf(buffer.size.toLong(), size - received).toInt()
                                val n = din.read(buffer, 0, toRead)
                                if (n <= 0) throw IOException("Connection dropped while receiving $displayName")
                                bos.write(buffer, 0, n)
                                if (verifyChecksum) crc.update(buffer, 0, n)
                                received += n
                                val elapsed = ((System.currentTimeMillis() - startTime).coerceAtLeast(1L)) / 1000.0
                                aggregator.updateItem(
                                    FileProgressItem(
                                        key = key,
                                        name = displayName,
                                        totalBytes = size,
                                        transferredBytes = received,
                                        speedBytesPerSec = received / elapsed,
                                        status = FileTransferStatus.TRANSFERRING,
                                    )
                                )
                            }
                            bos.flush()
                            completed = (received == size)
                        }
                    } finally {
                        if (!completed) deletePartialSafSink(target, savedPath)
                    }

                    val expectedCrc = din.readLong()
                    if (verifyChecksum && crc.value != expectedCrc) {
                        deletePartialSafSink(target, savedPath)
                        dout.writeByte(RelayProtocol.ACK_CHECKSUM_FAIL.toInt())
                        dout.flush()
                        throw IOException("Checksum mismatch for $displayName")
                    }
                }

                dout.writeByte(RelayProtocol.ACK_OK.toInt())
                dout.flush()
                aggregator.updateItem(
                    FileProgressItem(
                        key = key,
                        name = displayName,
                        totalBytes = size,
                        transferredBytes = size,
                        resumedFromBytes = existingBytes,
                        isComplete = true,
                        verified = verifyChecksum,
                        status = FileTransferStatus.VERIFIED,
                    ),
                    force = true,
                )
                onFileReceived(relPath, savedPath, size)
            } catch (t: Throwable) {
                aggregator.updateItem(
                    FileProgressItem(
                        key = key,
                        name = displayName,
                        totalBytes = size,
                        transferredBytes = received,
                        resumedFromBytes = existingBytes,
                        status = if (registry.isCancelled(sessionId)) FileTransferStatus.CANCELLED else FileTransferStatus.FAILED,
                        error = t.message,
                    ),
                    force = true,
                )
                runCatching {
                    dout.writeByte(RelayProtocol.ACK_IO_ERROR.toInt())
                    dout.flush()
                }
                throw t
            }
        }
        aggregator.emit(force = true)
    }

    /** Backwards-compatible reader for older MODE_PUSH (v1) senders. */
    private fun receiveLegacy(
        channel: SocketChannel,
        din: DataInputStream,
        sessionId: String,
        onFileReceived: (String, String, Long) -> Unit,
    ) {
        val totalCount = din.readInt()
        val fileCount = din.readInt()
        aggregator.startSession(sessionId, totalCount)
        val target = targetProvider()
        repeat(fileCount) {
            if (registry.isCancelled(sessionId)) throw IOException("Cancelled")
            val nameLen = din.readInt().coerceIn(0, 4096)
            val nameBytes = ByteArray(nameLen)
            din.readFully(nameBytes)
            val relPath = sanitizeRelativePath(String(nameBytes, StandardCharsets.UTF_8))
            val size = din.readLong().coerceAtLeast(0L)
            val displayName = relPath.substringAfterLast('/')
            val (out, savedPath) = openSinkSafely(target, relPath)
            var pos = 0L
            val startTime = System.currentTimeMillis()
            var completed = false
            try {
                BufferedOutputStream(out, RelayProtocol.CHUNK_BYTES).use { bos ->
                    val buffer = ByteArray(RelayProtocol.CHUNK_BYTES)
                    while (pos < size) {
                        if (registry.isCancelled(sessionId)) throw IOException("Cancelled")
                        val n = din.read(buffer, 0, minOf(buffer.size.toLong(), size - pos).toInt())
                        if (n <= 0) break
                        bos.write(buffer, 0, n)
                        pos += n
                        val elapsed = ((System.currentTimeMillis() - startTime).coerceAtLeast(1L)) / 1000.0
                        aggregator.updateItem(
                            FileProgressItem(relPath, displayName, size, pos, speedBytesPerSec = pos / elapsed, status = FileTransferStatus.TRANSFERRING)
                        )
                    }
                    bos.flush()
                    completed = pos == size
                }
            } finally {
                if (!completed) deletePartialSafSink(target, savedPath)
            }
            if (!completed) throw IOException("Connection dropped while receiving $displayName")
            aggregator.updateItem(
                FileProgressItem(relPath, displayName, size, size, isComplete = true, verified = false, status = FileTransferStatus.VERIFIED),
                force = true,
            )
            onFileReceived(relPath, savedPath, size)
        }
        aggregator.emit(force = true)
    }

    private fun openSinkSafely(target: ReceiveTarget, relPath: String): Pair<OutputStream, String> =
        when (target) {
            is ReceiveTarget.Plain -> {
                val dest = uniquePlainFile(target.dir, relPath)
                FileOutputStream(dest) to dest.absolutePath
            }
            is ReceiveTarget.Tree -> {
                val leaf = SafFileWriter.createUniqueFile(target.context, target.treeUri, relPath)
                val stream = target.context.contentResolver.openOutputStream(leaf.uri, "w")
                    ?: throw IOException("Could not open output stream for $relPath")
                stream to leaf.uri.toString()
            }
        }

    private fun deletePartialSafSink(target: ReceiveTarget, savedPath: String) {
        runCatching {
            when (target) {
                is ReceiveTarget.Plain -> File(savedPath).takeIf { it.exists() }?.delete()
                is ReceiveTarget.Tree -> DocumentFile.fromSingleUri(target.context, Uri.parse(savedPath))?.delete()
            }
        }
    }

    fun stop() {
        running = false
        registry.cancelAll()
        runCatching { serverChannel?.channel?.close() }
        serverChannel = null
        _isListening.value = false
        _senderConnected.value = false
    }

    fun clearLastPeer() {
        _lastPeerIp.value = null
        _activeSessionId.value = null
    }
}

/**
 * Hardened sender using RelayProtocol v2 with resumable offsets, CRC32 integrity verification,
 * per-file receiver ACK, bounded automatic retry on dropped sockets, and full session cancellation.
 */
class FileSenderClient(
    private val context: Context,
    private val registry: SessionControlRegistry = SessionControlRegistry(),
    private val onStreamCountChanged: (Int) -> Unit = {},
) {
    private val aggregator = SessionProgressAggregator()
    val progress: StateFlow<TransferProgress> = aggregator.flow.asStateFlow()
    private val activeStreams = AtomicInteger(0)

    suspend fun send(
        sessionId: String,
        hostIp: String,
        port: Int = TRANSFER_PORT,
        files: List<SendableFile>,
        options: TransferOptions = TransferOptions(),
        onAttemptChanged: (Int) -> Unit = {},
    ): Boolean = coroutineScope {
        if (files.isEmpty()) return@coroutineScope false
        registry.markActive(sessionId)

        val totalBytes = files.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        val initialItems = files.map {
            FileProgressItem(
                key = it.wirePath,
                name = it.name,
                totalBytes = it.sizeBytes.coerceAtLeast(0L),
                status = FileTransferStatus.QUEUED,
            )
        }
        aggregator.startSession(sessionId, files.size, totalBytes, initialItems)
        aggregator.setConnecting(true)

        val completedKeys = Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
        var lastError: Throwable? = null

        for (attempt in 1..RelayProtocol.MAX_SESSION_RETRIES) {
            if (registry.isCancelled(sessionId)) {
                aggregator.setError("Cancelled")
                return@coroutineScope false
            }
            aggregator.setAttempt(attempt)
            onAttemptChanged(attempt)

            val remainingFiles = files.filter { it.wirePath !in completedKeys }
            if (remainingFiles.isEmpty()) break

            val groupCount = minOf(PARALLEL_STREAMS, remainingFiles.size)
            val groups = Array(groupCount) { mutableListOf<SendableFile>() }
            remainingFiles.forEachIndexed { idx, f -> groups[idx % groupCount].add(f) }

            try {
                aggregator.setConnecting(false)
                val results = groups.map { group ->
                    async(Dispatchers.IO) {
                        sendGroup(
                            sessionId = sessionId,
                            hostIp = hostIp,
                            port = port,
                            totalFiles = files.size,
                            totalBytes = totalBytes,
                            files = group,
                            options = options,
                            completedKeys = completedKeys,
                        )
                    }
                }.map { deferred ->
                    try {
                        deferred.await()
                    } catch (c: CancellationException) {
                        throw c
                    } catch (t: Throwable) {
                        lastError = t
                        false
                    }
                }

                if (results.all { it } && completedKeys.size >= files.size) {
                    aggregator.markCompleted()
                    return@coroutineScope true
                }
            } catch (c: CancellationException) {
                registry.cancel(sessionId)
                aggregator.setError("Cancelled")
                return@coroutineScope false
            } catch (t: Throwable) {
                lastError = t
            }

            if (registry.isCancelled(sessionId)) {
                aggregator.setError("Cancelled")
                return@coroutineScope false
            }

            if (attempt < RelayProtocol.MAX_SESSION_RETRIES && completedKeys.size < files.size) {
                delay(RelayProtocol.CONNECT_RETRY_BASE_MS * attempt * 2)
            }
        }

        val finalMsg = if (registry.isCancelled(sessionId)) "Cancelled" else (lastError?.message ?: "Transfer interrupted")
        aggregator.setError(finalMsg)
        false
    }

    /** Sends queued cart over an already-accepted MODE_PULL_V2 socket channel (cancelable via [registry]!). */
    fun pushOverAcceptedChannel(
        sessionId: String,
        channel: SocketChannel,
        files: List<SendableFile>,
        verifyChecksum: Boolean,
        allowResume: Boolean,
    ): Boolean {
        if (files.isEmpty()) return false
        registry.markActive(sessionId)
        registry.register(sessionId, channel)

        val totalBytes = files.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        val initialItems = files.map {
            FileProgressItem(key = it.wirePath, name = it.name, totalBytes = it.sizeBytes.coerceAtLeast(0L))
        }
        aggregator.startSession(sessionId, files.size, totalBytes, initialItems)
        val completedKeys = Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
        val streamNow = activeStreams.incrementAndGet()
        onStreamCountChanged(streamNow)
        return try {
            val dout = DataOutputStream(BufferedOutputStream(channel.socket().getOutputStream(), RelayProtocol.CHUNK_BYTES))
            dout.writeUTF(sessionId)
            writeFilesV2(
                sessionId = sessionId,
                channel = channel,
                dout = dout,
                totalFiles = files.size,
                totalBytes = totalBytes,
                files = files,
                options = TransferOptions(verifyChecksum, allowResume),
                completedKeys = completedKeys,
            )
            if (completedKeys.size >= files.size) {
                aggregator.markCompleted()
                true
            } else {
                aggregator.setError("Incomplete transfer")
                false
            }
        } catch (t: Throwable) {
            aggregator.setError(if (registry.isCancelled(sessionId)) "Cancelled" else (t.message ?: "Pull response failed"))
            false
        } finally {
            registry.unregister(sessionId, channel)
            onStreamCountChanged(activeStreams.decrementAndGet().coerceAtLeast(0))
        }
    }

    private fun sendGroup(
        sessionId: String,
        hostIp: String,
        port: Int,
        totalFiles: Int,
        totalBytes: Long,
        files: List<SendableFile>,
        options: TransferOptions,
        completedKeys: MutableSet<String>,
    ): Boolean {
        if (registry.isCancelled(sessionId)) return false
        val streamNow = activeStreams.incrementAndGet()
        onStreamCountChanged(streamNow)
        var channel: SocketChannel? = null
        return try {
            channel = openSocketChannelBounded(hostIp, port)
            registry.register(sessionId, channel)
            val dout = DataOutputStream(BufferedOutputStream(channel.socket().getOutputStream(), RelayProtocol.CHUNK_BYTES))
            dout.writeByte(RelayProtocol.MODE_PUSH_V2.toInt())
            dout.writeUTF(sessionId)
            writeFilesV2(sessionId, channel, dout, totalFiles, totalBytes, files, options, completedKeys)
            true
        } catch (t: Throwable) {
            if (!registry.isCancelled(sessionId)) throw t
            false
        } finally {
            channel?.let {
                registry.unregister(sessionId, it)
                runCatching { it.close() }
            }
            onStreamCountChanged(activeStreams.decrementAndGet().coerceAtLeast(0))
        }
    }

    private fun writeFilesV2(
        sessionId: String,
        channel: SocketChannel,
        dout: DataOutputStream,
        totalFiles: Int,
        totalBytes: Long,
        files: List<SendableFile>,
        options: TransferOptions,
        completedKeys: MutableSet<String>,
    ) {
        val din = DataInputStream(BufferedInputStream(channel.socket().getInputStream(), 4096))
        dout.writeInt(totalFiles)
        dout.writeLong(totalBytes)
        dout.writeInt(files.size)
        dout.writeByte(if (options.verifyChecksum) 1 else 0)
        dout.writeByte(if (options.allowResume) 1 else 0)
        dout.flush()

        for (file in files) {
            if (registry.isCancelled(sessionId)) throw IOException("Cancelled")
            val key = file.wirePath
            val size = file.sizeBytes.coerceAtLeast(0L)
            dout.writeUTF(key)
            dout.writeLong(size)
            dout.flush()

            val resumeStatus = din.readByte()
            val resumeOffset = din.readLong().coerceIn(0L, size)
            val startTime = System.currentTimeMillis()
            val crc = CRC32()
            var sent = 0L

            aggregator.updateItem(
                FileProgressItem(
                    key = key,
                    name = file.name,
                    totalBytes = size,
                    transferredBytes = resumeOffset,
                    resumedFromBytes = resumeOffset,
                    status = if (resumeOffset > 0L) FileTransferStatus.RESUMING else FileTransferStatus.TRANSFERRING,
                ),
                force = true,
            )

            try {
                openInputStream(file.uri).use { raw ->
                    BufferedInputStream(raw, RelayProtocol.CHUNK_BYTES).use { input ->
                        val buffer = ByteArray(RelayProtocol.CHUNK_BYTES)
                        // If resuming with checksum, hash prefix bytes so CRC matches receiver's full file CRC.
                        if (resumeOffset > 0L) {
                            var skipped = 0L
                            while (skipped < resumeOffset) {
                                if (registry.isCancelled(sessionId)) throw IOException("Cancelled")
                                val toRead = minOf(buffer.size.toLong(), resumeOffset - skipped).toInt()
                                val n = input.read(buffer, 0, toRead)
                                if (n <= 0) throw IOException("Unexpected EOF while resuming ${file.name}")
                                if (options.verifyChecksum) crc.update(buffer, 0, n)
                                skipped += n
                            }
                            sent = skipped
                        }

                        if (resumeStatus != RelayProtocol.RESUME_ALREADY_DONE) {
                            while (sent < size) {
                                if (registry.isCancelled(sessionId)) throw IOException("Cancelled")
                                val toRead = minOf(buffer.size.toLong(), size - sent).toInt()
                                val n = input.read(buffer, 0, toRead)
                                if (n <= 0) throw IOException("Source ended early for ${file.name}")
                                dout.write(buffer, 0, n)
                                if (options.verifyChecksum) crc.update(buffer, 0, n)
                                sent += n
                                val elapsed = ((System.currentTimeMillis() - startTime).coerceAtLeast(1L)) / 1000.0
                                aggregator.updateItem(
                                    FileProgressItem(
                                        key = key,
                                        name = file.name,
                                        totalBytes = size,
                                        transferredBytes = sent,
                                        resumedFromBytes = resumeOffset,
                                        speedBytesPerSec = (sent - resumeOffset) / elapsed,
                                        status = FileTransferStatus.TRANSFERRING,
                                    )
                                )
                            }
                            dout.flush()
                        }
                    }
                }

                dout.writeLong(if (options.verifyChecksum) crc.value else 0L)
                dout.flush()

                aggregator.updateItem(
                    FileProgressItem(
                        key = key,
                        name = file.name,
                        totalBytes = size,
                        transferredBytes = size,
                        resumedFromBytes = resumeOffset,
                        status = FileTransferStatus.VERIFYING,
                    ),
                    force = true,
                )

                val ack = din.readByte()
                if (ack != RelayProtocol.ACK_OK) {
                    val reason = if (ack == RelayProtocol.ACK_CHECKSUM_FAIL) "Checksum verification failed" else "Receiver write error"
                    throw IOException("$reason for ${file.name}")
                }

                completedKeys.add(key)
                aggregator.updateItem(
                    FileProgressItem(
                        key = key,
                        name = file.name,
                        totalBytes = size,
                        transferredBytes = size,
                        resumedFromBytes = resumeOffset,
                        isComplete = true,
                        verified = options.verifyChecksum,
                        status = FileTransferStatus.VERIFIED,
                    ),
                    force = true,
                )
            } catch (t: Throwable) {
                aggregator.updateItem(
                    FileProgressItem(
                        key = key,
                        name = file.name,
                        totalBytes = size,
                        transferredBytes = sent,
                        resumedFromBytes = resumeOffset,
                        status = if (registry.isCancelled(sessionId)) FileTransferStatus.CANCELLED else FileTransferStatus.FAILED,
                        error = t.message,
                    ),
                    force = true,
                )
                throw t
            }
        }
    }

    private fun openInputStream(uri: Uri): InputStream {
        return context.contentResolver.openInputStream(uri)
            ?: throw IOException("Could not open $uri")
    }
}