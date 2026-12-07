package com.anchor.adhd.ui.grove

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anchor.adhd.data.model.CheckInTag
import com.anchor.adhd.data.model.EnergyLevel
import com.anchor.adhd.domain.CheckInCodec
import com.anchor.adhd.domain.GroveLevel
import com.anchor.adhd.service.FocusTimerState
import com.anchor.adhd.ui.components.AnchorChip
import com.anchor.adhd.ui.components.AnchorHairline
import com.anchor.adhd.ui.components.AnchorListRow
import com.anchor.adhd.ui.components.AnchorQuietButton
import com.anchor.adhd.ui.components.AnchorSectionHeader
import com.anchor.adhd.ui.components.AnchorTodayTideStrip
import com.anchor.adhd.ui.components.AnchorWell
import com.anchor.adhd.ui.components.CelebrationEffect
import com.anchor.adhd.ui.components.CustomDurationDialog
import com.anchor.adhd.ui.components.HarborEmptyState
import com.anchor.adhd.ui.components.HomeFocusPanel
import com.anchor.adhd.ui.components.HomeFocusStatus
import com.anchor.adhd.ui.copy.AppCopy
import com.anchor.adhd.ui.theme.AnchorSpacing
import com.anchor.adhd.ui.theme.LocalAnchorTokens
import com.anchor.adhd.ui.vm.AnchorViewModel
import java.time.LocalTime

private fun homeGreetingForHour(hourOfDay: Int): String =
    when (hourOfDay) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }

