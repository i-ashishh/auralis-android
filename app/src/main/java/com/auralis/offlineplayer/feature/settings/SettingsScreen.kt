package com.auralis.offlineplayer.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.auralis.offlineplayer.BuildConfig
import com.auralis.offlineplayer.R
import com.auralis.offlineplayer.core.datastore.UserPreferences
import com.auralis.offlineplayer.core.designsystem.GlassCard
import com.auralis.offlineplayer.core.designsystem.GlassSlider
import com.auralis.offlineplayer.core.designsystem.LocalGlassTokens
import com.auralis.offlineplayer.core.model.EqState
import com.auralis.offlineplayer.core.model.FolderRule
import com.auralis.offlineplayer.core.model.ReplayGainMode
import com.auralis.offlineplayer.core.model.ThemeMode
import com.auralis.offlineplayer.core.model.TransitionMode

@Composable
fun SettingsScreen(
    prefs: UserPreferences,
    folderRules: List<FolderRule>,
    onThemeMode: (ThemeMode) -> Unit,
    onReducedMotion: (Boolean) -> Unit,
    onLowPerfGlass: (Boolean) -> Unit,
    onTransitionMode: (TransitionMode) -> Unit,
    onCrossfadeMs: (Int) -> Unit,
    onUpdateEq: (EqState) -> Unit,
    onPureBypass: () -> Unit,
    onPickFolder: () -> Unit,
    onToggleFolderExcluded: (FolderRule) -> Unit,
    onRemoveFolderRule: (FolderRule) -> Unit,
    onRescan: () -> Unit,
) {
    val tokens = LocalGlassTokens.current
    val eq = prefs.eqState

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium, color = tokens.textPrimary)

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Appearance", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = prefs.themeMode == mode,
                            onClick = { onThemeMode(mode) },
                            label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }
                ToggleRow("Reduced motion", prefs.reducedMotion, onReducedMotion)
                ToggleRow("Solid surfaces (low-power glass fallback)", prefs.lowPerfGlass, onLowPerfGlass)
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Playback & DSP", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = prefs.transitionMode == TransitionMode.GAPLESS_PURE,
                        onClick = { onTransitionMode(TransitionMode.GAPLESS_PURE) },
                        label = { Text("Gapless album") },
                    )
                    FilterChip(
                        selected = prefs.transitionMode == TransitionMode.CROSSFADE,
                        onClick = { onTransitionMode(TransitionMode.CROSSFADE) },
                        label = { Text("Crossfade") },
                    )
                }
                if (prefs.transitionMode == TransitionMode.CROSSFADE) {
                    Text(
                        "Crossfade window: ${prefs.crossfadeMs} ms",
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.textSecondary,
                    )
                    GlassSlider(
                        value = prefs.crossfadeMs.toFloat(),
                        valueRange = 500f..8000f,
                        onValueChange = { onCrossfadeMs(it.toInt()) },
                    )
                } else {
                    Text(
                        "Gapless mode supersedes crossfade so consecutive album tracks stay intact.",
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.textSecondary,
                    )
                }

                ToggleRow("Session equalizer", eq.enabled) { onUpdateEq(eq.copy(enabled = it)) }
                Text("Preamp: ${"%.1f".format(eq.preampDb)} dB", color = tokens.textSecondary, style = MaterialTheme.typography.labelMedium)
                GlassSlider(
                    value = eq.preampDb,
                    valueRange = -12f..12f,
                    onValueChange = { onUpdateEq(eq.copy(preampDb = it)) },
                )
                Text("Balance: ${"%.2f".format(eq.balance)}", color = tokens.textSecondary, style = MaterialTheme.typography.labelMedium)
                GlassSlider(
                    value = eq.balance,
                    valueRange = -1f..1f,
                    onValueChange = { onUpdateEq(eq.copy(balance = it)) },
                )
                ToggleRow("Mono audio", eq.monoAudio) { onUpdateEq(eq.copy(monoAudio = it)) }
                ToggleRow("Soft clipping limiter", eq.limiterEnabled) { onUpdateEq(eq.copy(limiterEnabled = it)) }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReplayGainMode.entries.forEach { mode ->
                        FilterChip(
                            selected = eq.replayGainMode == mode,
                            onClick = { onUpdateEq(eq.copy(replayGainMode = mode)) },
                            label = { Text("RG ${mode.label}") },
                        )
                    }
                }
                OutlinedButton(onClick = onPureBypass) {
                    Text("Pure / DSP off")
                }
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Library & folders", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onPickFolder) { Text("Add folder") }
                    OutlinedButton(onClick = onRescan) { Text("Rescan") }
                }
                folderRules.forEach { rule ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rule.displayName, color = tokens.textPrimary)
                            val status = when {
                                !rule.isAccessible -> "Access revoked — reselect folder"
                                rule.isExcluded -> "Excluded"
                                else -> "Included"
                            }
                            Text(
                                status,
                                color = if (rule.isAccessible) tokens.textSecondary else tokens.warning,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                        TextButton(onClick = { onToggleFolderExcluded(rule) }) {
                            Text(if (rule.isExcluded) "Include" else "Exclude")
                        }
                        TextButton(onClick = { onRemoveFolderRule(rule) }) {
                            Text("Remove")
                        }
                    }
                }
                Text(
                    stringResource(R.string.privacy_summary),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary,
                )
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("About", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                Text(
                    "Auralis ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.textSecondary,
                )
                Text(
                    stringResource(R.string.about_crafted_line),
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.accent,
                )
                Text(
                    stringResource(R.string.about_author_line),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textPrimary,
                )
                Text(
                    stringResource(R.string.about_email_line),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary,
                )
                Text(
                    stringResource(R.string.about_github_line),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val tokens = LocalGlassTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = tokens.textPrimary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
