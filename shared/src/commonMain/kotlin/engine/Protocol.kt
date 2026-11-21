package engine

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed interface ClientMessage {
    @Serializable @SerialName("join")
    data class Join(val roomCode: String) : ClientMessage

    @Serializable @SerialName("set_status")
    data class SetStatus(val status: Status) : ClientMessage
}

@Serializable
sealed interface ServerMessage {
    @Serializable @SerialName("joined")
    data class Joined(val participantId: String, val topicName: String?) : ServerMessage

    @Serializable @SerialName("status_accepted")
    data class StatusAccepted(val nextChangeAllowedAtMs: Long) : ServerMessage

    @Serializable @SerialName("rejected")
    data class Rejected(val reason: String, val retryAfterMs: Long = 0) : ServerMessage

    @Serializable @SerialName("topic_changed")
    data class TopicChanged(val topicName: String) : ServerMessage
}