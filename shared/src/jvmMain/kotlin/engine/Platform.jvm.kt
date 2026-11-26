package engine

import java.util.Calendar

actual fun currentTimeMillis(): Long = System.currentTimeMillis()

private fun two(n: Int) = n.toString().padStart(2, '0')

actual fun formatDate(epochMs: Long): String {
    val c = Calendar.getInstance().apply { timeInMillis = epochMs }
    return "${two(c.get(Calendar.DAY_OF_MONTH))}/${two(c.get(Calendar.MONTH) + 1)}/${c.get(Calendar.YEAR)}"
}

actual fun formatTime(epochMs: Long): String {
    val c = Calendar.getInstance().apply { timeInMillis = epochMs }
    return "${two(c.get(Calendar.HOUR_OF_DAY))}:${two(c.get(Calendar.MINUTE))}"
}
