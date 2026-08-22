package com.willykez.misale.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.willykez.misale.core.EpiphanyMode
import com.willykez.misale.core.LiturgicalColor
import com.willykez.misale.core.RegionSettings
import com.willykez.misale.ui.components.LedgerPage
import com.willykez.misale.ui.theme.ThemeMode
import com.willykez.misale.ui.theme.seasonAccent

@Composable
fun SettingsScreen(
    region: RegionSettings,
    themeMode: ThemeMode,
    currentColor: LiturgicalColor,
    onRegionChange: (RegionSettings) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val onBg = MaterialTheme.colorScheme.onBackground
    val onBgDim = MaterialTheme.colorScheme.onSurfaceVariant
    val rule = MaterialTheme.colorScheme.outline
    val accent = seasonAccent(currentColor)

    LedgerPage(currentColor, modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(start = 22.dp, end = 26.dp, top = 22.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text("MIPANGILIO", style = MaterialTheme.typography.headlineSmall, color = onBg)
            Text("Mwonekano wa programu na mila za jimbo lako.", style = MaterialTheme.typography.labelMedium, color = onBgDim)
            Spacer(Modifier.height(22.dp))

            SettingSection(
                title = "MWONEKANO",
                description = "Chagua mwonekano wa karatasi au wino, au uache programu ifuate mfumo wa simu yako.",
                rule = rule
            ) {
                ThemeMode.entries.forEach { mode ->
                    ThemeModeRow(label = mode.label, selected = themeMode == mode, accent = accent, onBg = onBg) {
                        onThemeModeChange(mode)
                    }
                }
            }

            SettingSection(
                title = "EPIFANIA",
                description = "Baadhi ya majimbo huadhimisha Epifania Januari 6 daima; mengine huihamishia Dominika iliyo karibu (Jan 2–8).",
                rule = rule
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("HAMISHIWA DOMINIKA", color = onBg, style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = region.epiphanyMode == EpiphanyMode.TRANSFERRED,
                        onCheckedChange = { checked ->
                            onRegionChange(region.copy(epiphanyMode = if (checked) EpiphanyMode.TRANSFERRED else EpiphanyMode.FIXED_JAN6))
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = accent, checkedTrackColor = accent.copy(alpha = 0.4f))
                    )
                }
            }

            SettingSection(
                title = "KUPAA KWA BWANA & FUNGU TAKATIFU",
                description = "Majimbo mengi huhamishia sikukuu hizi Dominika; machache huzishika Alhamisi kama ilivyo asili.",
                rule = rule
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("SHIKA ALHAMISI", color = onBg, style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = region.keepThursdaySolemnities,
                        onCheckedChange = { onRegionChange(region.copy(keepThursdaySolemnities = it)) },
                        colors = SwitchDefaults.colors(checkedThumbColor = accent, checkedTrackColor = accent.copy(alpha = 0.4f))
                    )
                }
            }

            Spacer(Modifier.height(28.dp))
            Text("MISALE YA WAUMINI · MASOMO YA KILA SIKU KWA KISWAHILI", style = MaterialTheme.typography.labelSmall, color = onBgDim)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ThemeModeRow(label: String, selected: Boolean, accent: Color, onBg: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick, colors = RadioButtonDefaults.colors(selectedColor = accent))
        Spacer(Modifier.width(8.dp))
        Text(label, color = onBg, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SettingSection(
    title: String,
    description: String,
    rule: Color,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(bottom = 22.dp)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(rule))
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(4.dp))
        Text(description, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        content()
    }
}
