package dev.clipy.nutnut.logic

/**
 * Incremental parser for Server-Sent Events. Feed arbitrary chunks; complete
 * `data:` payloads are delivered to [onData]. Empty payloads are skipped.
 */
class SseParser {
    private val buffer = StringBuilder()

    fun append(chunk: String, onData: (String) -> Unit) {
        buffer.append(chunk)
        while (true) {
            val newline = buffer.indexOf("\n")
            if (newline < 0) return
            val line = buffer.substring(0, newline).trimEnd('\r')
            buffer.delete(0, newline + 1)
            if (!line.startsWith("data:")) continue
            val data = line.removePrefix("data:").trim()
            if (data.isNotEmpty()) onData(data)
        }
    }
}
