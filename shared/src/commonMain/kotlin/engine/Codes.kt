package engine

const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
const val CODE_LENGTH = 8

fun newRoomCode(): String = (1..CODE_LENGTH).map { CODE_ALPHABET.random() }.joinToString("")

fun normalizeCode(input: String): String = input.uppercase().filter { it.isLetterOrDigit() }

fun formatCode(code: String): String =
    if (code.length == CODE_LENGTH) code.substring(0, 4) + "-" + code.substring(4) else code

fun isValidCode(code: String): Boolean = code.length == CODE_LENGTH && code.all { it in CODE_ALPHABET }

data class JoinLink(val code: String, val hosts: List<String>, val port: Int) {
    fun toUri(): String = "pulse://join?c=$code&h=${hosts.joinToString(",")}&p=$port"

    companion object {
        fun parse(text: String): JoinLink? {
            val t = text.trim()
            if (t.startsWith("pulse://join?")) {
                val params = t.removePrefix("pulse://join?").split("&").mapNotNull { part ->
                    val i = part.indexOf('=')
                    if (i < 0) null else part.substring(0, i) to part.substring(i + 1)
                }.toMap()
                val code = normalizeCode(params["c"] ?: return null)
                if (!isValidCode(code)) return null
                val hosts = (params["h"] ?: "").split(",").filter { it.isNotBlank() }
                return JoinLink(code, hosts, params["p"]?.toIntOrNull() ?: 0)
            }
            val code = normalizeCode(t)
            return if (isValidCode(code)) JoinLink(code, emptyList(), 0) else null
        }
    }
}
