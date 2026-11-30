import java.net.URI
import java.security.MessageDigest

plugins {
    id("com.android.application") version "8.9.2" apply false
    id("com.android.library") version "8.9.2" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.0.21" apply false
    id("com.google.devtools.ksp") version "2.0.21-1.0.28" apply false
    id("org.jetbrains.kotlin.multiplatform") version "2.0.21" apply false
    id("org.jetbrains.compose") version "1.7.1" apply false
    id("org.jlleitschuh.gradle.ktlint") version "12.1.2" apply false
}

val modelChecksum = layout.projectDirectory.file("tools/tinybert.sha256")
val modelBundle = providers.gradleProperty("anchorTinyBertBundle").map { file(it) }
val stagedModelBundle = layout.buildDirectory.file("generated/tinybert/anchor-tinybert-onnx.zip")

tasks.register("stageTinyBert") {
    inputs.file(modelChecksum)
    inputs.file(modelBundle).optional()
    outputs.file(stagedModelBundle)

    doLast {
        val destination = stagedModelBundle.get().asFile
        destination.parentFile.mkdirs()
        val temporary = File.createTempFile("tinybert-", ".zip", destination.parentFile)
        try {
            val local = modelBundle.orNull
            if (local != null) {
                local.copyTo(temporary, overwrite = true)
            } else {
                val download = URI("https://github.com/chentaot1/Anchor/releases/download/desktop-v1.0.0/anchor-tinybert-onnx.zip")
                    .toURL().openConnection().apply {
                        connectTimeout = 30_000
                        readTimeout = 120_000
                    }
                download.getInputStream().use { input -> temporary.outputStream().use { input.copyTo(it) } }
            }
            val digest = MessageDigest.getInstance("SHA-256").digest(temporary.readBytes())
                .joinToString("") { "%02x".format(it) }
            check(digest == modelChecksum.asFile.readText().trim()) { "TinyBERT model bundle checksum mismatch" }
            temporary.copyTo(destination, overwrite = true)
        } finally {
            temporary.delete()
        }
    }
}
