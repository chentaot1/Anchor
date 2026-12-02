package com.anchor.adhd.desktop

import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.anchor.adhd.desktop.ai.DesktopAiEngine
import com.anchor.adhd.desktop.ai.LlamaServerStatus
import com.anchor.adhd.desktop.prefs.DesktopUserPreferences
import com.anchor.adhd.desktop.theme.AnchorTheme
import com.anchor.adhd.desktop.ui.CAPTAIN_STEP_LIST_TAG
import com.anchor.adhd.desktop.ui.FOCUS_STEP_LIST_TAG
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.Image
import java.io.File
import java.net.ServerSocket
import kotlin.concurrent.thread
import kotlin.system.exitProcess

/** Exercises production Compose screens and storage without opening an operating-system window. */
@OptIn(ExperimentalTestApi::class)
object DesktopWalkthrough {
    @JvmStatic
    fun main(args: Array<String>) {
        val artifacts = File(args[1]).apply { mkdirs() }
        val viewport = args[2]
        val report = artifacts.resolve("summary.md")
        report.writeText("## Anchor walkthrough · $viewport\n\n")
        thread(name = "walkthrough-watchdog", isDaemon = true) {
            Thread.sleep(120_000)
            val stacks = Thread.getAllStackTraces().entries.joinToString("\n\n") { (thread, stack) ->
                "${thread.name} (${thread.state})\n" + stack.joinToString("\n")
            }
            artifacts.resolve("threads.txt").writeText(stacks)
            report.appendText("\n**Failed** · Walkthrough timed out. Thread stacks are in the artifact.\n")
            System.err.println("Walkthrough timed out. Thread stacks were saved.")
            exitProcess(1)
        }
        val result = runCatching { walkthrough(File(args[0]).canonicalFile, artifacts, viewport) }
        val failure = result.exceptionOrNull()
        if (failure != null) {
            report.appendText("\n**Failed** · See the failure screen, semantics and logs.\n")
            failure.printStackTrace()
        } else {
            report.appendText("\n**Passed** · First launch, task capture, delete and undo, Captain, focus lifecycle, checklist continuity and Blocker rule entry.\n")
        }
        exitProcess(if (result.isSuccess) 0 else 1)
    }

