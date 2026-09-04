package com.willyshare.willykez.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.willyshare.willykez.net.TransferProgress
import com.willyshare.willykez.ui.LinkState

/**
 * The one card either side of a link sees while connecting/connected but not yet on the
 * Transferring screen - used verbatim by both Send and Receive so they can't visually or
 * behaviorally drift apart the way they used to (Send omitted the local device name and
 * defaulted to a generic "This device" label while Receive passed the real one; only Send
 * routed to a dedicated Transferring screen once bytes started moving, while Receive stayed on
 * its own screen showing a smaller inline progress bar with no per-file breakdown - two
 * genuinely different experiences for the same underlying link state). This is now the single
 * place that combination of state renders, for either role.
 */
@Composable
fun ConnectionStatusCard(
    linkState: LinkState,
    peerLabel: String,
    thisLabel: String,
    caption: String,
    modifier: Modifier = Modifier,
    direction: FlowDirection = FlowDirection.NONE,
    progress: TransferProgress? = null,
) {
    SparkCard(modifier = modifier) {
        Column(modifier = Modifier.padding(20.dp)) {
            SignalLinkWithLabels(
                state = linkState,
                peerLabel = peerLabel,
                thisLabel = thisLabel,
                direction = direction,
                caption = caption,
            )
            if (progress != null && progress.overallTotal > 0) {
                Spacer(Modifier.height(16.dp))
                LinearProgressIndicator(
                    progress = { (progress.overallBytes.toFloat() / progress.overallTotal).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "${formatBytes(progress.overallBytes)} of ${formatBytes(progress.overallTotal)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
