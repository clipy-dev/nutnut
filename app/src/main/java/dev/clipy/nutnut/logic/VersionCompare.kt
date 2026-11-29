package dev.clipy.nutnut.logic

/**
 * True when [remote] is a strictly newer dotted version than [current].
 * Accepts an optional leading "v". Pre-release suffixes (after '-') are ignored.
 * Unparseable strings are not treated as newer.
 */
fun isRemoteNewer(current: String, remote: String): Boolean {
    val currentParts = parseVersion(current) ?: return false
    val remoteParts = parseVersion(remote) ?: return false
    val width = maxOf(currentParts.size, remoteParts.size)
    for (index in 0 until width) {
        val left = currentParts.getOrElse(index) { 0 }
        val right = remoteParts.getOrElse(index) { 0 }
        if (right > left) return true
        if (right < left) return false
    }
    return false
}

fun parseVersion(raw: String): List<Int>? {
    var cleaned = raw.trim()
    if (cleaned.startsWith("v") || cleaned.startsWith("V")) {
        cleaned = cleaned.substring(1)
    }
    val main = cleaned.substringBefore('-').substringBefore('+')
    if (main.isEmpty()) return null
    val parts = main.split('.')
    if (parts.any { part -> part.isEmpty() || part.any { !it.isDigit() } }) return null
    return parts.map { it.toInt() }
}
