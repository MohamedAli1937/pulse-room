package engine

import kotlin.test.Test
import kotlin.test.assertEquals

class LessonRepositoryTest {
    @Test
    fun savedLessonsComeBackNewestFirst() {
        val repo = LessonRepository(MemoryLessonStorage())
        repo.save(LessonRecord("1", sampleSnapshot("Older", startedAt = 1_000)))
        repo.save(LessonRecord("2", sampleSnapshot("Newer", startedAt = 9_000)))

        val list = repo.summaries()
        assertEquals(listOf("Newer", "Older"), list.map { it.name })
        assertEquals(2, list[0].topics)
        assertEquals(2, list[0].students)
        assertEquals(120, list[0].durationSec)
        assertEquals(sampleSnapshot("Older", 1_000), repo.load("1")?.snapshot)
    }

    @Test
    fun deletedLessonsDisappearAndRecentNamesAreDistinct() {
        val repo = LessonRepository(MemoryLessonStorage())
        repo.save(LessonRecord("1", sampleSnapshot("Math", 1_000)))
        repo.save(LessonRecord("2", sampleSnapshot("Math", 2_000)))
        repo.save(LessonRecord("3", sampleSnapshot("Physics", 3_000)))
        assertEquals(listOf("Physics", "Math"), repo.recentNames())
        repo.delete("3")
        assertEquals(listOf("Math"), repo.recentNames())
    }
}
