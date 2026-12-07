package com.anchor.adhd.desktop.ui

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anchor.adhd.desktop.ai.DesktopRoutingSession
import com.anchor.adhd.desktop.ai.ResetType
import com.anchor.adhd.desktop.db.DesktopFunLink
import com.anchor.adhd.desktop.db.DesktopHarborState
import com.anchor.adhd.desktop.db.DesktopTask
import com.anchor.adhd.desktop.db.DesktopThoughtCaptureState
import com.anchor.adhd.domain.GroveLevel
import com.anchor.adhd.ui.components.AnchorListRow
import com.anchor.adhd.ui.components.AnchorQuietButton
import com.anchor.adhd.ui.components.AnchorSectionHeader
import com.anchor.adhd.ui.components.AnchorWeeklyTide
import com.anchor.adhd.ui.components.AnchorWell
import com.anchor.adhd.ui.components.HomeFocusPanel
import com.anchor.adhd.ui.components.HomeFocusStatus
import com.anchor.adhd.ui.components.WeeklyTideDay
import com.anchor.adhd.ui.theme.AnchorSpacing
import com.anchor.adhd.ui.theme.LocalAnchorTokens
import java.time.LocalTime

internal val HOME_TWO_COLUMN_BREAKPOINT = 860.dp

internal fun greetingForHour(hourOfDay: Int): String =
    when (hourOfDay) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }

internal fun formatHomeSummary(
    todaySessionCount: Int,
    todayFocusMinutes: Int,
    streakDays: Int,
): String {
    val safeSessions = todaySessionCount.coerceAtLeast(0)
    val safeMinutes = todayFocusMinutes.coerceAtLeast(0)
    val safeStreak = streakDays.coerceAtLeast(0)
    return when {
        safeSessions > 0 -> {
            val sessionWord = if (safeSessions == 1) "session" else "sessions"
            "$safeSessions $sessionWord today, $safeMinutes min focused"
        }
        safeMinutes > 0 -> "$safeMinutes min focused today"
        safeStreak > 0 -> "Ready for your first session today, $safeStreak-day streak"
        else -> "One small step at a time"
    }
}

