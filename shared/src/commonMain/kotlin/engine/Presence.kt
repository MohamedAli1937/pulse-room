package engine

import kotlinx.serialization.Serializable

@Serializable
data class Interval(val from: Long, val to: Long? = null)

fun List<Interval>.isPresentAt(at: Long): Boolean =
    any { at >= it.from && (it.to == null || at <= it.to) }
