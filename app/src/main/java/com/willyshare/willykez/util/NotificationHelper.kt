package com.willyshare.willykez.util

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.willyshare.willykez.MainActivity
import com.willyshare.willykez.R
import com.willyshare.willykez.core.TransferProgress
import com.willyshare.willykez.core.etaSeconds
import com.willyshare.willykez.core.formatDuration
import java.util.Locale
import kotlin.math.roundToInt

object NotificationHelper {
    const val TRANSFER_CHANNEL_ID = "spark_transfers"
    const val EVENTS_CHANNEL_ID = "spark_events"
    const val FOREGROUND_NOTIFICATION_ID = 4200
    private const val EVENT_NOTIFICATION_ID_BASE = 5000
    private var eventIdCounter = 0

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(TRANSFER_CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    TRANSFER_CHANNEL_ID,
                    "Transfers",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply { description = "Ongoing send/receive progress and listening status" },
            )
        }
        if (manager.getNotificationChannel(EVENTS_CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    EVENTS_CHANNEL_ID,
                    "Connections & received files",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply { description = "Peer connected and completed transfers" },
            )
        }
    }

    private fun openAppIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        MainActivity.newIntent(context),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun cancelActionIntent(context: Context): PendingIntent {
        val intent = Intent(context, TransferCancelReceiver::class.java)
            .setAction(TransferCancelReceiver.ACTION_CANCEL)
        return PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun buildIdleListeningNotification(context: Context): Notification {
        ensureChannels(context)
        return NotificationCompat.Builder(context, TRANSFER_CHANNEL_ID)
            .setContentTitle("Sharing Plus is ready to receive")
            .setContentText("Listening for nearby devices")
            .setSmallIcon(R.drawable.ic_notification_spark)
            .setOngoing(true)
            .setContentIntent(openAppIntent(context))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    fun buildProgressNotification(context: Context, isSending: Boolean, progress: TransferProgress): Notification {
        ensureChannels(context)
        val percent = progress.percent
        val filesDone = progress.completedFileCount
        val filesTotal = progress.files.size
        val title = when {
            progress.isComplete -> if (isSending) "Sent $filesTotal files" else "Received $filesTotal files"
            progress.activeAttempt > 1 -> "Reconnecting (${progress.activeAttempt}/${progress.maxAttempts})…"
            isSending -> "Sending files…"
            else -> "Receiving files…"
        }
        val speedMb = (progress.overallSpeed / (1024.0 * 1024.0)).coerceAtLeast(0.0)
        val speedText = String.format(Locale.US, "%.1f", speedMb)
        val text = buildString {
            append("$percent% \u2022 $speedText MB/s")
            if (filesTotal > 0) append(" \u2022 $filesDone/$filesTotal")
            val eta = etaSeconds(progress.overallBytes, progress.overallTotal, progress.overallSpeed)
            if (eta != null && eta > 0L) {
                val etaText = formatDuration(eta)
                if (etaText.isNotEmpty()) append(" \u2022 $etaText left")
            }
        }
        return NotificationCompat.Builder(context, TRANSFER_CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_notification_spark)
            .setOngoing(!progress.isComplete)
            .setOnlyAlertOnce(true)
            .setProgress(100, percent, progress.isConnecting)
            .setContentIntent(openAppIntent(context))
            .addAction(R.drawable.ic_notification_spark, "Cancel", cancelActionIntent(context))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    fun updateProgress(context: Context, isSending: Boolean, progress: TransferProgress) {
        if (!hasPostPermission(context)) return
        runCatching {
            NotificationManagerCompat.from(context)
                .notify(FOREGROUND_NOTIFICATION_ID, buildProgressNotification(context, isSending, progress))
        }
    }

    fun restoreIdleListening(context: Context) {
        if (!hasPostPermission(context)) return
        runCatching {
            NotificationManagerCompat.from(context)
                .notify(FOREGROUND_NOTIFICATION_ID, buildIdleListeningNotification(context))
        }
    }

    fun notifyConnectionStatus(context: Context, connected: Boolean, deviceName: String?) {
        if (!hasPostPermission(context)) return
        ensureChannels(context)
        val notification = NotificationCompat.Builder(context, EVENTS_CHANNEL_ID)
            .setContentTitle(if (connected) "Connected" else "Disconnected")
            .setContentText(
                if (connected) "Linked with ${deviceName ?: "a nearby device"}" else "Connection ended",
            )
            .setSmallIcon(R.drawable.ic_notification_spark)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(nextEventId(), notification) }
    }

    fun notifyFileReceived(context: Context, fileName: String) {
        if (!hasPostPermission(context)) return
        ensureChannels(context)
        val pendingIntent = PendingIntent.getActivity(
            context,
            fileName.hashCode(),
            MainActivity.newIntent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, EVENTS_CHANNEL_ID)
            .setContentTitle("File received")
            .setContentText(fileName)
            .setSmallIcon(R.drawable.ic_notification_spark)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(nextEventId(), notification) }
    }

    private fun nextEventId(): Int = EVENT_NOTIFICATION_ID_BASE + (eventIdCounter++ % 500)

    private fun hasPostPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }
}
