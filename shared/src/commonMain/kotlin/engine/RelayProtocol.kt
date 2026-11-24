package engine

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

const val RELAY_PORT = 8787

const val DEFAULT_RELAY_URL = "ws://localhost:8787"

@Serializable
sealed interface HostFrame {
    @Serializable @SerialName("register")
    data class Register(val code: String) : HostFrame

    @Serializable @SerialName("to")
    data class To(val conn: String, val payload: String) : HostFrame

    @Serializable @SerialName("all")
    data class All(val payload: String) : HostFrame

    @Serializable @SerialName("close")
    data class Close(val conn: String) : HostFrame
}

@Serializable
sealed interface RelayFrame {
    @Serializable @SerialName("registered")
    data class Registered(val ok: Boolean, val reason: String = "") : RelayFrame

    @Serializable @SerialName("from")
    data class From(val conn: String, val payload: String) : RelayFrame

    @Serializable @SerialName("gone")
    data class Gone(val conn: String) : RelayFrame
}
