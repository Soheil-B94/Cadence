package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.model.TimeSignature
import com.example.ui.MetronomeScreen
import com.example.ui.MetronomeUiState
import com.example.ui.theme.CadenceTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class MetronomeScreenRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `all six time signatures, camera flash toggle, and 500 bpm render and respond`() {
        var currentState = MetronomeUiState(
            bpm = 500,
            timeSignature = TimeSignature.FOUR_FOUR,
            beatAccents = TimeSignature.FOUR_FOUR.groupings[0].pattern
        )

        composeTestRule.setContent {
            CadenceTheme(darkTheme = true) {
                MetronomeScreen(
                    uiState = currentState,
                    onTogglePlayPause = {},
                    onBpmChange = { currentState = currentState.copy(bpm = it) },
                    onNudgeBpm = { currentState = currentState.copy(bpm = currentState.bpm + it) },
                    onSelectTimeSignature = { ts ->
                        currentState = currentState.copy(
                            timeSignature = ts,
                            beatAccents = ts.groupings[0].pattern
                        )
                    },
                    onCycleGrouping = {},
                    onCycleBeatAccent = {},
                    onTapTempo = {},
                    onSelectSoundProfile = {},
                    onToggleVisualFlash = {},
                    onToggleCameraFlash = {
                        currentState = currentState.copy(cameraFlashEnabled = !currentState.cameraFlashEnabled)
                    },
                    onToggleHaptic = {}
                )
            }
        }

        composeTestRule.waitForIdle()

        // Verify all 6 time signatures exist
        listOf("2_4", "3_4", "4_4", "5_8", "6_8", "7_8").forEach { tagSuffix ->
            composeTestRule.onNodeWithTag("time_sig_$tagSuffix").assertIsDisplayed()
        }

        // Verify 500 BPM readout, camera flash toggle, slider, and transport controls
        composeTestRule.onNodeWithTag("bpm_readout").assertTextEquals("500")
        composeTestRule.onNodeWithTag("toggle_camera_flash").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(currentState.cameraFlashEnabled)

        composeTestRule.onNodeWithTag("tempo_slider").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("play_pause_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("tap_tempo_button").performScrollTo().assertIsDisplayed()

        // Tap 7/8 time signature and verify callback
        composeTestRule.onNodeWithTag("time_sig_7_8").performClick()
        composeTestRule.waitForIdle()
        assertEquals(TimeSignature.SEVEN_EIGHT, currentState.timeSignature)
        assertEquals(7, currentState.beatAccents.size)
    }

    @Test
    fun `seven eight mode displays seven visual beat indicator pads`() {
        composeTestRule.setContent {
            CadenceTheme(darkTheme = true) {
                MetronomeScreen(
                    uiState = MetronomeUiState(
                        bpm = 132,
                        timeSignature = TimeSignature.SEVEN_EIGHT,
                        beatAccents = TimeSignature.SEVEN_EIGHT.groupings[0].pattern
                    ),
                    onTogglePlayPause = {},
                    onBpmChange = {},
                    onNudgeBpm = {},
                    onSelectTimeSignature = {},
                    onCycleGrouping = {},
                    onCycleBeatAccent = {},
                    onTapTempo = {},
                    onSelectSoundProfile = {},
                    onToggleVisualFlash = {},
                    onToggleCameraFlash = {},
                    onToggleHaptic = {}
                )
            }
        }

        composeTestRule.waitForIdle()

        for (beat in 1..7) {
            composeTestRule.onNodeWithTag("beat_indicator_$beat").assertIsDisplayed()
        }
    }
}
