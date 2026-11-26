package engine

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

class DemoTransport : HostTransport {
    private val lock = Any()
    private val removed = mutableSetOf<String>()
    override val port = 0
    override fun addresses(): List<String> = emptyList()
    override fun broadcast(message: ServerMessage) {}
    override fun send(connectionId: String, message: ServerMessage) {
        if (message is ServerMessage.Removed) locked(lock) { removed += connectionId }
    }
    override fun close(connectionId: String) {}
    fun wasRemoved(connectionId: String): Boolean = locked(lock) { connectionId in removed }
}

class DemoDirector(
    private val host: LessonHost,
    private val scope: CoroutineScope,
    private val simNow: () -> Long,
    private val speed: Int,
    private val transport: DemoTransport,
) {
    private class Plan(val arriveMs: Long, val leaveMs: Long? = null, val returnMs: Long? = null)

    private val jobs = mutableListOf<Job>()
    private var autoplayJob: Job? = null

    private fun buildPlans(): List<Plan> {
        val list = mutableListOf<Plan>()
        repeat(18) { i ->
            val arrive = Random.nextLong(2_000, 25_000)
            list += when (i) {
                0, 1 -> Plan(arrive, leaveMs = 570_000)                       
                2, 3 -> Plan(arrive, leaveMs = 330_000, returnMs = 490_000)  
                else -> Plan(arrive)
            }
        }
        listOf(250_000L, 280_000L, 320_000L, 360_000L, 520_000L, 535_000L).forEach { list += Plan(it) } 
        return list
    }

    private fun pick(topicsStarted: Int, last: Status?): Status {
        if (last == Status.LOST && Random.nextInt(100) < 45) return Status.GOT_IT
        val (got, unsure) = when (topicsStarted % 3) {
            1 -> 70 to 20 
            2 -> 25 to 30   
            else -> 50 to 30
        }
        val r = Random.nextInt(100)
        return when {
            r < got -> Status.GOT_IT
            r < got + unsure -> Status.UNSURE
            else -> Status.LOST
        }
    }

    fun start() {
        buildPlans().forEachIndexed { i, plan ->
            jobs += scope.launch {
                val device = "demo-device-$i"
                val conn = "demo-conn-$i"
                var connected = false
                var nextAction = 0L
                var last: Status? = null
                while (isActive) {
                    delay(4_000L / speed)
                    if (transport.wasRemoved(conn) || host.state.value.ended) return@launch
                    val t = simNow()
                    if (!connected) {
                        val shouldBeIn = t >= plan.arriveMs &&
                            (plan.leaveMs == null || t < plan.leaveMs || (plan.returnMs != null && t >= plan.returnMs))
                        if (shouldBeIn) {
                            host.onMessage(conn, ClientMessage.Join(host.state.value.code, device))
                            connected = true
                            nextAction = t + Random.nextLong(22_000, 50_000)
                        }
                    } else {
                        val leaving = plan.leaveMs != null && t >= plan.leaveMs &&
                            (plan.returnMs == null || t < plan.returnMs)
                        if (leaving) {
                            host.onDisconnected(conn)
                            connected = false
                        } else if (t >= nextAction) {
                            val state = host.state.value
                            if (state.topicName != null) {
                                val s = pick(state.topicsStarted, last)
                                last = s
                                host.onMessage(conn, ClientMessage.SetStatus(s))
                            }
                            nextAction = t + Random.nextLong(32_000, 80_000)
                        }
                    }
                }
            }
        }
    }

    fun startAutoplay() {
        if (autoplayJob != null) return
        autoplayJob = scope.launch {
            val base = simNow()
            val topics = listOf("Fractions" to 0L, "Equations" to 200_000L, "Graphs" to 470_000L)
            var next = 0
            while (isActive) {
                val t = simNow() - base
                if (next < topics.size && t >= topics[next].second) {
                    host.startTopic(topics[next].first)
                    next++
                }
                if (t >= 680_000L) {
                    host.endLesson()
                    break
                }
                delay(2_000L / speed)
            }
        }
    }

    fun stop() {
        jobs.forEach { it.cancel() }
        autoplayJob?.cancel()
    }
}

class DemoController(private val inner: LessonHost, private val director: DemoDirector) :
    LessonController by inner {
    override val isDemo: Boolean get() = true
    override fun startAutoplay() = director.startAutoplay()
}

class DemoSession(private val speed: Int = 6) : TeacherSession {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val realStart = currentTimeMillis()
    private val simNow: () -> Long = { (currentTimeMillis() - realStart) * speed }
    private val inner = LessonHost(scope, now = simNow, wallClock = { realStart }, demo = true)
    private val transport = DemoTransport()
    private val director = DemoDirector(inner, scope, simNow, speed, transport)
    override val host: LessonController = DemoController(inner, director)

    init {
        inner.attach(transport)
        inner.setLessonName("Demo lesson")
        director.start()
    }

    override fun stop() {
        director.stop()
        scope.cancel()
    }
}
