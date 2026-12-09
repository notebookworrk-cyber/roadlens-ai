package com.roadlens.ai.data

import android.graphics.Bitmap
import com.roadlens.ai.data.model.AnalysisSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Local-only session store. Sessions are JSON documents in app-internal
 * storage; snapshots are PNG files. Nothing leaves the device unless the user
 * explicitly exports a session.
 */
class SessionRepository(
    private val sessionsDirectory: File,
    private val snapshotsDirectory: File,
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val mutex = Mutex()
    private val _sessions = MutableStateFlow<List<AnalysisSession>>(emptyList())
    val sessions: StateFlow<List<AnalysisSession>> = _sessions.asStateFlow()

    suspend fun load() = withContext(Dispatchers.IO) {
        mutex.withLock {
            sessionsDirectory.mkdirs()
            val loaded = sessionsDirectory.listFiles()
                ?.filter { it.isFile && it.extension == "json" }
                ?.mapNotNull { file ->
                    runCatching { json.decodeFromString(AnalysisSession.serializer(), file.readText()) }.getOrNull()
                }
                ?.sortedByDescending { it.createdAt }
                ?: emptyList()
            _sessions.value = loaded
        }
    }

    suspend fun save(session: AnalysisSession) = withContext(Dispatchers.IO) {
        mutex.withLock {
            sessionsDirectory.mkdirs()
            val target = File(sessionsDirectory, "${session.id}.json")
            val temp = File(sessionsDirectory, "${session.id}.json.tmp")
            temp.writeText(json.encodeToString(AnalysisSession.serializer(), session))
            if (!temp.renameTo(target)) {
                target.writeText(temp.readText())
                temp.delete()
            }
            _sessions.value = (_sessions.value.filterNot { it.id == session.id } + session)
                .sortedByDescending { it.createdAt }
        }
    }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val session = _sessions.value.firstOrNull { it.id == id }
            File(sessionsDirectory, "$id.json").delete()
            session?.vehicles?.mapNotNull { it.snapshotPath }?.forEach { path ->
                runCatching { File(path).delete() }
            }
            _sessions.value = _sessions.value.filterNot { it.id == id }
        }
    }

    fun session(id: String): AnalysisSession? = _sessions.value.firstOrNull { it.id == id }

    fun encode(session: AnalysisSession): String =
        json.encodeToString(AnalysisSession.serializer(), session)

    suspend fun saveSnapshot(bitmap: Bitmap, name: String): String = withContext(Dispatchers.IO) {
        snapshotsDirectory.mkdirs()
        val file = File(snapshotsDirectory, "$name.png")
        file.outputStream().use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 92, out) }
        file.absolutePath
    }

    suspend fun storageBytes(): Long = withContext(Dispatchers.IO) {
        listOf(sessionsDirectory, snapshotsDirectory)
            .flatMap { dir -> dir.walkTopDown().filter { it.isFile }.toList() }
            .sumOf { it.length() }
    }
}
