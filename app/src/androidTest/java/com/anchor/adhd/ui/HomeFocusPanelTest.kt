package com.anchor.adhd.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.anchor.adhd.ui.components.HomeFocusPanel
import com.anchor.adhd.ui.components.HomeFocusStatus
import com.anchor.adhd.ui.theme.AnchorTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class HomeFocusPanelTest {
    @get:Rule val compose = createComposeRule()

    @Test fun choosingDurationWaitsForStart() {
        var startedMinutes: Int? = null
        compose.setContent {
            AnchorTheme {
                var minutes by remember { mutableIntStateOf(25) }
                HomeFocusPanel(
                    status = HomeFocusStatus.Ready,
                    taskTitle = "Review notes",
                    taskNote = null,
                    durationMinutes = minutes,
                    remainingSeconds = 0,
                    totalSeconds = 0,
                    onPrimaryAction = { startedMinutes = minutes },
                    onSelectDuration = { minutes = it },
                    onChooseCustomDuration = {},
                )
            }
        }

        compose.onNodeWithText("15 min").performClick().assertIsSelected()
        assertNull(startedMinutes)
        compose.onNodeWithText("Start 15 min focus").performClick()
        assertEquals(15, startedMinutes)
    }

    @Test fun liveSessionKeepsTimerActionAndHidesNewSessionControls() {
        var opened = 0
        compose.setContent {
            AnchorTheme {
                HomeFocusPanel(
                    status = HomeFocusStatus.Focusing,
                    taskTitle = "Review notes",
                    taskNote = null,
                    durationMinutes = 25,
                    remainingSeconds = 100,
                    totalSeconds = 1_500,
                    onPrimaryAction = { opened++ },
                    onSelectDuration = { error("Active session must not offer a preset") },
                    onChooseCustomDuration = { error("Active session must not open the duration picker") },
                    secondaryActions = { Text("Mark done") },
                )
            }
        }

        compose.onNodeWithText("Review notes").assertExists()
        compose.onNodeWithText("01:40").assertExists()
        compose.onNodeWithText("Focus length").assertDoesNotExist()
        compose.onNodeWithText("Mark done").assertDoesNotExist()
        compose.onNodeWithText("Open focus timer").performClick()
        assertEquals(1, opened)
    }
}
