package com.willykez.misale.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.willykez.misale.ui.theme.MisaleTextStyles

/** The branded top bar shown on Mwanzo & Kalenda ("hamburger + wordmark + profile"). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MisaleBrandTopBar(title: String = "Misale Ya Kila Siku") {
    TopAppBar(
        title = {
            Text(
                text = title,
                style = MisaleTextStyles.headlineLgMobile,
                color = MaterialTheme.colorScheme.primary,
            )
        },
        navigationIcon = {
            IconButton(onClick = { /* drawer: reserved for future settings/about menu */ }) {
                Icon(Icons.Filled.Menu, contentDescription = "Menyu")
            }
        },
        actions = {
            IconButton(onClick = { /* profile: reserved for a future account/settings screen */ }) {
                Icon(Icons.Filled.AccountCircle, contentDescription = "Wasifu")
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
    )
}

/** The back/settings/sound top bar shown on the readings screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MisaleDetailTopBar(
    title: String,
    onBack: () -> Unit,
) {
    TopAppBar(
        title = {
            Text(title, style = MisaleTextStyles.headlineLgMobile, color = MaterialTheme.colorScheme.primary)
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Rudi Nyuma")
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
    )
}

/** Small "● Kijani" style chip showing the day's liturgical color. */
@Composable
fun LiturgicalColorChip(colorHex: Color, label: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .background(colorHex, CircleShape)
        )
        androidx.compose.foundation.layout.Spacer(modifier = Modifier.size(8.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
