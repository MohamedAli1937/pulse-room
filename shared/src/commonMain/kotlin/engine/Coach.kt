package engine

enum class QuickQuestion(val label: String) {
    HARDEST("Which topic was hardest?"),
    FOLLOW_UP("Who needs follow-up?"),
    ATTENDANCE("How was attendance?"),
    NEXT("What should I change next time?"),
}

/** Answers that need no internet and no AI: they only rephrase the report's numbers. */
object LocalCoach {
    fun quickAnswer(q: QuickQuestion, s: LessonStats): String = when (q) {
        QuickQuestion.HARDEST -> {
            val h = s.hardest
            if (h == null) "No topic showed confusion in this lesson."
            else "\"${h.topicName}\" was the hardest topic. Students who answered were Lost or Unsure " +
                "${h.confusionPct}% of the time. The most students Lost at once was ${h.peakLost}, " +
                "${formatDuration(h.peakLostAtSec)} into the topic."
        }
        QuickQuestion.FOLLOW_UP ->
            if (s.lostInMultipleTopics == 0 && s.neverResponded == 0) {
                "Nobody was Lost in more than one topic, and everyone responded at least once."
            } else {
                "${s.lostInMultipleTopics} students were Lost in two or more topics, and ${s.neverResponded} never responded. " +
                    "The app does not show who they are, so a short check-in with the whole class on the hardest topic may help."
            }
        QuickQuestion.ATTENDANCE -> {
            val a = s.attendance
            "Peak attendance was ${a.peakPresent}. ${a.stayedWholeLesson} stayed the whole lesson, " +
                "${a.arrivedLate} arrived late, ${a.leftEarly} left early and ${a.rejoined} left and came back."
        }
        QuickQuestion.NEXT -> {
            val ideas = mutableListOf<String>()
            s.hardest?.let {
                ideas += "Revisit \"${it.topicName}\" at the start of the next lesson, especially the part around " +
                    "${formatDuration(it.peakLostAtSec)}, where most students were lost."
            }
            s.topics.firstOrNull { it.everLost >= 3 && it.recovered * 2 < it.everLost }?.let {
                ideas += "In \"${it.topicName}\" few students who got Lost later said Got it. " +
                    "A quick check after re-explaining could show whether the new explanation worked."
            }
            s.topics.firstOrNull { it.lowResponse }?.let {
                ideas += "Fewer than half the students responded in \"${it.topicName}\". " +
                    "Remind them how to respond, so the numbers are more reliable."
            }
            s.easiest?.let { ideas += "\"${it.topicName}\" went well, so consider what you did there that you could reuse." }
            if (ideas.isEmpty()) "Nothing stands out in these numbers. Keep going." else ideas.joinToString("\n") { "• $it" }
        }
    }
}
