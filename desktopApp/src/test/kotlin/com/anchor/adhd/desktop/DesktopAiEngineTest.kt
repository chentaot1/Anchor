package com.anchor.adhd.desktop

import com.anchor.adhd.desktop.ai.DesktopAiEngine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopAiEngineTest {
    @Test
    fun unfamiliarTasksGetAnHonestStarterInsteadOfFiveGenericInstructions() = runTest {
        val shopping = DesktopAiEngine.generateMicroStepsAsync("Buy apples and oat milk")
        assertFalse(DesktopAiEngine.canTailorTask("Buy apples and oat milk", ""))
        assertTrue(DesktopAiEngine.canTailorTask("Buy apples and oat milk", "Stop at the grocery store after work"))
        assertTrue(shopping.first().contains("apples and oat milk"))
        assertTrue(shopping.any { it.contains("store", ignoreCase = true) })
        val vague = DesktopAiEngine.generateMicroStepsAsync("x task")
        assertTrue(vague.first().contains("what finished looks like"))
        assertTrue(vague.size < 5)
    }

    @Test
    fun modelPromptLetsCaptainChooseItsOwnFirstAction() {
        val prompt = DesktopAiEngine.breakdownUserMessageFor("Buy apples and oat milk", "For Saturday breakfast")
        assertTrue(prompt.contains("Buy apples and oat milk"))
        assertTrue(prompt.contains("For Saturday breakfast"))
        assertFalse(prompt.contains("Draft plan"))
        assertFalse(prompt.contains("exactly"))
        val rendered = DesktopAiEngine.formatChatPrompt("Write steps", prompt)
        assertTrue(rendered.endsWith("<|im_start|>assistant\n"))
        assertFalse(rendered.contains("<think>"))
    }

    @Test
    fun tailoredBreakdownRejectsUnexpectedPurchasesAndMissingShoppingItems() {
        val extraPurchase = """{"steps":["Buy a new phone","Compare coverage","Check monthly cost"]}"""
        assertNull(DesktopAiEngine.parseTailoredBreakdown(extraPurchase, "Compare two cell phone plans"))
        val shopping = """{"steps":["Check the fridge","Buy apples","Take the groceries home"]}"""
        assertNull(DesktopAiEngine.parseTailoredBreakdown(shopping, "Buy apples and oat milk"))
        assertNotNull(DesktopAiEngine.parseTailoredBreakdown(shopping.replace("Buy apples", "Buy apples and oat milk"), "Buy apples and oat milk"))
    }

    @Test
    fun courseworkFallback_startsWithAssignmentInsteadOfRepeatingWholeTask() {
        val steps = DesktopAiEngine.generateMicroSteps("complete language course written assignments")
        assertTrue(steps.first().contains("language course"))
        assertTrue(steps.any { it.contains("exercise") })
        assertFalse(steps.any { it.contains("dishes") || it.contains("failing test") })
        assertFalse(steps.first().startsWith("Just complete"))
    }

    @Test
    fun breakdownParser_rejectsPromptPlaceholdersAndIncompleteJson() {
        val granularity = DesktopAiEngine.DesktopBreakdownGranularity.NORMAL
        assertTrue(DesktopAiEngine.parseBreakdownSteps(
            """{"steps":["Step 1","Step 2","Step 3"],"next_action":"Step 1","minutes_estimate":[2,10,15]}""",
            granularity,
        ).isEmpty())
        assertTrue(DesktopAiEngine.parseBreakdownSteps(
            """{"steps":["Open the worksheet","Read the instructions","Answer one question"],"next_action":"Open the worksheet"""",
            granularity,
        ).isEmpty())
    }

    @Test
    fun breakdownParser_checksStarterAndDurationConsistency() {
        val valid = """{"steps":["Open the worksheet","Read the instructions","Answer one question"],"next_action":"Open the worksheet","minutes_estimate":[2,3,5]}"""
        val granularity = DesktopAiEngine.DesktopBreakdownGranularity.NORMAL
        assertEquals(3, DesktopAiEngine.parseBreakdownSteps(valid, granularity).size)
        assertTrue(DesktopAiEngine.parseBreakdownSteps(valid, granularity, "Open unrelated materials").isEmpty())
        assertTrue(DesktopAiEngine.parseBreakdownSteps(valid.replace("\"next_action\":\"Open the worksheet\"", "\"next_action\":\"Step 1\""), granularity).isEmpty())
        assertTrue(DesktopAiEngine.parseBreakdownSteps(valid.replace("[2,3,5]", "[2,3]"), granularity).isEmpty())
        assertTrue(DesktopAiEngine.parseBreakdownSteps(valid.replace("[2,3,5]", "[20,3,5]"), granularity).isEmpty())
        assertEquals(3, DesktopAiEngine.parseBreakdownSteps(
            """{"steps":["Open the worksheet","Read the instructions","Answer one question"]}""",
            granularity,
        ).size)
    }

    @Test
    fun breakdownParser_acceptsSevenStepsForDeepStructure() {
        val result = """{"steps":["Open the worksheet","Read the directions","Find the first unanswered question","Draft its answer","Check spelling","Correct one mistake","Save the answer"],"next_action":"Open the worksheet","minutes_estimate":[2,3,2,5,3,2,1]}"""
        assertEquals(7, DesktopAiEngine.parseBreakdownSteps(result, DesktopAiEngine.DesktopBreakdownGranularity.SPICY).size)
        assertTrue(DesktopAiEngine.parseBreakdownSteps(result, DesktopAiEngine.DesktopBreakdownGranularity.NORMAL).isEmpty())
    }

    @Test
    fun generatesWritingMicroSteps() {
        val steps = DesktopAiEngine.generateMicroSteps("Write project essay introduction")
        assertTrue(steps.isNotEmpty())
        assertTrue(steps.any { it.contains("blank document", ignoreCase = true) })
    }

    @Test
    fun generatesCodingMicroSteps() {
        val steps = DesktopAiEngine.generateMicroSteps("Fix Kotlin null pointer bug in service")
        assertTrue(steps.isNotEmpty())
        assertTrue(steps.any { it.contains("reproduce", ignoreCase = true) || it.contains("test", ignoreCase = true) })
    }

    @Test
    fun generatesCleaningMicroSteps() {
        val steps = DesktopAiEngine.generateMicroSteps("Clean the messy kitchen dishes")
        assertTrue(steps.isNotEmpty())
        assertTrue(steps.any { it.contains("wash", ignoreCase = true) })
        assertTrue(steps.any { it.contains("rinse", ignoreCase = true) })
        assertFalse(steps.any { it.contains("trash", ignoreCase = true) })
    }

    @Test
    fun aRoomMentionAloneDoesNotTriggerCleaningStarters() {
        val task = "Replace the dead batteries in the living room TV remote"
        val steps = DesktopAiEngine.generateMicroSteps(task)
        assertEquals(1, steps.size)
        assertTrue(steps.single().contains(task))
        assertTrue(DesktopAiEngine.generateMicroSteps("Clean the living room").any { it.contains("trash") })
    }

    @Test
    fun extractJson_stripsThinkingAndExtractsBraces() {
        val raw =
            """
            <think>
            User wants a task breakdown. Let's make sure step 1 is physical.
            </think>
            Here is the JSON:
            {"steps":["Step 1","Step 2"],"next_action":"Step 1","minutes_estimate":[5,10]}
            <|im_end|>
            """.trimIndent()

        val json = DesktopAiEngine.extractJson(raw)
        assertNotNull(json)
        assertTrue(json!!.startsWith("{"))
        assertTrue(json.endsWith("}"))
        assertFalse(json.contains("<think>"))
        assertTrue(json.contains("\"steps\""))
    }

    @Test
    fun cleanOutput_stripsSpecialTokens() {
        val raw = "<s>Hello world! Take a breath.<|im_end|><|endoftext|></s>"
        val cleaned = DesktopAiEngine.cleanOutput(raw)
        assertEquals("Hello world! Take a breath.", cleaned)
    }

    @Test
    fun generateMicroStepsAsync_fallsBackInstantlyWhenModelNotReady() =
        runTest {
            val steps = DesktopAiEngine.generateMicroStepsAsync("Write chapter 2 review")
            assertTrue(steps.isNotEmpty())
            assertTrue(steps.any { it.contains("blank document", ignoreCase = true) })
        }

    @Test
    fun replanTasksAsync_splitsRecommendedAndDeferredWhenModelNotReady() =
        runTest {
            val missed = listOf("Task 1", "Task 2", "Task 3", "Task 4")
            val (rec, deferred) = DesktopAiEngine.replanTasksAsync(missed)
            assertEquals(2, rec.size)
            assertEquals(2, deferred.size)
            assertEquals("Task 1", rec[0])
            assertEquals("Task 3", deferred[0])
        }

    @Test
    fun chatTurnAsync_returnsGroundedFallbackWhenModelNotReady() =
        runTest {
            val resp = DesktopAiEngine.chatTurnAsync("Energy: LOW", "I feel overwhelmed")
            assertTrue(resp.isNotEmpty())
            assertTrue(resp.contains("Anchor", ignoreCase = true) || resp.contains("breath", ignoreCase = true))
        }
}
