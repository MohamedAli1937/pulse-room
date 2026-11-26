package engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private fun sample(name: String, startedAt: Long = 1_000L) = LessonSnapshot(
    name = name,
    startedAtMs = startedAt,
    demo = false,
    topics = listOf(Topic("t1", "Fractions", 0, 60_000), Topic("t2", "Equations", 60_000, 120_000)),
    events = listOf(
        StatusEvent("a", "t1", Status.GOT_IT, 20_000),
        StatusEvent("a", "t2", Status.LOST, 80_000),
        StatusEvent("b", "t2", Status.LOST, 85_000),
    ),
    participants = setOf("a", "b"),
    presence = mapOf("a" to listOf(Interval(0)), "b" to listOf(Interval(0))),
)

class LessonRepositoryTest {
    @Test
    fun savedLessonsComeBackNewestFirst() {
        val repo = LessonRepository(MemoryLessonStorage())
        repo.save(LessonRecord("1", sample("Older", startedAt = 1_000)))
        repo.save(LessonRecord("2", sample("Newer", startedAt = 9_000)))

        val list = repo.summaries()
        assertEquals(listOf("Newer", "Older"), list.map { it.name })
        assertEquals(2, list[0].topics)
        assertEquals(2, list[0].students)
        assertEquals(120, list[0].durationSec)
        assertEquals(sample("Older", 1_000), repo.load("1")?.snapshot)
    }

    @Test
    fun deletedLessonsDisappearAndRecentNamesAreDistinct() {
        val repo = LessonRepository(MemoryLessonStorage())
        repo.save(LessonRecord("1", sample("Math", 1_000)))
        repo.save(LessonRecord("2", sample("Math", 2_000)))
        repo.save(LessonRecord("3", sample("Physics", 3_000)))
        assertEquals(listOf("Physics", "Math"), repo.recentNames())
        repo.delete("3")
        assertEquals(listOf("Math"), repo.recentNames())
    }
}
