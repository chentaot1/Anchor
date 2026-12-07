package com.anchor.adhd.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anchor.adhd.ui.theme.AnchorSpacing
import com.anchor.adhd.ui.theme.LocalAnchorTokens

enum class HomeFocusStatus(val label: String, val action: String) {
    Ready("Next action", "Start focus"),
    Focusing("Focus in progress", "Open focus timer"),
    FocusPaused("Focus paused", "Resume focus"),
    OnBreak("Break in progress", "Open break timer"),
    BreakPaused("Break paused", "Resume break"),
}

/** The Home timer uses the same order on both clients: task, duration, then start. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeFocusPanel(
    status: HomeFocusStatus,
    taskTitle: String?,
    taskNote: String?,
    durationMinutes: Int,
    remainingSeconds: Int,
    totalSeconds: Int,
    onPrimaryAction: () -> Unit,
    onSelectDuration: (Int) -> Unit,
    onChooseCustomDuration: () -> Unit,
    secondaryActions: @Composable () -> Unit = {},
) {
    val tokens = LocalAnchorTokens.current
    val ready = status == HomeFocusStatus.Ready
    val onBreak = status == HomeFocusStatus.OnBreak || status == HomeFocusStatus.BreakPaused
    val accent = if (onBreak) tokens.sage else tokens.beaconPlateCta
    val presets = listOf(3, 15, 25, 50)
    val title = when {
        onBreak -> "Take a break"
        taskTitle != null -> taskTitle
        ready -> "Ready to focus"
        else -> "Focus session"
    }

    AnchorBeaconPlate(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(status.label, style = MaterialTheme.typography.labelLarge, color = accent)
        Text(
            title,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            color = tokens.beaconPlateInk,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        val note = if (ready && taskTitle == null) "Set a timer now, or capture a task first." else taskNote
        if (!onBreak && !note.isNullOrBlank()) {
            Text(
                note,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.beaconPlateInk2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (ready) {
            Text("Focus length", style = MaterialTheme.typography.labelMedium, color = tokens.beaconPlateInk2)
            FlowRow(
                modifier = Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                presets.forEach { minutes ->
                    val selected = minutes == durationMinutes
                    val shape = RoundedCornerShape(AnchorSpacing.radiusChip)
                    Surface(
                        modifier = Modifier.clip(shape).selectable(selected, role = Role.RadioButton) {
                            onSelectDuration(minutes)
                        },
                        shape = shape,
                        color = if (selected) tokens.beaconPlateInk else tokens.beaconPlatePill,
                        contentColor = if (selected) tokens.beaconPlate else tokens.beaconPlateInk,
                        border = BorderStroke(1.dp, tokens.beaconPlateBorder),
                    ) {
                        Text(
                            "$minutes min",
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp).padding(horizontal = 10.dp, vertical = 13.dp),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                AnchorQuietButton(
                    label = if (durationMinutes in presets) "Custom" else "Custom · $durationMinutes min",
                    onClick = onChooseCustomDuration,
                    tint = tokens.beaconPlateInk,
                    outlined = false,
                )
            }
        } else {
            val remaining = remainingSeconds.coerceAtLeast(0)
            val time = "${(remaining / 60).toString().padStart(2, '0')}:${(remaining % 60).toString().padStart(2, '0')}"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Time remaining", color = tokens.beaconPlateInk2, style = MaterialTheme.typography.bodySmall)
                Text(time, color = tokens.beaconPlateInk, style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"))
            }
            LinearProgressIndicator(
                progress = { (1f - remaining.toFloat() / totalSeconds.coerceAtLeast(1)).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(AnchorSpacing.radiusPill)),
                color = accent,
                trackColor = tokens.beaconPlatePill,
            )
        }

        HarborCtaButton(
            onClick = onPrimaryAction,
            onBeaconPlate = true,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text(if (ready) "Start $durationMinutes min focus" else status.action)
        }
        if (ready) secondaryActions()
    }
}