    private fun walkthrough(profile: File, artifacts: File, viewport: String) {
        check(profile.name.startsWith("anchor-walkthrough-") && profile.list().orEmpty().isEmpty())
        check(listOf(System.getenv("APPDATA"), System.getenv("LOCALAPPDATA"), System.getProperty("user.home"))
            .all { it != null && File(it).canonicalFile == profile })

        println("Preparing the disposable Anchor profile.")
        val preferences = DesktopUserPreferences()
        runBlocking {
            preferences.setStandingShieldEnabled(false)
            preferences.setScopeSentinelEnabled(false)
            preferences.setAiPort(ServerSocket(0).use { it.localPort })
        }
        val remote = "Replace the dead batteries in the living room TV remote"
        val phone = "Compare two cell phone plans for my family"
        val (width, height) = when (viewport) {
            "wide" -> 1440 to 1000
            "compact" -> 740 to 680
            else -> error("Unknown walkthrough viewport: $viewport")
        }
        try {
            println("Mounting the production Compose app offscreen.")
            runDesktopComposeUiTest(width = width, height = height) {
                // The full app always has countdown and statistics work scheduled.
                // Advance one frame at a time instead of asking Compose to run until idle.
                mainClock.autoAdvance = false
                runOnUiThread {
                    setContent {
                        AnchorTheme(reducedMotion = true) { DesktopAnchorApp(prefs = preferences) }
                    }
                }
                try {
                    println("Waiting for offline Captain.")
                    awaitFrame("offline Captain", 60_000) {
                        val status = DesktopAiEngine.engineStatus.value
                        check(status !is LlamaServerStatus.Error) { status.toString() }
                        status is LlamaServerStatus.Ready
                    }
                    check(!textExists("Anchor on your next milestone")) { "A fresh profile is showing a demo task as the next action" }
                    check(textExists("Ready to focus")) { "Home did not explain the empty focus state" }
                    saveFrame(artifacts, "00-first-launch")
                    onNodeWithText("Start 25 min focus").performClick()
                    awaitFrame("taskless focus started") { textExists("Focus session") && textExists("Pause focus") }
                    check(!textExists("Focus steps")) { "The taskless timer showed a task checklist" }
                    saveFrame(artifacts, "00b-taskless-focus")
                    onNodeWithText("End early").performClick()
                    awaitFrame("taskless focus ended") { textExists("Start focus") }
                    navigate("Home")
                    println("Capturing two tasks on Home.")
                    captureTask(remote)
                    captureTask(phone)
                    saveFrame(artifacts, "01-home")
                    println("Opening each task’s Captain steps in Plan.")
                    navigate("Plan")
                    val deleteRemote = hasContentDescription("Delete $remote")
                    awaitFrame("captured tasks in Plan") { onAllNodes(deleteRemote).fetchSemanticsNodes().isNotEmpty() }
                    onNode(deleteRemote).performClick()
                    awaitFrame("task deleted") { !textExists(remote) && textExists("Undo") }
                    onNodeWithText("Undo").performClick()
                    awaitFrame("deleted task restored") { textExists(remote) }
                    val remoteSteps = openSteps(remote)
                    check(remoteSteps.any { it.contains("batter", ignoreCase = true) }) { "Remote steps lacked a battery action" }
                    saveFrame(artifacts, "02-remote-steps")
                    val phoneSteps = openSteps(phone)
                    check(phoneSteps != remoteSteps && phoneSteps.any { it.contains("plan", ignoreCase = true) }) {
                        "The phone task did not receive a distinct breakdown"
                    }
                    check((remoteSteps + phoneSteps).none { it.startsWith("Open the instructions or materials for") }) {
                        "Generic steps appeared"
                    }
                    saveFrame(artifacts, "03-phone-plan-steps")
                    println("Starting and pausing focus from a generated step.")
                    onNodeWithText("Start step 1 now").performClick()
                    awaitFrame("focus started for the selected step") { textExists("Pause focus") && textExists(phoneSteps.first()) }
                    check(!textExists("Write one sentence about what finished looks like", substring = true)) {
                        "Focus generated a generic substep for the chosen Captain step"
                    }
                    check(!textExists("Focus steps") && !textExists("5-minute micro-steps")) {
                        "Focus attempted to break the chosen Captain step down again"
                    }
                    saveFrame(artifacts, "04-focus")
                    onNodeWithText("Pause focus").performClick()
                    awaitFrame("focus paused") { textExists("Resume focus") }
                    navigate("Plan")
                    awaitFrame("Plan visible") { textExists(remote) }
                    navigate("Focus")
                    awaitFrame("paused focus restored") { textExists("Resume focus") }
                    onNodeWithText("Resume focus").performClick()
                    awaitFrame("focus resumed") { textExists("Pause focus") }
                    onNodeWithText("End early").performClick()
                    awaitFrame("focus ended") { textExists("Start focus") }

                    println("Checking that a completed focus step survives navigation.")
                    navigate("Plan")
                    val makeRemoteNext = hasContentDescription("Make $remote the next action")
                    awaitFrame("regular task available") { onAllNodes(makeRemoteNext).fetchSemanticsNodes().isNotEmpty() }
                    onNode(makeRemoteNext).performClick()
                    navigate("Focus")
                    awaitFrame("selected task in Focus") { textExists(remote) && textExists("Focus steps") }
                    val batteryStep = hasAnyAncestor(hasTestTag(FOCUS_STEP_LIST_TAG)) and
                        isToggleable() and hasText("batter", substring = true, ignoreCase = true)
                    awaitFrame("tailored battery action", 40_000) {
                        textExists("Tailored steps") && onAllNodes(batteryStep).fetchSemanticsNodes().isNotEmpty()
                    }
                    val step = onAllNodes(batteryStep)[0]
                    val stepTitle = step.fetchSemanticsNode().config[SemanticsProperties.Text].first().text
                    val checkedStep = batteryStep and hasText(stepTitle) and isOn()
                    step.performClick()
                    awaitFrame("checklist item checked") { onAllNodes(checkedStep).fetchSemanticsNodes().size == 1 }
                    navigate("Home")
                    awaitFrame("Home visible") { textExists("Add a task…") }
                    navigate("Focus")
                    awaitFrame("checklist kept after navigation") { onAllNodes(checkedStep).fetchSemanticsNodes().size == 1 }
                    saveFrame(artifacts, "05-checklist-restored")
                    println("Checking validation and duplicate handling in Blocker.")
                    checkBlockerRules()
                    saveFrame(artifacts, "06-blocker-rule-feedback")
                    if (viewport == "compact") {
                        // Scroll once and advance the manual clock through the animation.
                        val scroll = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and
                            hasAnyDescendant(hasText("Blocked browser sites"))
                        onNode(scroll).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 320f) }
                        mainClock.advanceTimeBy(500)
                    }
                    val deleteRule = onNode(hasContentDescription("Delete rule"))
                    awaitFrame("configured rule visible") { deleteRule.isDisplayed() }
                    saveFrame(artifacts, "07-blocker-configured-rules")
                    println("Walkthrough passed in $viewport: first launch, task capture, undo, Captain, focus lifecycle, checklist continuity, and Blocker rule entry.")
                } catch (failure: Throwable) {
                    runCatching { saveFrame(artifacts, "failure") }
                    runCatching { artifacts.resolve("semantics.txt").writeText(onRoot().printToString()) }
                    throw failure
                }
            }
        } finally {
            DesktopAiEngine.stop()
        }
    }

    private fun ComposeUiTest.captureTask(title: String) {
        awaitFrame("empty capture field") { textExists("Add a task…") }
        val input = onNode(hasSetTextAction())
        input.performClick()
        mainClock.advanceTimeByFrame()
        input.performTextInput(title)
        awaitFrame("entered task") { textExists(title) }
        onNodeWithText("Add task").performClick()
        awaitFrame("task saved") { textExists("Add a task…") }
    }

    private fun SemanticsNodeInteractionsProvider.navigate(label: String) {
        onNode(hasClickAction() and (hasText(label) or hasContentDescription(label))).performClick()
    }

    private fun ComposeUiTest.checkBlockerRules() {
        navigate("Blocker")
        awaitFrame("Blocker rule form") { textExists("Add rule") }
        onNodeWithText("Website").performClick()
        awaitFrame("website field") { textExists("Website domain") }
        val field = onNode(hasSetTextAction())
        field.performClick()
        mainClock.advanceTimeByFrame()
        field.performTextInput("https://")
        awaitFrame("invalid website input") { textExists("https://") }
        onNodeWithText("Add rule").performClick()
        awaitFrame("invalid rule feedback") { textExists("Enter a website domain or link.") && textExists("https://") }
        field.performTextReplacement("https://www.example.test/path")
        awaitFrame("valid website input") { textExists("https://www.example.test/path") }
        onNodeWithText("Add rule").performClick()
        awaitFrame("saved website domain") { textExists("example.test") }
        field.performClick()
        mainClock.advanceTimeByFrame()
        field.performTextReplacement("example.test")
        awaitFrame("duplicate website input") { textExists("Add rule") && textExists("example.test") }
        onNodeWithText("Add rule").performClick()
        awaitFrame("duplicate rule feedback") { textExists("A rule already exists for example.test.") }
    }

    private fun ComposeUiTest.openSteps(title: String): List<String> {
        val action = hasContentDescription("Break down $title with Captain")
        awaitFrame("task in Plan") { onAllNodes(action).fetchSemanticsNodes().isNotEmpty() }
        onNode(action).performClick()
        awaitFrame("Captain steps", 40_000) { textExists("Tailored steps") }
        return onAllNodes(hasAnyAncestor(hasTestTag(CAPTAIN_STEP_LIST_TAG))).fetchSemanticsNodes()
            .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
            .map { it.text }
            .filterNot { it.matches(Regex("\\d+\\.")) }
            .also { check(it.isNotEmpty()) { "No visible Captain steps for $title" } }
    }

    private fun ComposeUiTest.awaitFrame(stage: String, timeoutMillis: Long = 10_000, condition: () -> Boolean) {
        val deadline = System.nanoTime() + timeoutMillis * 1_000_000
        do {
            mainClock.advanceTimeByFrame()
            if (condition()) return
            Thread.sleep(25)
        } while (System.nanoTime() < deadline)
        error("Timed out waiting for $stage.")
    }

    private fun SemanticsNodeInteractionsProvider.textExists(text: String, substring: Boolean = false): Boolean =
        onAllNodes(androidx.compose.ui.test.hasText(text, substring)).fetchSemanticsNodes().isNotEmpty()

    private fun SemanticsNodeInteractionsProvider.saveFrame(directory: File, name: String) {
        Image.makeFromBitmap(onRoot().captureToImage().asSkiaBitmap()).use { image ->
            checkNotNull(image.encodeToData()).use { data ->
                directory.resolve("$name.png").writeBytes(data.bytes)
            }
        }
    }
}
