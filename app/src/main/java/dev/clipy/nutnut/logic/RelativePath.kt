package dev.clipy.nutnut.logic

/**
 * Normalizes a workspace-relative path.
 * Returns null when the path is absolute or would escape the workspace root.
 * An empty string means the workspace root.
 */
fun normalizeRelativePath(raw: String): String? {
    val trimmed = raw.trim().replace('\\', '/')
    if (trimmed.isEmpty() || trimmed == ".") return ""
    if (trimmed.startsWith("/") || trimmed.startsWith("~")) return null
    val parts = mutableListOf<String>()
    for (segment in trimmed.split('/')) {
        if (segment.isEmpty() || segment == ".") continue
        if (segment == "..") {
            if (parts.isEmpty()) return null
            parts.removeAt(parts.lastIndex)
            continue
        }
        if (segment.indexOf('\u0000') >= 0) return null
        parts.add(segment)
    }
    return parts.joinToString("/")
}
