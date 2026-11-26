package engine

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

interface LessonStorage {
    fun ids(): List<String>
    fun read(id: String): String?
    fun write(id: String, text: String)
    fun delete(id: String)
}

class MemoryLessonStorage : LessonStorage {
    private val map = mutableMapOf<String, String>()
    override fun ids() = map.keys.toList()
    override fun read(id: String) = map[id]
    override fun write(id: String, text: String) { map[id] = text }
    override fun delete(id: String) { map.remove(id) }
}

expect class FileLessonStorage(dirPath: String) : LessonStorage

@Serializable
data class LessonRecord(val id: String, val snapshot: LessonSnapshot)

data class LessonSummary(
    val id: String,
    val name: String,
    val startedAtMs: Long,
    val topics: Int,
    val students: Int,
    val durationSec: Int,
)

fun LessonRecord.summary(): LessonSummary {
    val s = snapshot
    val start = s.topics.firstOrNull()?.startedAt ?: 0L
    val end = s.topics.lastOrNull()?.endedAt ?: start
    return LessonSummary(id, s.name, s.startedAtMs, s.topics.size, s.participants.size, ((end - start) / 1000).toInt())
}

class LessonRepository(private val storage: LessonStorage) {
    private val json = Json { ignoreUnknownKeys = true }

    fun save(record: LessonRecord) {
        storage.write(record.id, json.encodeToString(LessonRecord.serializer(), record))
    }

    fun load(id: String): LessonRecord? = storage.read(id)?.let { text ->
        runCatching { json.decodeFromString(LessonRecord.serializer(), text) }.getOrNull()
    }

    fun summaries(): List<LessonSummary> =
        storage.ids().mapNotNull { load(it)?.summary() }.sortedByDescending { it.startedAtMs }

    fun recentNames(limit: Int = 6): List<String> = summaries().map { it.name }.distinct().take(limit)

    fun delete(id: String) = storage.delete(id)
}
