package com.willyshare.willykez.net.protocol

import java.nio.channels.SocketChannel
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Wire protocol constants and session socket registry for Relay v2.
 *
 * Frame layout after the leading mode byte:
 *  - MODE_HANDSHAKE (3): UTF peerName, UTF pin, UTF intent ("PUSH"|"PULL"),
 *    then optional v2 extension: UTF sessionId. Server replies 1 byte (1 = accept, 0 = decline).
 *  - MODE_PUSH_V2 (4): UTF sessionId, Int totalFiles, Int totalBytesKnownFlag (unused: Long totalBytes),
 *    Int streamFileCount, Byte verifyChecksum (1/0), Byte allowResume (1/0).
 *    For each file:
 *      - UTF relativePath
 *      - Long fileSize
 *      - Server replies: Byte resumeStatus (0 = start fresh, 1 = resume from offset, 2 = already complete),
 *        Long resumeOffset (0 if fresh, fileSize if already complete).
 *      - Client streams bytes from [resumeOffset..fileSize)
 *      - Client writes: Long senderCrc32 (if verifyChecksum == 1, else 0L)
 *      - Server verifies length + CRC32 (when enabled), commits temp .part file, and replies:
 *        Byte ack (1 = ACK_OK, 0 = ACK_CHECKSUM_FAIL, 2 = ACK_IO_ERROR)
 *  - MODE_PULL_V2 (5): Client writes UTF sessionId, Byte verifyChecksum, Byte allowResume.
 *    Server streams its pending cart back over the same socket using the PUSH_V2 per-file loop.
 *  - Legacy MODE_PUSH (1) & MODE_PULL (2) remain accepted by the receiver for backwards compatibility.
 */
object RelayProtocol {
    const val TRANSFER_PORT = 8988
    const val PARALLEL_STREAMS = 3
    const val CHUNK_BYTES = 256 * 1024 // 256 KB buffered chunks: responsive cancel, CRC32 & accurate progress
    const val SOCKET_BUFFER_BYTES = 2 shl 20 // 2 MB socket buffer for high-speed 5GHz links
    const val CONNECT_TIMEOUT_MS = 8_000
    const val SOCKET_READ_TIMEOUT_MS = 18_000 // Detects dead/dropped Wi-Fi links fast instead of hanging forever
    const val HANDSHAKE_TIMEOUT_MS = 30_000
    const val MAX_CONNECT_ATTEMPTS = 4
    const val CONNECT_RETRY_BASE_MS = 650L
    const val MAX_SESSION_RETRIES = 3

    const val MODE_PUSH_LEGACY: Byte = 1
    const val MODE_PULL_LEGACY: Byte = 2
    const val MODE_HANDSHAKE: Byte = 3
    const val MODE_PUSH_V2: Byte = 4
    const val MODE_PULL_V2: Byte = 5

    const val RESUME_FRESH: Byte = 0
    const val RESUME_FROM_OFFSET: Byte = 1
    const val RESUME_ALREADY_DONE: Byte = 2

    const val ACK_OK: Byte = 1
    const val ACK_CHECKSUM_FAIL: Byte = 0
    const val ACK_IO_ERROR: Byte = 2
}

/**
 * Tracks all live sockets and cancellation state per sessionId so cancelling a
 * multi-stream send, receive, or pull-triggered push tears down EVERY socket belonging
 * to that exact session immediately — without disturbing other sessions or the listener.
 */
class SessionControlRegistry {
    private val channelsBySession = ConcurrentHashMap<String, MutableSet<SocketChannel>>()
    private val cancelledSessions = ConcurrentHashMap<String, AtomicBoolean>()

    fun register(sessionId: String, channel: SocketChannel) {
        val set = channelsBySession.getOrPut(sessionId) {
            Collections.newSetFromMap(ConcurrentHashMap<SocketChannel, Boolean>())
        }
        set.add(channel)
        if (isCancelled(sessionId)) {
            runCatching { channel.close() }
        }
    }

    fun unregister(sessionId: String, channel: SocketChannel) {
        channelsBySession[sessionId]?.remove(channel)
        if (channelsBySession[sessionId]?.isEmpty() == true) {
            channelsBySession.remove(sessionId)
        }
    }

    fun markActive(sessionId: String) {
        cancelledSessions[sessionId] = AtomicBoolean(false)
    }

    fun cancel(sessionId: String) {
        cancelledSessions.getOrPut(sessionId) { AtomicBoolean(true) }.set(true)
        channelsBySession.remove(sessionId)?.forEach { ch ->
            runCatching { ch.close() }
        }
    }

    fun cancelAll() {
        cancelledSessions.values.forEach { it.set(true) }
        val allKeys = channelsBySession.keys.toList()
        allKeys.forEach { key ->
            channelsBySession.remove(key)?.forEach { ch ->
                runCatching { ch.close() }
            }
        }
    }

    fun isCancelled(sessionId: String): Boolean =
        cancelledSessions[sessionId]?.get() == true

    fun clearSession(sessionId: String) {
        channelsBySession.remove(sessionId)
        cancelledSessions.remove(sessionId)
    }

    fun activeSocketCount(sessionId: String? = null): Int =
        if (sessionId != null) channelsBySession[sessionId]?.size ?: 0
        else channelsBySession.values.sumOf { it.size }
}
