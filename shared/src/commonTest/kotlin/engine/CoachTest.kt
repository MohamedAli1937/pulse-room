package engine

import kotlin.test.Test
import kotlin.test.assertTrue

class CoachTest {
    private fun stats(confused: Boolean): LessonStats {
        val t1 = Topic("t1", "Easy", 0, 30_000)
        val t2 = Topic("t2", "Hard", 30_000, 60_000)
        val events = buildList {
            add(StatusEvent("a", "t1", Status.GOT_IT, 5_000))
            add(StatusEvent("a", "t2", if (confused) Status.LOST else Status.GOT_IT, 35_000))
        }
        return lessonStats(listOf(t1, t2), setOf("a"), events, emptyMap(), 60_000, 15_000)
    }

    @Test
    fun hardestAnswerNamesTheTopic() {
        assertTrue(LocalCoach.quickAnswer(QuickQuestion.HARDEST, stats(true)).contains("Hard"))
    }

    @Test
    fun nextTimeAnswerSuggestsRevisitingTheHardestTopic() {
        assertTrue(LocalCoach.quickAnswer(QuickQuestion.NEXT, stats(true)).contains("Revisit \"Hard\""))
    }

    @Test
    fun noConfusionGivesAReassuringAnswer() {
        assertTrue(LocalCoach.quickAnswer(QuickQuestion.HARDEST, stats(false)).contains("No topic"))
    }
}
