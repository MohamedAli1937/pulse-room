package engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StatsTest {
    @Test
    fun topicStatsCountsResponsesConfusionAndRecovery() {
        val topic = Topic("t1", "Loops", 0, 60_000)
        val events = listOf(
            StatusEvent("a", "t1", Status.LOST, 10_000),
            StatusEvent("a", "t1", Status.GOT_IT, 40_000),
            StatusEvent("b", "t1", Status.LOST, 10_000),
        )
        val s = lessonStats(listOf(topic), setOf("a", "b", "c"), events, emptyMap(), 60_000, 15_000).topics[0]
        assertEquals(3, s.present)
        assertEquals(2, s.responded)
        assertEquals(75, s.confusionPct)
        assertEquals(2, s.peakLost)
        assertEquals(2, s.everLost)
        assertEquals(1, s.recovered)
        assertEquals(30, s.medianRecoverySec)
    }

    @Test
    fun hardestAndEasiestTopics() {
        val t1 = Topic("t1", "Easy", 0, 30_000)
        val t2 = Topic("t2", "Hard", 30_000, 60_000)
        val events = listOf(
            StatusEvent("a", "t1", Status.GOT_IT, 5_000),
            StatusEvent("a", "t2", Status.LOST, 35_000),
        )
        val stats = lessonStats(listOf(t1, t2), setOf("a"), events, emptyMap(), 60_000, 15_000)
        assertEquals("Hard", stats.hardest?.topicName)
        assertEquals("Easy", stats.easiest?.topicName)
    }

    @Test
    fun noHardestTopicWhenNobodyIsConfused() {
        val t1 = Topic("t1", "Easy", 0, 30_000)
        val events = listOf(StatusEvent("a", "t1", Status.GOT_IT, 5_000))
        val stats = lessonStats(listOf(t1), setOf("a"), events, emptyMap(), 30_000, 15_000)
        assertNull(stats.hardest)
    }

    @Test
    fun attendanceLateEarlyAndRejoin() {
        val topic = Topic("t1", "Lesson", 0, 600_000)
        val presence = mapOf(
            "a" to listOf(Interval(0)),
            "b" to listOf(Interval(300_000)),
            "c" to listOf(Interval(0, 100_000)),
            "d" to listOf(Interval(0, 100_000), Interval(200_000)),
        )
        val stats = lessonStats(listOf(topic), setOf("a", "b", "c", "d"), emptyList(), presence, 600_000, 15_000)
        val a = stats.attendance
        assertEquals(1, a.arrivedLate)
        assertEquals(1, a.leftEarly)
        assertEquals(1, a.rejoined)
        assertEquals(1, a.stayedWholeLesson)
        assertEquals(3, a.peakPresent)
    }

    @Test
    fun statsExportAsJsonForTheFutureAssistant() {
        val topic = Topic("t1", "Loops", 0, 60_000)
        val stats = lessonStats(listOf(topic), setOf("a"), emptyList(), emptyMap(), 60_000, 15_000)
        assertTrue(stats.toJson().contains("\"attendance\""))
    }
}
