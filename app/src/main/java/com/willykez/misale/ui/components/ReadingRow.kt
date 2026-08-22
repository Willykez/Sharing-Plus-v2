package com.willykez.misale.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.willykez.misale.core.LiturgicalColor
import com.willykez.misale.ui.theme.seasonAccent

/** The shorthand a printed missal already uses for each reading — not an icon set. */
enum class ReadingKind(val siglum: String, val label: String) {
    SOMO_LA_KWANZA("I", "Somo la Kwanza"),
    WIMBO("R", "Wimbo wa Katikati"),
    SOMO_LA_PILI("II", "Somo la Pili"),
    SHANGILIO("Al", "Shangilio"),
    INJILI("Ev", "Injili")
}

/**
 * One line of the ordo: a boxed siglum (I / R / II / Al / Ev), the label, the citation.
 * Tap copies the citation. A hairline rule below is the only separator between rows —
 * never a filled, tinted card.
 */
@Composable
fun ReadingRow(kind: ReadingKind, citation: String, color: LiturgicalColor, label: String? = null, showRule: Boolean = true) {
    val accent = seasonAccent(color)
    val onBg = MaterialTheme.colorScheme.onBackground
    val onBgDim = MaterialTheme.colorScheme.onSurfaceVariant
    val rule = MaterialTheme.colorScheme.outline
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    copyToClipboard(context, citation)
                    copied = true
                }
                .padding(vertical = 12.dp)
        ) {
            Box(
                Modifier.size(26.dp).border(1.dp, accent),
                contentAlignment = Alignment.Center
            ) {
                Text(kind.siglum, style = MaterialTheme.typography.titleSmall, color = accent)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f, fill = true)) {
                Text((label ?: kind.label).uppercase(), style = MaterialTheme.typography.labelMedium, color = onBgDim)
                Spacer(Modifier.height(3.dp))
                Text(citation, style = MaterialTheme.typography.bodyLarge, color = onBg)
            }
            Spacer(Modifier.width(10.dp))
            Text(
                if (copied) "IMENAKILIWA" else "NAKILI",
                style = MaterialTheme.typography.labelSmall,
                color = if (copied) accent else onBgDim
            )
        }
        if (showRule) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(rule))
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Rejea ya Biblia", text))
}
