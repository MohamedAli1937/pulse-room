package engine

expect fun currentTimeMillis(): Long
expect fun formatDate(epochMs: Long): String
expect fun formatTime(epochMs: Long): String
