package com.anchor.adhd.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.anchor.adhd.ai.ModelDownloadManager
import com.anchor.adhd.domain.AppearanceMode
import com.anchor.adhd.ui.onboarding.ModelOnboardingScreen
import com.anchor.adhd.ui.theme.AnchorTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ModelOnboardingTest {
    @get:Rule val compose = createComposeRule()

    @Test fun choosingSunsetUpdatesTheSelectedAppearance() {
        var appearanceMode by mutableStateOf(AppearanceMode.SYSTEM)
        compose.setContent {
            AnchorTheme(palette = appearanceMode.resolvePalette(systemDark = false)) {
                ModelOnboardingScreen(
                    sizeLabel = "1.2 GB",
                    progress = ModelDownloadManager.Progress(0, 0, false),
                    installed = false,
                    runtimeAvailable = true,
                    enoughSpace = true,
                    appearanceMode = appearanceMode,
                    onAppearanceModeChange = { appearanceMode = it },
                    syllabusEnabled = true,
                    onSyllabusEnabledChange = {},
                    onDownload = {},
                    onPause = {},
                    onContinue = {},
                )
            }
        }

        compose.onNodeWithText("System").assertIsSelected()
        compose.onNodeWithText("Sunset Harbor").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithText("System").assertIsNotSelected()
    }

    @Test fun studentModeCanBeTurnedOffBeforeContinuing() {
        var syllabusEnabled by mutableStateOf(true)
        var continuedWithSyllabus: Boolean? = null
        compose.setContent {
            AnchorTheme {
                ModelOnboardingScreen(
                    sizeLabel = "1.2 GB",
                    progress = ModelDownloadManager.Progress(0, 0, false),
                    installed = false,
                    runtimeAvailable = true,
                    enoughSpace = true,
                    appearanceMode = AppearanceMode.SYSTEM,
                    onAppearanceModeChange = {},
                    syllabusEnabled = syllabusEnabled,
                    onSyllabusEnabledChange = { syllabusEnabled = it },
                    onDownload = {},
                    onPause = {},
                    onContinue = { continuedWithSyllabus = syllabusEnabled },
                )
            }
        }

        val studentMode = compose.onNodeWithText("Student mode")
        studentMode.performScrollTo().assertIsOn().performClick().assertIsOff()
        compose.onNodeWithText("Skip for now").performScrollTo().performClick()
        assertEquals(false, continuedWithSyllabus)
    }

    @Test fun skipDoesNotDownload() {
        var downloads = 0
        var continued = 0
        compose.setContent {
            AnchorTheme {
                ModelOnboardingScreen("1.2 GB", ModelDownloadManager.Progress(0, 0, false),
                    installed = false, runtimeAvailable = true, enoughSpace = true,
                    appearanceMode = AppearanceMode.SYSTEM, onAppearanceModeChange = {},
                    syllabusEnabled = true, onSyllabusEnabledChange = {},
                    onDownload = { downloads++ }, onPause = {}, onContinue = { continued++ })
            }
        }
        compose.onNodeWithText("Download Captain (1.2 GB)").performScrollTo().assertIsEnabled()
        assertEquals(0, downloads)
        compose.onNodeWithText("Skip for now").performScrollTo().assertIsEnabled().performClick()
        assertEquals(1, continued)
        assertEquals(0, downloads)
    }

    @Test fun downloadRequiresAClickAndCanContinue() {
        var downloads = 0
        compose.setContent {
            AnchorTheme {
                ModelOnboardingScreen("1.2 GB", ModelDownloadManager.Progress(0, 0, false),
                    installed = false, runtimeAvailable = true, enoughSpace = true,
                    appearanceMode = AppearanceMode.SYSTEM, onAppearanceModeChange = {},
                    syllabusEnabled = true, onSyllabusEnabledChange = {},
                    onDownload = { downloads++ }, onPause = {}, onContinue = {})
            }
        }
        compose.onNodeWithText("Download Captain (1.2 GB)").performScrollTo().performClick()
        assertEquals(1, downloads)
    }
}
