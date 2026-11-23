package engine

expect fun <T> locked(lock: Any, block: () -> T): T
