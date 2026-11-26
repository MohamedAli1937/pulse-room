package engine

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.TimeSource

class OnlineSession(relayUrl: String) : TeacherSession {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val origin = TimeSource.Monotonic.markNow()
    override val host = LessonHost(scope, now = { origin.elapsedNow().inWholeMilliseconds })
    private val relay = RelayTransport(host, scope, relayUrl)
    private var stopped = false

    fun start() {
        host.attach(relay)
        relay.start()
    }

    override fun stop() {
        if (stopped) return
        stopped = true
        relay.broadcast(ServerMessage.RoomClosed())
        CoroutineScope(Dispatchers.Default).launch {
            delay(500)
            relay.stop()
            scope.cancel()
        }
    }
}
