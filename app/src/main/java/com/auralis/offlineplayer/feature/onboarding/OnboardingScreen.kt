package com.auralis.offlineplayer.feature.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.auralis.offlineplayer.core.designsystem.GlassCard
import com.auralis.offlineplayer.core.designsystem.LocalGlassTokens

@Composable
fun OnboardingScreen(
    onScanDeviceAudio: () -> Unit,
    onChooseFolders: () -> Unit,
    onContinueLimited: () -> Unit,
) {
    val tokens = LocalGlassTokens.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Auralis", style = MaterialTheme.typography.headlineMedium, color = tokens.textPrimary)
        Spacer(Modifier.height(6.dp))
        Text("Offline Hi-Fi Music Player", style = MaterialTheme.typography.titleMedium, color = tokens.accent)
        Spacer(Modifier.height(18.dp))

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Auralis plays audio files already stored on this phone.",
                    color = tokens.textPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "Scanning, artwork, and playlists stay on-device. No account, no cloud library, and no network access.",
                    color = tokens.textSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "MediaStore access and folder selection can expose different collections. Your music files stay read-only.",
                    color = tokens.textSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        Button(onClick = onScanDeviceAudio, modifier = Modifier.fillMaxWidth()) {
            Text("Scan device audio")
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = onChooseFolders, modifier = Modifier.fillMaxWidth()) {
            Text("Choose music folders")
        }
        Spacer(Modifier.height(10.dp))
        TextButton(onClick = onContinueLimited, modifier = Modifier.fillMaxWidth()) {
            Text("Decide later")
        }
    }
}
