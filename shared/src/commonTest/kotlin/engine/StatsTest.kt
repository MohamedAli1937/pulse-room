package engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StatsTest {
    @Test
    fun topicStatsCountsResponsesConfusionAndRecovery() {
        val topic = Topic("t1", "Loops", 0, 60_000)
        val events = listOf(
            StatusEvent("a", "t1", Status.LOST, 10_000),
            StatusEvent("a", "t1", Status.GOT_IT, 40_000),
            StatusEvent("b", "t1", Status.LOST, 10_000),
        )
        val s = topicStats(topic, setOf("a", "b", "c"), events, 60_000, emptyMap(), emptyMap(), 15_000)
        assertEquals(3, s.present)
        assertEquals(2, s.responded)
        assertEquals(75, s.confusionPct)
        assertEquals(2, s.peakLost)
        assertEquals(2, s.everLost)
        assertEquals(1, s.recovered)
    }

    @Test
    fun hardestAndEasiestTopics() {
        val t1 = Topic("t1", "Easy", 0, 30_000)
        val t2 = Topic("t2", "Hard", 30_000, 60_000)
        val events = listOf(
            StatusEvent("a", "t1", Status.GOT_IT, 5_000),
            StatusEvent("a", "t2", Status.LOST, 35_000),
        )
        val stats = lessonStats(listOf(t1, t2), setOf("a"), events, 60_000, emptyMap(), emptyMap(), 15_000)
        assertEquals("t2", stats.hardest?.topic?.id)
        assertEquals("t1", stats.easiest?.topic?.id)
    }

    @Test
    fun noHardestTopicWhenNobodyIsConfused() {
        val t1 = Topic("t1", "Easy", 0, 30_000)
        val events = listOf(StatusEvent("a", "t1", Status.GOT_IT, 5_000))
        val stats = lessonStats(listOf(t1), setOf("a"), events, 30_000, emptyMap(), emptyMap(), 15_000)
        assertNull(stats.hardest)
    }
}
