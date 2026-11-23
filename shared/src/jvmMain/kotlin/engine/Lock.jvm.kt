package engine

actual fun <T> locked(lock: Any, block: () -> T): T = synchronized(lock) { block() }