private fun formatAndroidHomeSummary(sessionsToday: Int, minutesToday: Int): String {
    val safeSessions = sessionsToday.coerceAtLeast(0)
    val safeMinutes = minutesToday.coerceAtLeast(0)
    return when {
        safeSessions > 0 -> {
            val word = if (safeSessions == 1) "session" else "sessions"
            "$safeSessions $word today, $safeMinutes min focused"
        }
        safeMinutes > 0 -> "$safeMinutes min focused today"
        else -> "One small step at a time"
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun GroveHomeScreen(
    vm: AnchorViewModel,
    modifier: Modifier = Modifier,
    onOpenSettings: () -> Unit = {},
    onOpenInbox: () -> Unit = {},
    onOpenChat: () -> Unit = {},
    onPanicDump: () -> Unit = onOpenChat,
    onOpenThink: () -> Unit = onOpenChat
) {
    val tokens = LocalAnchorTokens.current
    val weekly by vm.weeklySummary.collectAsState()
    val focusCountToday by vm.focusCountToday.collectAsState()
    val todayFocusMinutes by vm.todayFocusMinutes.collectAsState()
    val now by vm.nowTask.collectAsState()
    val later by vm.laterToday.collectAsState()
    val replan by vm.replanWithTasks.collectAsState()
    val dueSoon by vm.assignmentsDueSoon.collectAsState()
    val dailyStrategy by vm.dailyStrategyCard.collectAsState()
    val energy by vm.energy.collectAsState()
    val checkInTags by vm.checkInTags.collectAsState()
    val workload by vm.workload.collectAsState()
    val focusDurations by vm.focusDurations.collectAsState()
    val timerState by vm.timerState.collectAsState()

    var showAllLater by rememberSaveable { mutableStateOf(false) }
    var showCelebration by remember { mutableStateOf(false) }
    var showCustomDurationDialog by remember { mutableStateOf(false) }
    var selectedWorkMinutes by rememberSaveable(focusDurations.first) { mutableIntStateOf(focusDurations.first) }

    val vitalityStage = GroveLevel.vitalityStageForWeeklySessions(weekly.focusSessions)
    val stageLabel = GroveLevel.vitalityLabel(vitalityStage)
    val greeting = remember { homeGreetingForHour(LocalTime.now().hour) }
    val status = when (timerState.phase) {
        FocusTimerState.Phase.IDLE -> HomeFocusStatus.Ready
        FocusTimerState.Phase.WORK -> HomeFocusStatus.Focusing
        FocusTimerState.Phase.BREAK -> HomeFocusStatus.OnBreak
    }
    val ready = status == HomeFocusStatus.Ready
    val displayedTask = now.task?.takeIf { ready || it.id == timerState.taskId }
    val queuedTasks = if (ready) later else later.filterNot { it.id == timerState.taskId }

    LaunchedEffect(Unit) {
        vm.openMorningRitualIfNeeded()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.paper)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = AnchorSpacing.screenHorizontal, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.headlineMedium,
                        color = tokens.ink,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = formatAndroidHomeSummary(focusCountToday, todayFocusMinutes),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = tokens.muted
                    )
                }
                IconButton(onClick = onOpenSettings, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Settings",
                        tint = tokens.ink2
                    )
                }
            }

            Column(
                modifier = Modifier
                    .padding(horizontal = AnchorSpacing.screenHorizontal)
                    .padding(bottom = AnchorSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(AnchorSpacing.sectionGap)
            ) {
                HomeFocusPanel(
                    status = status,
                    taskTitle = if (ready) displayedTask?.title ?: now.routine?.name else timerState.taskTitle,
                    taskNote = displayedTask?.notes?.lineSequence()?.map(String::trim)?.firstOrNull(String::isNotEmpty)
                        ?: now.routine?.cue?.takeIf { ready && it.isNotBlank() },
                    durationMinutes = selectedWorkMinutes,
                    remainingSeconds = timerState.remainingSeconds,
                    totalSeconds = if (status == HomeFocusStatus.OnBreak) timerState.breakMinutes * 60 else timerState.totalWorkSeconds,
                    onPrimaryAction = {
                        if (ready) vm.startHomeFocus(selectedWorkMinutes, focusDurations.second, displayedTask?.id)
                        else vm.openFocusTab()
                    },
                    onSelectDuration = { selectedWorkMinutes = it },
                    onChooseCustomDuration = { showCustomDurationDialog = true },
                    secondaryActions = {
                        displayedTask?.let { task ->
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                AnchorQuietButton(
                                    label = "Mark done",
                                    onClick = {
                                        vm.completeTask(task.id)
                                        showCelebration = true
                                    },
                                    outlined = false,
                                    tint = tokens.beaconPlateInk2
                                )
                                AnchorQuietButton(
                                    label = "Break down task",
                                    onClick = {
                                        vm.openTaskDetail(task)
                                        vm.breakdownTask(task.title)
                                    },
                                    outlined = false,
                                    tint = tokens.beaconPlateCaptain
                                )
                            }
                        }
                    }
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val captureShape = RoundedCornerShape(AnchorSpacing.radiusButton)
                    Surface(
                        modifier = Modifier
                            .clip(captureShape)
                            .combinedClickable(
                                role = Role.Button,
                                onClickLabel = "Open capture",
                                onLongClickLabel = "Open Captain",
                                onLongClick = onOpenThink,
                                onClick = onPanicDump
                            ),
                        shape = captureShape,
                        color = tokens.paper2,
                        contentColor = tokens.ink
                    ) {
                        Row(
                            modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Capture", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    AnchorQuietButton(
                        label = "Ask Captain",
                        onClick = onOpenChat,
                        modifier = Modifier.heightIn(min = 48.dp),
                        outlined = false,
                        tint = if (tokens.isDark) tokens.captain else tokens.captainInk,
                        leadingIcon = {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    )
                }

                // 4. Later today & replan (Level 1 hairline rows directly on canvas)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AnchorSectionHeader(
                        title = "Today's plan",
                        trailingLabel = "Inbox",
                        onTrailingClick = onOpenInbox
                    )

                    if (queuedTasks.isEmpty() && replan.isEmpty() && dueSoon.isEmpty()) {
                        HarborEmptyState(
                            title = "Nothing else queued today",
                            message = "Capture a thought or pull a task from your inbox whenever you are ready.",
                            actionLabel = "Open inbox",
                            onAction = onOpenInbox
                        )
                    } else {
                        val visibleLater = if (showAllLater) queuedTasks else queuedTasks.take(3)
                        visibleLater.forEachIndexed { index, item ->
                            val hasMoreRows = index < visibleLater.lastIndex || (replan.isNotEmpty() && (showAllLater || queuedTasks.size <= 3))
                            AnchorListRow(
                                title = item.title,
                                subtitle = item.notes
                                    .lineSequence()
                                    .map(String::trim)
                                    .firstOrNull { it.isNotEmpty() },
                                trailingText = "${item.durationMinutes}m",
                                onClick = { vm.openTaskDetail(item) },
                                minHeight = 48.dp,
                                showDivider = hasMoreRows,
                                leading = {
                                    IconButton(
                                        onClick = {
                                            vm.completeTask(item.id)
                                            showCelebration = true
                                        },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.RadioButtonUnchecked,
                                            contentDescription = "Complete ${item.title}",
                                            tint = tokens.muted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                },
                                trailing = {
                                    if (ready) {
                                        AnchorQuietButton(
                                            label = "Focus",
                                            onClick = { vm.startHomeFocus(item.durationMinutes, focusDurations.second, item.id) },
                                            outlined = false,
                                            tint = tokens.primary
                                        )
                                    }
                                }
                            )
                        }

                        if (queuedTasks.size > 3) {
                            AnchorQuietButton(
                                label = if (showAllLater) "Show fewer" else "Show all (${queuedTasks.size})",
                                onClick = { showAllLater = !showAllLater },
                                outlined = false,
                                tint = tokens.primary
                            )
                            if (replan.isNotEmpty()) {
                                AnchorHairline()
                            }
                        }

                        if (replan.isNotEmpty()) {
                            AnchorListRow(
                                title = "${replan.size} missed ${if (replan.size == 1) "block" else "blocks"} to replan",
                                subtitle = "Open Replan in Plan to move or clear",
                                onClick = { vm.openReplanTab() },
                                minHeight = 48.dp,
                                showDivider = false,
                                trailing = {
                                    AnchorQuietButton(
                                        label = "Replan",
                                        onClick = { vm.openReplanTab() },
                                        outlined = false,
                                        tint = tokens.primary
                                    )
                                }
                            )
                        }

                        if (dueSoon.isNotEmpty()) {
                            Text(
                                text = "Due soon: ${dueSoon.joinToString { it.title }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.muted,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }

                AnchorTodayTideStrip(
                    todayMinutes = todayFocusMinutes,
                    goalMinutes = focusDurations.first.coerceAtLeast(15),
                    stageLabel = stageLabel
                )

                // 5. Daily check-in well
                AnchorWell(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AnchorSectionHeader(
                        title = AppCopy.CHECK_IN_SECTION,
                        trailingLabel = "${workload.plannedMinutes}/${workload.capacityMinutes} min"
                    )
                    Text(
                        text = AppCopy.CHECK_IN_ACTIVATION_HINT,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.muted
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EnergyLevel.entries.forEach { level ->
                            AnchorChip(
                                label = CheckInCodec.activationLabel(level),
                                selected = energy == level,
                                onClick = { vm.setEnergy(level) }
                            )
                        }
                    }
                    Text(
                        text = AppCopy.CHECK_IN_TAGS_HINT,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.muted
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CheckInTag.entries.forEach { tag ->
                            AnchorChip(
                                label = CheckInCodec.tagLabel(tag),
                                selected = tag in checkInTags,
                                onClick = { vm.toggleCheckInTag(tag) }
                            )
                        }
                    }
                }

                // 6. Daily strategy well
                dailyStrategy?.let { card ->
                    AnchorWell(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnchorSectionHeader(
                            title = AppCopy.STRATEGY_TODAY,
                            trailingLabel = AppCopy.STRATEGY_TODAY_HINT
                        )
                        Text(
                            text = card.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.ink
                        )
                        Text(
                            text = card.body.lines().firstOrNull().orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.muted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        AnchorQuietButton(
                            label = "Read and act",
                            onClick = { vm.showCbt(card) },
                            outlined = true,
                            tint = tokens.primary
                        )
                    }
                }

                // 7. Optional Fun Links strip
                FunLinksStrip(
                    vm = vm,
                    onOpenSettings = onOpenSettings
                )
            }
        }

        if (showCustomDurationDialog) {
            CustomDurationDialog(
                initialMinutes = selectedWorkMinutes,
                onDismiss = { showCustomDurationDialog = false },
                onConfirm = { customMins ->
                    selectedWorkMinutes = customMins
                    showCustomDurationDialog = false
                }
            )
        }

        CelebrationEffect(active = showCelebration, onFinished = { showCelebration = false })
    }
}
