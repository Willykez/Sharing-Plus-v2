package com.willykez.misale.ui.saints

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import com.willykez.misale.core.LiturgicalColor
import com.willykez.misale.core.Saint
import com.willykez.misale.ui.components.LedgerPage
import com.willykez.misale.ui.theme.seasonAccent

@Composable
fun SaintsScreen(saints: List<Saint>, currentColor: LiturgicalColor, modifier: Modifier = Modifier) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, saints) {
        if (query.isBlank()) saints else saints.filter {
            it.jina.contains(query, ignoreCase = true) || it.tarehe.contains(query, ignoreCase = true)
        }
    }

    val onBg = MaterialTheme.colorScheme.onBackground
    val onBgDim = MaterialTheme.colorScheme.onSurfaceVariant
    val rule = MaterialTheme.colorScheme.outline
    val accent = seasonAccent(currentColor)

    LedgerPage(currentColor, modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(start = 22.dp, end = 26.dp, top = 22.dp)) {
            Text("WATAKATIFU", style = MaterialTheme.typography.headlineSmall, color = onBg)
            Text("Gusa jina kusoma wasifu mfupi", style = MaterialTheme.typography.labelMedium, color = onBgDim)
            Spacer(Modifier.height(18.dp))

            Column {
                Box {
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = onBg),
                        cursorBrush = SolidColor(accent),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                    )
                    if (query.isEmpty()) {
                        Text(
                            "TAFUTA MTAKATIFU AU TAREHE...",
                            style = MaterialTheme.typography.labelMedium,
                            color = onBgDim,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(if (query.isEmpty()) rule else accent))
            }
            Spacer(Modifier.height(6.dp))

            LazyColumn(Modifier.fillMaxSize()) {
                itemsIndexed(filtered, key = { _, s -> s.id }) { index, saint ->
                    SaintRow(saint, showRule = index != filtered.lastIndex)
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun SaintRow(saint: Saint, showRule: Boolean) {
    val color = LiturgicalColor.fromSwahili(saint.rangi)
    val accent = seasonAccent(color)
    val onBg = MaterialTheme.colorScheme.onBackground
    val onBgDim = MaterialTheme.colorScheme.onSurfaceVariant
    val rule = MaterialTheme.colorScheme.outline
    var expanded by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxWidth()
            .animateContentSize()
            .clickable { expanded = !expanded }
            .padding(vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(Modifier.width(64.dp)) {
                Text(saint.tarehe, style = MaterialTheme.typography.labelMedium, color = onBgDim)
            }
            Column(Modifier.weight(1f)) {
                Text(saint.jina, style = MaterialTheme.typography.titleMedium, color = onBg)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).background(accent))
                    Spacer(Modifier.width(6.dp))
                    Text(saint.daraja.uppercase(), style = MaterialTheme.typography.labelSmall, color = onBgDim)
                }
                if (expanded && !saint.wasifu.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(saint.wasifu, style = MaterialTheme.typography.bodyMedium, color = onBg.copy(alpha = 0.92f))
                }
            }
        }
        if (showRule) {
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(rule))
        }
    }
}
