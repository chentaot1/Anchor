package com.anchor.adhd.desktop.focus

import com.anchor.adhd.desktop.db.DesktopBackupFiles
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.util.UUID

internal data class DesktopFocusSaveState(
    val isReady: Boolean = false,
    val isSaving: Boolean = false,
    val pendingCount: Int = 0,
    val memoryOnlyCount: Int = 0,
    val error: String? = null,
    val savedRevision: Int = 0,
)

/** Journals finished work before database writes and retains it until an idempotent save succeeds. */
internal class DesktopFocusSaveQueue(
    private val directory: File,
    private val save: suspend (DesktopFocusCredit) -> Unit,
    private val write: (File, String) -> Unit = DesktopBackupFiles::write,
    private val remove: (File) -> Boolean = File::delete,
) {
    private data class Journal(
        val pending: Map<String, DesktopFocusCredit> = emptyMap(),
        val durable: Set<String> = emptySet(),
        val unreadable: Set<String> = emptySet(),
        val progress: DesktopFocusSaveState = DesktopFocusSaveState(),
    ) {
        val status: DesktopFocusSaveState
            get() = progress.copy(
                pendingCount = pending.size + unreadable.size,
                memoryOnlyCount = pending.keys.count { it !in durable },
            )
    }

    private val json = Json { encodeDefaults = true }
    private val mutex = Mutex()
    private val journal = MutableStateFlow(Journal())
    val currentState: DesktopFocusSaveState get() = journal.value.status
    val state = journal.map { it.status }.distinctUntilChanged()

    fun enqueue(credit: DesktopFocusCredit) {
        validate(credit)
        journal.update {
            if (credit.saveKey in it.pending) it else it.copy(pending = it.pending + (credit.saveKey to credit))
        }
    }

    fun pendingCredits(): List<DesktopFocusCredit> = journal.value.pending.values.toList()

    fun contains(saveKey: String): Boolean = saveKey in journal.value.pending

    suspend fun retry() = mutex.withLock {
        withContext(Dispatchers.IO) {
            journal.update { it.copy(progress = it.progress.copy(isSaving = true, error = null)) }
            try {
                check(directory.isDirectory || directory.mkdirs()) { "Could not open the focus recovery folder." }
                val files = directory.listFiles { file -> file.extension == "json" }
                    ?: throw IOException("Could not read the focus recovery folder.")
                journal.update { it.copy(unreadable = emptySet()) }
                for (file in files) {
                    try {
                        val credit = json.decodeFromString<DesktopFocusCredit>(file.readText(Charsets.UTF_8))
                        validate(credit)
                        check(file.nameWithoutExtension == credit.saveKey) { "Recovery record name does not match its session." }
                        journal.update {
                            val pending = if (credit.saveKey in it.pending) it.pending else it.pending + (credit.saveKey to credit)
                            it.copy(pending = pending, durable = it.durable + credit.saveKey)
                        }
                    } catch (error: Exception) {
                        journal.update {
                            it.copy(
                                unreadable = it.unreadable + file.name,
                                progress = it.progress.copy(error = "A focus recovery record could not be read: ${file.absolutePath}"),
                            )
                        }
                    }
                }
                journal.update { it.copy(progress = it.progress.copy(isReady = true)) }
                val credits = journal.value.pending.values.sortedBy { it.endedAtMillis }
                for (credit in credits) {
                    val file = File(directory, "${credit.saveKey}.json")
                    // Also retry journal writes that failed earlier; keep the in-memory credit on failure.
                    val records = journal.value
                    if (credit.saveKey !in records.durable) {
                        check(file.name !in records.unreadable) {
                            "An unreadable recovery record needs attention before this session can be saved."
                        }
                        write(file, json.encodeToString(DesktopFocusCredit.serializer(), credit))
                        journal.update { it.copy(durable = it.durable + credit.saveKey) }
                    }
                }
                // Journal the whole batch before saving: a failure on the first database write
                // must not leave the other completed sessions only in memory.
                for (credit in credits) {
                    val file = File(directory, "${credit.saveKey}.json")
                    save(credit)
                    journal.update { it.copy(progress = it.progress.copy(savedRevision = it.progress.savedRevision + 1)) }
                    check(!file.exists() || remove(file)) { "Saved focus work, but could not remove its recovery record." }
                    journal.update {
                        it.copy(pending = it.pending - credit.saveKey, durable = it.durable - credit.saveKey)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                journal.update { it.copy(progress = it.progress.copy(error = error.message ?: "Focus history could not be saved.")) }
            } finally {
                journal.update { it.copy(progress = it.progress.copy(isSaving = false)) }
            }
        }
    }

    private fun validate(credit: DesktopFocusCredit) {
        require(UUID.fromString(credit.saveKey).toString() == credit.saveKey) { "Invalid focus recovery identity." }
        require(credit.taskTitle.isNotBlank() && credit.plannedSeconds in 1..86400 && credit.actualSeconds >= 0 && credit.endedAtMillis > 0) {
            "Invalid focus recovery record."
        }
    }
}
