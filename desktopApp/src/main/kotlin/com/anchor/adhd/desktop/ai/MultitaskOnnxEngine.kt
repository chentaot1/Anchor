package com.anchor.adhd.desktop.ai

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import com.anchor.adhd.triage.BertWordPieceTokenizer
import com.anchor.adhd.triage.MultitaskLogits
import com.anchor.adhd.triage.MultitaskTriageClassifier
import com.anchor.adhd.triage.TinyBertResources
import java.io.File
import java.nio.LongBuffer

/** ONNX Runtime host for Anchor's bundled task extraction and triage model. */
object MultitaskOnnxEngine {
    private var classifier: MultitaskTriageClassifier? = null

    @Synchronized
    fun parseDump(text: String): List<String> = model().parseDump(text)

    @Synchronized
    fun triage(titles: List<String>): List<String> = model().triage(titles)

    internal fun openBundle() = checkNotNull(
        javaClass.getResourceAsStream("/${TinyBertResources.ARCHIVE}")
    ) { "The TinyBERT model is missing from the installation" }

    private fun model(): MultitaskTriageClassifier {
        classifier?.let { return it }
        try {
            return TinyBertResources.withModel(File(System.getProperty("java.io.tmpdir")), ::openBundle) { directory ->
                val vocabulary = directory.resolve(TinyBertResources.VOCABULARY).readText()
                val tokenizer = BertWordPieceTokenizer.fromVocabText(vocabulary)
                val environment = OrtEnvironment.getEnvironment()
                val graph = directory.resolve(TinyBertResources.GRAPH)
                val loaded = OrtSession.SessionOptions().use { environment.createSession(graph.absolutePath, it) }
                MultitaskTriageClassifier(tokenizer, MultitaskLogitsRunnerImpl(environment, loaded)).also { classifier = it }
            }
        } catch (e: LinkageError) {
            throw IllegalStateException("TinyBERT runtime could not load", e)
        }
    }

    private class MultitaskLogitsRunnerImpl(
        private val environment: OrtEnvironment,
        private val session: OrtSession,
    ) : com.anchor.adhd.triage.MultitaskLogitsRunner {
        override fun run(inputIds: LongArray, attentionMask: LongArray): MultitaskLogits {
            val shape = longArrayOf(1, inputIds.size.toLong())
            OnnxTensor.createTensor(environment, LongBuffer.wrap(inputIds), shape).use { idsTensor ->
                OnnxTensor.createTensor(environment, LongBuffer.wrap(attentionMask), shape).use { maskTensor ->
                    val inputs =
                        mapOf(
                            "input_ids" to idsTensor,
                            "attention_mask" to maskTensor,
                        )
                    session.run(inputs).use { result ->
                        @Suppress("UNCHECKED_CAST")
                        val bio =
                            result.get("bio_logits").get().value as Array<Array<FloatArray>>
                        @Suppress("UNCHECKED_CAST")
                        val effort =
                            result.get("effort_logits").get().value as Array<FloatArray>
                        @Suppress("UNCHECKED_CAST")
                        val urgency =
                            result.get("urgency_logits").get().value as Array<FloatArray>
                        return MultitaskLogits(
                            bioLogits = bio[0],
                            effortLogits = effort[0],
                            urgencyLogits = urgency[0],
                        )
                    }
                }
            }
        }
    }
}
