package engine

import java.io.File

actual class FileLessonStorage actual constructor(dirPath: String) : LessonStorage {
    private val dir = File(dirPath).also { it.mkdirs() }
    private fun file(id: String) = File(dir, "$id.json")

    override fun ids(): List<String> =
        dir.listFiles()?.filter { it.extension == "json" }?.map { it.nameWithoutExtension }.orEmpty()

    override fun read(id: String): String? =
        runCatching { file(id).takeIf { it.exists() }?.readText() }.getOrNull()

    override fun write(id: String, text: String) { runCatching { file(id).writeText(text) } }

    override fun delete(id: String) { runCatching { file(id).delete() } }
}
