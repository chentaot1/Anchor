package com.anchor.adhd.triage

import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.util.zip.ZipInputStream

object TinyBertResources {
    const val ARCHIVE = "anchor-tinybert-onnx.zip"
    const val GRAPH = "multitask_tinybert.onnx"
    const val VOCABULARY = "vocab.txt"

    private val files = setOf(GRAPH, "$GRAPH.data", VOCABULARY)

    // ONNX Runtime needs the graph and its external weights in the same directory.
    fun <T> withModel(cache: File, open: () -> InputStream, load: (File) -> T): T {
        Files.createDirectories(cache.toPath())
        val directory = Files.createTempDirectory(cache.toPath(), "anchor-tinybert-").toFile()
        try {
            val extracted = mutableSetOf<String>()
            ZipInputStream(open().buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val name = entry.name.removePrefix("tinybert-onnx/")
                    if (name in files && entry.name == "tinybert-onnx/$name") {
                        check(extracted.add(name)) { "Duplicate TinyBERT file: $name" }
                        directory.resolve(name).outputStream().use { zip.copyTo(it) }
                    }
                }
            }
            check(extracted == files) { "The bundled TinyBERT model is incomplete" }
            return load(directory)
        } finally {
            // ONNX Runtime consumes the external initializers during session creation.
            directory.deleteRecursively()
        }
    }
}
