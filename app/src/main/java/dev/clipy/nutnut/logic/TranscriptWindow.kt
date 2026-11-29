package dev.clipy.nutnut.logic

data class TranscriptLine(
    val role: String,
    val content: String,
    val toolCallId: String? = null,
    val toolName: String? = null,
    val toolCallsJson: String? = null,
)

/**
 * Keeps the newest [limit] lines. Drops a leading tool result whose assistant
 * message (the one that requested the tool) fell outside the window, so the
 * request stays valid for Chat Completions.
 */
fun trimTranscript(lines: List<TranscriptLine>, limit: Int = 40): List<TranscriptLine> {
    if (lines.size <= limit) return lines
    val sliced = lines.takeLast(limit).toMutableList()
    while (sliced.firstOrNull()?.role == "tool") {
        sliced.removeAt(0)
    }
    return sliced
}