/** Focus and capture stay near the top, with plans and statistics available below. */
@Composable
internal fun DesktopHomeDeck(
    routingSession: DesktopRoutingSession,
    canRunRouterAction: () -> Boolean,
    currentTask: DesktopTask?,
    tasks: List<DesktopTask>,
    funLinks: List<DesktopFunLink>,
    isFocusActive: Boolean,
    remainingSeconds: Int,
    durationMinutes: Int,
    todayFocusMinutes: Int,
    deflectedCount: Int,
    streakDays: Int,
    onStartFocus: () -> Unit,
    isWorkPhase: Boolean = true,
    hasOpenFocusSession: Boolean = false,
    onOpenDurationPicker: () -> Unit,
    onSelectDuration: (Int) -> Unit,
    thoughtCaptureState: DesktopThoughtCaptureState,
    onThoughtDraftChange: (String) -> Unit,
    onCaptureThought: () -> Unit,
    onMakeTaskNow: (Long) -> Unit,
    onToggleTaskCompleted: (Long) -> Unit,
    onNavigateToPlan: () -> Unit,
    onStartFocusWithTask: suspend (taskTitle: String, minutes: Int) -> Unit = { _, _ -> },
    onSaveTasksToInbox: suspend (key: String, tasks: List<String>) -> Unit = { _, _ -> },
    onApplyBlockerRule: suspend (target: String, enable: Boolean) -> Unit = { _, _ -> },
    onResetData: ((ResetType) -> Unit)? = null,
    onNavigateToSyllabus: (() -> Unit)? = null,
    harborState: DesktopHarborState = DesktopHarborState(),
    weeklyFocusDays: List<WeeklyTideDay> = emptyList(),
    weeklySessionCount: Int = 0,
    todaySessionCount: Int = 0,
    onBreakDownWithCaptain: ((String) -> Unit)? = null,
    onOpenCaptain: (() -> Unit)? = null,
    hourOfDay: Int = LocalTime.now().hour,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalAnchorTokens.current
    val effectiveStreak = if (streakDays > 0) streakDays else harborState.streakDays
    val stageLabel = GroveLevel.vitalityLabel(GroveLevel.vitalityStageForWeeklySessions(weeklySessionCount))
    val totalWeeklyMinutes = weeklyFocusDays.sumOf { it.minutes }.coerceAtLeast(todayFocusMinutes)
    val status = when {
        isFocusActive -> if (isWorkPhase) HomeFocusStatus.Focusing else HomeFocusStatus.OnBreak
        !isWorkPhase -> HomeFocusStatus.BreakPaused
        hasOpenFocusSession -> HomeFocusStatus.FocusPaused
        else -> HomeFocusStatus.Ready
    }
    val captainAction: (() -> Unit)? =
        when {
            currentTask != null && onBreakDownWithCaptain != null -> ({ onBreakDownWithCaptain(currentTask.title) })
            onOpenCaptain != null -> onOpenCaptain
            else -> null
        }

    var showCommands by rememberSaveable { mutableStateOf(false) }

    DesktopHomeLayout(
        modifier = modifier,
        header = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = greetingForHour(hourOfDay),
                    style = MaterialTheme.typography.headlineMedium,
                    color = tokens.ink,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = formatHomeSummary(todaySessionCount, todayFocusMinutes, effectiveStreak),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = tokens.muted,
                )
            }
        },
        focus = {
            HomeFocusPanel(
                status = status,
                taskTitle = currentTask?.title,
                taskNote = currentTask?.notes?.lineSequence()?.map(String::trim)?.firstOrNull(String::isNotEmpty),
                durationMinutes = durationMinutes,
                remainingSeconds = remainingSeconds,
                totalSeconds = durationMinutes * 60,
                onPrimaryAction = onStartFocus,
                onSelectDuration = onSelectDuration,
                onChooseCustomDuration = onOpenDurationPicker,
                secondaryActions = {
                    if (captainAction != null) {
                        AnchorQuietButton(
                            label = if (currentTask != null) "Break down task" else "Ask Captain",
                            onClick = captainAction,
                            outlined = false,
                            tint = tokens.beaconPlateCaptain,
                            leadingIcon = {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                        )
                    }
                },
            )
        },
        plan = {
            val pendingTasks = tasks.filterNot { it.isCompleted }
            val upcomingTasks = pendingTasks.filterNot { it.id == currentTask?.id }.take(3)
            val nextAfterSession = pendingTasks.firstOrNull()?.takeIf {
                status != HomeFocusStatus.Ready && it.id != currentTask?.id
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AnchorSectionHeader(
                    title = "Today's plan",
                    trailingLabel = "Open plan",
                    onTrailingClick = onNavigateToPlan,
                )

                if (upcomingTasks.isEmpty()) {
                    Text(
                        "No other tasks queued. Capture a thought or add a task in Plan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.muted,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        upcomingTasks.forEachIndexed { index, task ->
                            val noteLine =
                                task.notes
                                    .lineSequence()
                                    .map(String::trim)
                                    .firstOrNull { it.isNotEmpty() }
                            AnchorListRow(
                                title = task.title,
                                subtitle = noteLine,
                                trailingText = "${task.durationMinutes}m",
                                minHeight = 44.dp,
                                showDivider = index < upcomingTasks.lastIndex,
                                leading = {
                                    IconButton(
                                        onClick = { onToggleTaskCompleted(task.id) },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.RadioButtonUnchecked,
                                            contentDescription = "Complete ${task.title}",
                                            tint = tokens.muted,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                },
                                trailing = {
                                    if (task.id == nextAfterSession?.id) {
                                        Text("Next up", style = MaterialTheme.typography.labelMedium, color = tokens.primary)
                                    } else {
                                        AnchorQuietButton(
                                            label = "Make next",
                                            onClick = { onMakeTaskNow(task.id) },
                                            outlined = false,
                                            tint = tokens.primary,
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }
        },
        capture = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (showCommands) "Commands" else "Quick capture",
                        style = MaterialTheme.typography.titleSmall,
                        color = tokens.ink,
                        modifier = Modifier.semantics { heading() },
                    )
                    AnchorQuietButton(
                        label = if (showCommands) "Back to capture" else "Open commands",
                        onClick = { showCommands = !showCommands },
                        outlined = false,
                        tint = tokens.primary,
                    )
                }
                if (showCommands) {
                    DesktopSmartOmniBar(
                        routingSession = routingSession,
                        canRunAction = canRunRouterAction,
                        onStartFocusWithTask = onStartFocusWithTask,
                        onSaveTasksToInbox = onSaveTasksToInbox,
                        onApplyBlockerRule = onApplyBlockerRule,
                        onResetData = onResetData,
                        onNavigateToSyllabus = onNavigateToSyllabus,
                    )
                } else {
                    AnchorWell(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = thoughtCaptureState.draft,
                                onValueChange = onThoughtDraftChange,
                                readOnly = thoughtCaptureState.isSaving,
                                placeholder = {
                                    Text(
                                        text = "Add a task…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tokens.muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier.weight(1f).semantics { contentDescription = "Task to capture" },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium,
                                colors =
                                    OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = tokens.primary,
                                        unfocusedBorderColor = tokens.fieldEdge,
                                        focusedTextColor = tokens.ink,
                                        unfocusedTextColor = tokens.ink,
                                        focusedContainerColor = tokens.surface,
                                        unfocusedContainerColor = tokens.surface,
                                        cursorColor = tokens.primary,
                                    ),
                                shape = RoundedCornerShape(AnchorSpacing.radiusChip),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { onCaptureThought() }),
                            )

                            AnchorQuietButton(
                                label = if (thoughtCaptureState.isSaving) "Saving…" else "Add task",
                                onClick = onCaptureThought,
                                outlined = true,
                                tint = tokens.ink,
                                enabled = !thoughtCaptureState.isSaving && thoughtCaptureState.draft.isNotBlank(),
                                leadingIcon = {
                                    if (thoughtCaptureState.isSaving) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp,
                                            color = tokens.primary,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                },
                            )
                        }

                        thoughtCaptureState.feedback?.let { feedback ->
                            Text(
                                text = feedback,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (thoughtCaptureState.isError) tokens.clayRose else tokens.sage,
                            )
                        }
                    }
                }
            }
        },
        support = {
            Column(verticalArrangement = Arrangement.spacedBy(AnchorSpacing.sectionGap)) {
                AnchorWeeklyTide(
                    days = weeklyFocusDays,
                    stageLabel = stageLabel,
                    totalMinutes = totalWeeklyMinutes,
                    todayMinutes = todayFocusMinutes,
                    deflectedCount = deflectedCount,
                )

                if (funLinks.isNotEmpty()) {
                    DesktopFunLinks(links = funLinks)
                }
            }
        },
    )
}

