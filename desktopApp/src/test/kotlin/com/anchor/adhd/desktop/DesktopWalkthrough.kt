package com.anchor.adhd.desktop

import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.anchor.adhd.desktop.ai.DesktopAiEngine
import com.anchor.adhd.desktop.ai.LlamaServerStatus
import com.anchor.adhd.desktop.prefs.DesktopUserPreferences
import com.anchor.adhd.desktop.theme.AnchorTheme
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
        thread(name = "walkthrough-watchdog", isDaemon = true) {
            Thread.sleep(120_000)
            val stacks = Thread.getAllStackTraces().entries.joinToString("\n\n") { (thread, stack) ->
                "${thread.name} (${thread.state})\n" + stack.joinToString("\n")
            }
            artifacts.resolve("threads.txt").writeText(stacks)
            System.err.println("Walkthrough timed out. Thread stacks were saved.")
            exitProcess(1)
        }
        val result = runCatching { walkthrough(File(args[0]).canonicalFile, artifacts) }
        result.exceptionOrNull()?.printStackTrace()
        exitProcess(if (result.isSuccess) 0 else 1)
    }

    private fun walkthrough(profile: File, artifacts: File) {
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
        try {
            println("Mounting the production Compose app offscreen.")
            runDesktopComposeUiTest(width = 1440, height = 1000) {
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
                    println("Capturing two tasks on Home.")
                    captureTask(remote)
                    captureTask(phone)
                    saveFrame(artifacts, "01-home")
                    println("Opening each task’s Captain steps in Plan.")
                    onNodeWithText("Plan").performClick()
                    openSteps(remote)
                    check(textExists("old batteries", substring = true)) { "Remote steps lacked a battery action" }
                    saveFrame(artifacts, "02-remote-steps")
                    openSteps(phone)
                    check(textExists("compare", substring = true)) { "Phone plan steps lacked a comparison" }
                    check(!textExists("Open the instructions or materials for", substring = true)) { "Generic steps appeared" }
                    saveFrame(artifacts, "03-phone-plan-steps")
                    println("Starting and pausing focus from a generated step.")
                    onNodeWithText("Start step 1 now").performClick()
                    awaitFrame("focus started") { textExists("Pause focus") }
                    saveFrame(artifacts, "04-focus")
                    onNodeWithText("Pause focus").performClick()
                    awaitFrame("focus paused") { textExists("Resume focus") }
                    println("Walkthrough passed: captured two tasks, generated distinct Captain steps, and started and paused focus.")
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

    private fun ComposeUiTest.openSteps(title: String) {
        val action = hasContentDescription("Break down $title with Captain")
        awaitFrame("task in Plan") { onAllNodes(action).fetchSemanticsNodes().isNotEmpty() }
        onNode(action).performClick()
        awaitFrame("Captain steps", 40_000) { textExists("Tailored steps") }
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
