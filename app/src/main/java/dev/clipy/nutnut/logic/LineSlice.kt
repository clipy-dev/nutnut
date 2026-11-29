package dev.clipy.nutnut.logic

fun sliceLines(text: String, offset: Int, limit: Int, maxChars: Int = 20_000): String {
    val lines = text.split('\n')
    val start = (offset - 1).coerceAtLeast(0)
    if (start >= lines.size) {
        return "（超出行數，共 ${lines.size} 行）"
    }
    val count = limit.coerceIn(1, 400)
    val end = (start + count).coerceAtMost(lines.size)
    val body = buildString {
        for (index in start until end) {
            if (isNotEmpty()) append('\n')
            append(index + 1)
            append("| ")
            append(lines[index])
            if (length >= maxChars) {
                append("\n（輸出已截斷）")
                return toString()
            }
        }
    }
    val more = if (end < lines.size) "\n（尚有 ${lines.size - end} 行）" else ""
    return body + more
}
