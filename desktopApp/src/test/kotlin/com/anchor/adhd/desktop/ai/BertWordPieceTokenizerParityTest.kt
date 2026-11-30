package com.anchor.adhd.desktop.ai

import com.anchor.adhd.triage.BertWordPieceTokenizer
import com.anchor.adhd.triage.TinyBertResources
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BertWordPieceTokenizerParityTest {
    @Test
    fun matchesHuggingFaceFixtures() {
        val tok = TinyBertResources.withModel(File(System.getProperty("java.io.tmpdir")), MultitaskOnnxEngine::openBundle) {
            BertWordPieceTokenizer.fromVocabText(it.resolve(TinyBertResources.VOCABULARY).readText())
        }

        val cases =
            listOf(
                "call the pharmacy" to listOf(101L, 2655L, 1996L, 13882L, 102L),
                "Hello" to listOf(101L, 7592L, 102L),
                "RSVP to the wedding invite and draft thesis chapter three" to
                    listOf(101L, 12667L, 2615L, 2361L, 2000L, 1996L, 5030L, 13260L, 1998L, 4433L, 9459L, 3127L, 2093L, 102L),
            )
        for ((text, expected) in cases) {
            val enc = tok.encode(text)
            assertEquals("ids for: $text", expected, enc.inputIds.toList())
            assertTrue(enc.attentionMask.all { it == 1L })
            assertEquals(0 to 0, enc.offsets.first())
            assertEquals(0 to 0, enc.offsets.last())
        }
    }

    @Test
    fun bundledModelExtractsAndPrioritizesWithoutCaptain() = runBlocking {
        assertEquals(
            listOf("call the pharmacy", "finish the thesis chapter"),
            DesktopAiEngine.parseBrainDumpAsync("call the pharmacy, finish the thesis chapter"),
        )
        val routine = "organize my bookshelf"
        val urgent = "submit my assignment due today"
        assertEquals(listOf(urgent, routine), DesktopAiEngine.triageTasksAsync(listOf(routine, urgent)))
    }
}
