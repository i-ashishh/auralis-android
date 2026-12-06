package com.auralis.offlineplayer.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.auralis.offlineplayer.core.model.AccentPalette
import com.auralis.offlineplayer.core.model.EqState
import com.auralis.offlineplayer.core.model.ReplayGainMode
import com.auralis.offlineplayer.core.model.ThemeMode
import com.auralis.offlineplayer.core.model.TransitionMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.auralisPrefs: DataStore<Preferences> by preferencesDataStore(
    name = "auralis_preferences",
)

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentPalette: AccentPalette = AccentPalette.SEA_GLASS,
    val reducedMotion: Boolean = false,
    val lowPerfGlass: Boolean = false,
    val transitionMode: TransitionMode = TransitionMode.GAPLESS_PURE,
    val crossfadeMs: Int = 2500,
    val playbackSpeed: Float = 1.0f,
    val recentSearches: List<String> = emptyList(),
    val eqState: EqState = EqState(),
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val onboardingCompleted = booleanPreferencesKey("onboarding_completed")
        val themeMode = stringPreferencesKey("theme_mode")
        val accentPalette = stringPreferencesKey("accent_palette")
        val reducedMotion = booleanPreferencesKey("reduced_motion")
        val lowPerfGlass = booleanPreferencesKey("low_perf_glass")
        val transitionMode = stringPreferencesKey("transition_mode")
        val crossfadeMs = intPreferencesKey("crossfade_ms")
        val playbackSpeed = floatPreferencesKey("playback_speed")
        val recentSearches = stringPreferencesKey("recent_searches")
        val eqEnabled = booleanPreferencesKey("eq_enabled")
        val eqPreampDb = floatPreferencesKey("eq_preamp_db")
        val eqBandsCsv = stringPreferencesKey("eq_bands_csv")
        val balance = floatPreferencesKey("balance")
        val monoAudio = booleanPreferencesKey("mono_audio")
        val replayGainMode = stringPreferencesKey("replay_gain_mode")
        val replayGainPreampDb = floatPreferencesKey("replay_gain_preamp_db")
        val limiterEnabled = booleanPreferencesKey("limiter_enabled")
    }

    val preferences: Flow<UserPreferences> = context.auralisPrefs.data.map { p ->
        val parsedBands = (p[Keys.eqBandsCsv] ?: "")
            .split(",")
            .mapNotNull { it.toFloatOrNull()?.coerceIn(-12f, 12f) }
            .takeIf { it.size == 5 }
            ?: listOf(0f, 0f, 0f, 0f, 0f)

        UserPreferences(
            onboardingCompleted = p[Keys.onboardingCompleted] ?: false,
            themeMode = parseEnum(p[Keys.themeMode], ThemeMode.DARK),
            accentPalette = parseEnum(p[Keys.accentPalette], AccentPalette.SEA_GLASS),
            reducedMotion = p[Keys.reducedMotion] ?: false,
            lowPerfGlass = p[Keys.lowPerfGlass] ?: false,
            transitionMode = parseEnum(p[Keys.transitionMode], TransitionMode.GAPLESS_PURE),
            crossfadeMs = (p[Keys.crossfadeMs] ?: 2500).coerceIn(0, 8000),
            playbackSpeed = (p[Keys.playbackSpeed] ?: 1.0f).coerceIn(0.5f, 2.0f),
            recentSearches = (p[Keys.recentSearches] ?: "")
                .split("\n")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .take(10),
            eqState = EqState(
                enabled = p[Keys.eqEnabled] ?: false,
                preampDb = (p[Keys.eqPreampDb] ?: 0f).coerceIn(-12f, 12f),
                bandLevelsDb = parsedBands,
                balance = (p[Keys.balance] ?: 0f).coerceIn(-1f, 1f),
                monoAudio = p[Keys.monoAudio] ?: false,
                replayGainMode = parseEnum(p[Keys.replayGainMode], ReplayGainMode.OFF),
                replayGainPreampDb = (p[Keys.replayGainPreampDb] ?: 0f).coerceIn(-12f, 12f),
                limiterEnabled = p[Keys.limiterEnabled] ?: true,
            ),
        )
    }

    suspend fun setOnboardingCompleted(done: Boolean) {
        context.auralisPrefs.edit { it[Keys.onboardingCompleted] = done }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.auralisPrefs.edit { it[Keys.themeMode] = mode.name }
    }

    suspend fun setAccentPalette(accent: AccentPalette) {
        context.auralisPrefs.edit { it[Keys.accentPalette] = accent.name }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.auralisPrefs.edit { it[Keys.reducedMotion] = enabled }
    }

    suspend fun setLowPerfGlass(enabled: Boolean) {
        context.auralisPrefs.edit { it[Keys.lowPerfGlass] = enabled }
    }

    suspend fun setTransitionMode(mode: TransitionMode) {
        context.auralisPrefs.edit { it[Keys.transitionMode] = mode.name }
    }

    suspend fun setCrossfadeMs(ms: Int) {
        context.auralisPrefs.edit { it[Keys.crossfadeMs] = ms.coerceIn(0, 8000) }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.auralisPrefs.edit { it[Keys.playbackSpeed] = speed.coerceIn(0.5f, 2.0f) }
    }

    suspend fun addRecentSearch(rawQuery: String) {
        val clean = rawQuery.replace('\n', ' ').trim().take(80)
        if (clean.isEmpty()) return
        context.auralisPrefs.edit { prefs ->
            val current = (prefs[Keys.recentSearches] ?: "")
                .split("\n")
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.equals(clean, ignoreCase = true) }
            prefs[Keys.recentSearches] = (listOf(clean) + current).take(10).joinToString("\n")
        }
    }

    suspend fun clearRecentSearches() {
        context.auralisPrefs.edit { it.remove(Keys.recentSearches) }
    }

    suspend fun enablePureBypass() {
        context.auralisPrefs.edit {
            it[Keys.eqEnabled] = false
            it[Keys.balance] = 0f
            it[Keys.monoAudio] = false
            it[Keys.replayGainMode] = ReplayGainMode.OFF.name
        }
    }

    suspend fun updateEq(eq: EqState) {
        context.auralisPrefs.edit {
            it[Keys.eqEnabled] = eq.enabled
            it[Keys.eqPreampDb] = eq.preampDb.coerceIn(-12f, 12f)
            it[Keys.eqBandsCsv] = eq.bandLevelsDb.take(5)
                .joinToString(",") { band -> band.coerceIn(-12f, 12f).toString() }
            it[Keys.balance] = eq.balance.coerceIn(-1f, 1f)
            it[Keys.monoAudio] = eq.monoAudio
            it[Keys.replayGainMode] = eq.replayGainMode.name
            it[Keys.replayGainPreampDb] = eq.replayGainPreampDb.coerceIn(-12f, 12f)
            it[Keys.limiterEnabled] = eq.limiterEnabled
        }
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T =
        raw?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: fallback
}
