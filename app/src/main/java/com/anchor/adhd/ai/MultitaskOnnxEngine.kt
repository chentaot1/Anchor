package com.anchor.adhd.ai

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import com.anchor.adhd.triage.BertWordPieceTokenizer
import com.anchor.adhd.triage.MultitaskLogits
import com.anchor.adhd.triage.MultitaskLogitsRunner
import com.anchor.adhd.triage.MultitaskTriageClassifier
import com.anchor.adhd.triage.TinyBertResources
import java.nio.LongBuffer

/** ONNX Runtime host for Anchor's bundled task extraction and triage model. */
object MultitaskOnnxEngine {
    private var classifier: MultitaskTriageClassifier? = null

    @Synchronized
    fun parseDump(context: Context, text: String): List<String> = model(context).parseDump(text)

    @Synchronized
    fun triage(context: Context, titles: List<String>): List<String> = model(context).triage(titles)

    private fun model(context: Context): MultitaskTriageClassifier {
        classifier?.let { return it }
        try {
            return TinyBertResources.withModel(context.codeCacheDir, { context.assets.open(TinyBertResources.ARCHIVE) }) { directory ->
                val vocabulary = directory.resolve(TinyBertResources.VOCABULARY).readText()
                val tokenizer = BertWordPieceTokenizer.fromVocabText(vocabulary)
                val environment = OrtEnvironment.getEnvironment()
                val graph = directory.resolve(TinyBertResources.GRAPH)
                val loaded = OrtSession.SessionOptions().use { environment.createSession(graph.absolutePath, it) }
                MultitaskTriageClassifier(tokenizer, Runner(environment, loaded)).also { classifier = it }
            }
        } catch (e: Exception) {
            throw IllegalStateException("Captain couldn't load the built-in task tools.", e)
        } catch (e: LinkageError) {
            throw IllegalStateException("Captain couldn't load the built-in task tools.", e)
        }
    }

    private class Runner(
        private val environment: OrtEnvironment,
        private val session: OrtSession,
    ) : MultitaskLogitsRunner {
        override fun run(inputIds: LongArray, attentionMask: LongArray): MultitaskLogits {
            val shape = longArrayOf(1, inputIds.size.toLong())
            OnnxTensor.createTensor(environment, LongBuffer.wrap(inputIds), shape).use { idsTensor ->
                OnnxTensor.createTensor(environment, LongBuffer.wrap(attentionMask), shape).use { maskTensor ->
                    session.run(
                        mapOf(
                            "input_ids" to idsTensor,
                            "attention_mask" to maskTensor,
                        ),
                    ).use { result ->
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
