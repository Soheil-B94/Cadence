package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.SoundProfile
import com.example.model.TempoConstants
import com.example.model.TimeSignature
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.metronomeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cadence_preferences"
)

data class SavedMetronomeSettings(
    val bpm: Int = TempoConstants.DEFAULT_BPM,
    val timeSignature: TimeSignature = TimeSignature.FOUR_FOUR,
    val groupingIndex: Int = 0,
    val soundProfile: SoundProfile = SoundProfile.WOODBLOCK,
    val visualFlashEnabled: Boolean = true,
    val cameraFlashEnabled: Boolean = false,
    val hapticEnabled: Boolean = false
)

interface MetronomePreferences {
    val settings: Flow<SavedMetronomeSettings>
    suspend fun saveBpm(bpm: Int)
    suspend fun saveTimeSignature(timeSignature: TimeSignature, groupingIndex: Int)
    suspend fun saveSoundProfile(profile: SoundProfile)
    suspend fun saveVisualFlash(enabled: Boolean)
    suspend fun saveCameraFlash(enabled: Boolean)
    suspend fun saveHaptic(enabled: Boolean)
}

class MetronomePreferencesRepository(
    private val context: Context
) : MetronomePreferences {

    private object Keys {
        val BPM = intPreferencesKey("bpm")
        val TIME_SIGNATURE = stringPreferencesKey("time_signature")
        val GROUPING_INDEX = intPreferencesKey("grouping_index")
        val SOUND_PROFILE = stringPreferencesKey("sound_profile")
        val VISUAL_FLASH = booleanPreferencesKey("visual_flash")
        val CAMERA_FLASH = booleanPreferencesKey("camera_flash")
        val HAPTIC = booleanPreferencesKey("haptic")
    }

    override val settings: Flow<SavedMetronomeSettings> = context.metronomeDataStore.data.map { prefs ->
        val tsName = prefs[Keys.TIME_SIGNATURE]
        val ts = TimeSignature.entries.firstOrNull { it.name == tsName } ?: TimeSignature.FOUR_FOUR
        val rawGrouping = prefs[Keys.GROUPING_INDEX] ?: 0
        val groupingIndex = rawGrouping.coerceIn(0, ts.groupings.lastIndex)

        val profileName = prefs[Keys.SOUND_PROFILE]
        val profile = SoundProfile.entries.firstOrNull { it.name == profileName } ?: SoundProfile.WOODBLOCK

        SavedMetronomeSettings(
            bpm = (prefs[Keys.BPM] ?: TempoConstants.DEFAULT_BPM)
                .coerceIn(TempoConstants.MIN_BPM, TempoConstants.MAX_BPM),
            timeSignature = ts,
            groupingIndex = groupingIndex,
            soundProfile = profile,
            visualFlashEnabled = prefs[Keys.VISUAL_FLASH] ?: true,
            cameraFlashEnabled = prefs[Keys.CAMERA_FLASH] ?: false,
            hapticEnabled = prefs[Keys.HAPTIC] ?: false
        )
    }

    override suspend fun saveBpm(bpm: Int) {
        context.metronomeDataStore.edit { prefs ->
            prefs[Keys.BPM] = bpm.coerceIn(TempoConstants.MIN_BPM, TempoConstants.MAX_BPM)
        }
    }

    override suspend fun saveTimeSignature(timeSignature: TimeSignature, groupingIndex: Int) {
        context.metronomeDataStore.edit { prefs ->
            prefs[Keys.TIME_SIGNATURE] = timeSignature.name
            prefs[Keys.GROUPING_INDEX] = groupingIndex.coerceIn(0, timeSignature.groupings.lastIndex)
        }
    }

    override suspend fun saveSoundProfile(profile: SoundProfile) {
        context.metronomeDataStore.edit { prefs ->
            prefs[Keys.SOUND_PROFILE] = profile.name
        }
    }

    override suspend fun saveVisualFlash(enabled: Boolean) {
        context.metronomeDataStore.edit { prefs ->
            prefs[Keys.VISUAL_FLASH] = enabled
        }
    }

    override suspend fun saveCameraFlash(enabled: Boolean) {
        context.metronomeDataStore.edit { prefs ->
            prefs[Keys.CAMERA_FLASH] = enabled
        }
    }

    override suspend fun saveHaptic(enabled: Boolean) {
        context.metronomeDataStore.edit { prefs ->
            prefs[Keys.HAPTIC] = enabled
        }
    }
}
