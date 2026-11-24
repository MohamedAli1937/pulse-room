package engine

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

val HOST_PORTS = listOf(8765, 9265, 7865, 11265, 21265)
val DISCOVERY_PORTS = listOf(8766, 9266, 7866, 11266, 21266)

const val REJECT_WRONG_CODE = "Wrong room code."

@Serializable
sealed interface ClientMessage {
    @Serializable @SerialName("join")
    data class Join(val roomCode: String, val clientId: String = "") : ClientMessage

    @Serializable @SerialName("set_status")
    data class SetStatus(val status: Status) : ClientMessage
}

@Serializable
sealed interface ServerMessage {
    @Serializable @SerialName("joined")
    data class Joined(val participantId: String, val topicName: String?, val nickname: String = "") : ServerMessage

    @Serializable @SerialName("status_accepted")
    data class StatusAccepted(val cooldownMs: Long) : ServerMessage

    @Serializable @SerialName("rejected")
    data class Rejected(val reason: String, val retryAfterMs: Long = 0) : ServerMessage

    @Serializable @SerialName("topic_changed")
    data class TopicChanged(val topicName: String) : ServerMessage

    @Serializable @SerialName("room_closed")
    data class RoomClosed(val reason: String = "ended") : ServerMessage

    @Serializable @SerialName("removed")
    data class Removed(val reason: String = "removed") : ServerMessage
}
