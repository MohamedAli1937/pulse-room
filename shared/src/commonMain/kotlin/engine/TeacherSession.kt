package engine

interface TeacherSession {
    val host: LessonController
    fun stop()
}
