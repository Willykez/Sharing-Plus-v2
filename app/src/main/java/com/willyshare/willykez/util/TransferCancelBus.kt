package com.willyshare.willykez.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Lets the notification's Cancel action reach [com.willyshare.willykez.ui.PulseViewModel]
 * without either side needing a direct reference to the other - a [android.app.PendingIntent]
 * can't call a ViewModel method directly, and a [android.content.BroadcastReceiver] is too
 * short-lived to hold app state itself. The receiver just drops a signal here; the ViewModel
 * (alive for as long as the process is, which it must be for the notification to exist at all)
 * collects it in its init block and calls cancelTransferSession().
 */
object TransferCancelBus {
    private val _cancelRequested = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val cancelRequested = _cancelRequested.asSharedFlow()

    fun requestCancel() {
        _cancelRequested.tryEmit(Unit)
    }
}

class TransferCancelReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        TransferCancelBus.requestCancel()
    }

    companion object {
        const val ACTION_CANCEL = "com.willyshare.willykez.action.CANCEL_TRANSFER"
    }
}
