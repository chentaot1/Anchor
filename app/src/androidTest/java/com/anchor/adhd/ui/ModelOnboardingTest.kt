package com.anchor.adhd.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.anchor.adhd.ai.ModelDownloadManager
import com.anchor.adhd.ui.chat.CaptainChatSetup
import com.anchor.adhd.ui.onboarding.ModelOnboardingScreen
import com.anchor.adhd.ui.theme.AnchorTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ModelOnboardingTest {
    @get:Rule val compose = createComposeRule()

    @Test fun getStartedOpensAnchorWithoutADownloadPrompt() {
        var starts = 0
        compose.setContent {
            AnchorTheme {
                ModelOnboardingScreen(
                    syllabusEnabled = true,
                    onSyllabusEnabledChange = {},
                    onContinue = { starts++ },
                )
            }
        }

        compose.onNodeWithText("Student mode").assertIsOn()
        compose.onNodeWithText("Get started").performScrollTo().assertIsEnabled().performClick()
        assertEquals(1, starts)
        assertEquals(0, compose.onAllNodesWithText("Download Captain", substring = true).fetchSemanticsNodes().size)
    }

    @Test fun studentModeCanBeTurnedOffBeforeContinuing() {
        var syllabusEnabled by mutableStateOf(true)
        var continuedWithSyllabus: Boolean? = null
        compose.setContent {
            AnchorTheme {
                ModelOnboardingScreen(
                    syllabusEnabled = syllabusEnabled,
                    onSyllabusEnabledChange = { syllabusEnabled = it },
                    onContinue = { continuedWithSyllabus = syllabusEnabled },
                )
            }
        }

        compose.onNodeWithText("Student mode").assertIsOn().performClick().assertIsOff()
        compose.onNodeWithText("Get started").performScrollTo().performClick()
        assertEquals(false, continuedWithSyllabus)
    }

    @Test fun chatDownloadRequiresConfirmation() {
        var downloads = 0
        compose.setContent {
            AnchorTheme {
                CaptainChatSetup(
                    sizeLabel = "72 MB",
                    progress = ModelDownloadManager.Progress(0, 0, false),
                    hasSpace = { true },
                    onDownload = { downloads++ },
                    onPause = {},
                )
            }
        }

        compose.onNodeWithText("Set up offline chat").performClick()
        assertEquals(0, downloads)
        compose.onNodeWithText("Not now").performClick()
        assertEquals(0, downloads)
        compose.onNodeWithText("Set up offline chat").performClick()
        compose.onNodeWithText("Download Captain").performClick()
        assertEquals(1, downloads)
    }
}