/** Scroll the entire deck, including expanded router results, without nested scroll regions. */
@Composable
private fun DesktopHomeLayout(
    modifier: Modifier,
    header: @Composable () -> Unit,
    focus: @Composable () -> Unit,
    plan: @Composable () -> Unit,
    capture: @Composable () -> Unit,
    support: @Composable () -> Unit,
) {
    val scroll = rememberScrollState()
    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = maxWidth >= HOME_TWO_COLUMN_BREAKPOINT
        val horizontalPadding = if (wide) AnchorSpacing.screenHorizontalDesktop else 16.dp
        val verticalPadding = if (wide) 20.dp else 14.dp
        Box(Modifier.fillMaxSize().padding(horizontal = horizontalPadding, vertical = verticalPadding)) {
            Column(
                Modifier.fillMaxSize().verticalScroll(scroll).padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(AnchorSpacing.sectionGap),
            ) {
                header()
                if (wide) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        Column(Modifier.weight(1.18f), verticalArrangement = Arrangement.spacedBy(AnchorSpacing.sectionGap)) {
                            focus()
                            plan()
                        }
                        Column(Modifier.weight(0.82f), verticalArrangement = Arrangement.spacedBy(AnchorSpacing.sectionGap)) {
                            capture()
                            support()
                        }
                    }
                } else {
                    focus()
                    capture()
                    plan()
                    support()
                }
            }
            VerticalScrollbar(
                adapter = rememberScrollbarAdapter(scroll),
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
            )
        }
    }
}
