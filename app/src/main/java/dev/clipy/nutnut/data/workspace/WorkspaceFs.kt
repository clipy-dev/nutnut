package dev.clipy.nutnut.data.workspace

import android.content.Context
import androidx.documentfile.provider.DocumentFile
import dev.clipy.nutnut.logic.applySingleReplace
import dev.clipy.nutnut.logic.decodeUtf8Text
import dev.clipy.nutnut.logic.normalizeRelativePath
import dev.clipy.nutnut.logic.sliceLines
import dev.clipy.nutnut.logic.ReplaceResult
import java.io.IOException

data class WorkspaceEntry(
    val name: String,
    val relativePath: String,
    val directory: Boolean,
    val size: Long,
)

data class DirListing(
    val error: String? = null,
    val entries: List<WorkspaceEntry> = emptyList(),
)

class WorkspaceFs(
    private val context: Context,
    private val store: WorkspaceStore,
) {
    fun listDir(path: String): String {
        val listing = list(path)
        if (listing.error != null) return listing.error
        if (listing.entries.isEmpty()) return "（空目錄）"
        val shown = listing.entries.take(MAX_LIST)
        val body = shown.joinToString("\n") { entry ->
            if (entry.directory) "${entry.name}/" else "${entry.name}  ${entry.size}"
        }
        val extra = listing.entries.size - shown.size
        return if (extra > 0) "$body\n（還有 $extra 個項目）" else body
    }

    fun list(path: String): DirListing {
        val located = locate(path)
        val found = when (located) {
            is Located.Found -> located
            Located.Escape -> return DirListing(error = "路徑超出工作區。")
            Located.Missing -> return DirListing(error = "找不到路徑。")
            Located.NoWorkspace -> return DirListing(error = NO_WORKSPACE)
        }
        if (!found.file.isDirectory) return DirListing(error = "這不是資料夾。")
        val children = found.file.listFiles()?.toList().orEmpty()
        val entries = children.mapNotNull { child ->
            val name = child.name ?: return@mapNotNull null
            val relative = if (found.relative.isEmpty()) name else "${found.relative}/$name"
            WorkspaceEntry(
                name = name,
                relativePath = relative,
                directory = child.isDirectory,
                size = if (child.isDirectory) 0L else child.length(),
            )
        }.sortedWith(compareBy<WorkspaceEntry> { !it.directory }.thenBy { it.name.lowercase() })
        return DirListing(entries = entries)
    }

    fun readFile(path: String, offset: Int, limit: Int): String {
        val located = locate(path)
        val found = when (located) {
            is Located.Found -> located
            Located.Escape -> return "路徑超出工作區。"
            Located.Missing -> return "找不到檔案。"
            Located.NoWorkspace -> return NO_WORKSPACE
        }
        if (found.file.isDirectory) return "這是資料夾，請改用 list_dir。"
        val text = readText(found.file, MAX_READ_BYTES) ?: return "不是 UTF-8 文字檔，或檔案太大。"
        return sliceLines(text, offset = offset.coerceAtLeast(1), limit = if (limit <= 0) 200 else limit)
    }

    fun readPreview(path: String): String {
        val located = locate(path)
        val found = when (located) {
            is Located.Found -> located
            Located.Escape -> return "路徑超出工作區。"
            Located.Missing -> return "找不到檔案。"
            Located.NoWorkspace -> return NO_WORKSPACE
        }
        if (found.file.isDirectory) return "這是資料夾。"
        if (found.file.length() > MAX_PREVIEW_BYTES) return "檔案超過預覽大小，請讓代理用讀取工具分段查看。"
        return readText(found.file, MAX_PREVIEW_BYTES.toInt()) ?: "這個檔案不是 UTF-8 文字，無法預覽。"
    }

    fun writeFile(path: String, content: String): String {
        if (content.length > MAX_WRITE_CHARS) return "內容超過上限（$MAX_WRITE_CHARS 字元）。"
        val placed = placeFile(path)
        val ready = when (placed) {
            is Placed.Ready -> placed
            Placed.Escape -> return "路徑超出工作區。"
            Placed.Invalid -> return "請提供檔案路徑。"
            Placed.Failed -> return "無法建立檔案。"
            Placed.NoWorkspace -> return NO_WORKSPACE
        }
        return try {
            writeText(ready.file, content)
            "已寫入 ${ready.relative}"
        } catch (error: IOException) {
            "寫入失敗：${error.message ?: "IO"}"
        }
    }

    fun editFile(path: String, old: String, new: String): String {
        val located = locate(path)
        val found = when (located) {
            is Located.Found -> located
            Located.Escape -> return "路徑超出工作區。"
            Located.Missing -> return "找不到檔案。"
            Located.NoWorkspace -> return NO_WORKSPACE
        }
        if (found.file.isDirectory) return "這是資料夾。"
        val text = readText(found.file, MAX_READ_BYTES) ?: return "不是 UTF-8 文字檔，或檔案太大。"
        return when (val replaced = applySingleReplace(text, old, new)) {
            ReplaceResult.EmptyOld -> "要比對的原文是空的。"
            ReplaceResult.NotFound -> "找不到要比對的原文。"
            ReplaceResult.Ambiguous -> "原文出現超過一次，沒有修改。請提供更多上下文。"
            is ReplaceResult.Ok -> {
                if (replaced.text.length > MAX_WRITE_CHARS) return "修改後的內容超過上限。"
                try {
                    writeText(found.file, replaced.text)
                    "已更新 ${found.relative}"
                } catch (error: IOException) {
                    "寫入失敗：${error.message ?: "IO"}"
                }
            }
        }
    }

    fun search(path: String, query: String): String {
        if (query.isBlank()) return "請提供查詢字串。"
        val located = locate(path.ifBlank { "" })
        val found = when (located) {
            is Located.Found -> located
            Located.Escape -> return "路徑超出工作區。"
            Located.Missing -> return "找不到路徑。"
            Located.NoWorkspace -> return NO_WORKSPACE
        }
        val hits = mutableListOf<String>()
        var visited = 0
        fun walk(file: DocumentFile, relative: String, depth: Int) {
            if (depth > MAX_DEPTH || hits.size >= MAX_HITS || visited >= MAX_VISIT) return
            if (file.isDirectory) {
                val children = file.listFiles() ?: return
                for (child in children) {
                    if (hits.size >= MAX_HITS || visited >= MAX_VISIT) return
                    val name = child.name ?: continue
                    val childRel = if (relative.isEmpty()) name else "$relative/$name"
                    walk(child, childRel, depth + 1)
                }
                return
            }
            visited += 1
            val name = file.name ?: return
            if (!isSearchable(name)) return
            if (file.length() > MAX_SEARCH_BYTES) return
            val text = readText(file, MAX_SEARCH_BYTES.toInt()) ?: return
            val lines = text.split('\n')
            for (index in lines.indices) {
                if (hits.size >= MAX_HITS) return
                val line = lines[index]
                if (line.contains(query, ignoreCase = true)) {
                    hits.add("$relative:${index + 1}: ${line.trim().take(200)}")
                }
            }
        }
        if (found.file.isFile) {
            walk(found.file, found.relative, 0)
        } else {
            walk(found.file, found.relative, 0)
        }
        if (hits.isEmpty()) {
            val truncated = if (visited >= MAX_VISIT) "（已達搜尋上限）" else ""
            return "沒有相符內容。$truncated"
        }
        val tail = if (hits.size >= MAX_HITS || visited >= MAX_VISIT) "\n（結果已截斷）" else ""
        return hits.joinToString("\n") + tail
    }

    private fun locate(path: String): Located {
        val root = rootOrNull() ?: return Located.NoWorkspace
        val norm = normalizeRelativePath(path) ?: return Located.Escape
        if (norm.isEmpty()) return Located.Found(root, "")
        var current = root
        for (part in norm.split('/')) {
            current = current.findFile(part) ?: return Located.Missing
        }
        return Located.Found(current, norm)
    }

    private fun placeFile(path: String): Placed {
        val root = rootOrNull() ?: return Placed.NoWorkspace
        val norm = normalizeRelativePath(path) ?: return Placed.Escape
        if (norm.isEmpty()) return Placed.Invalid
        val parts = norm.split('/')
        var dir = root
        var rel = ""
        for (part in parts.dropLast(1)) {
            val existing = dir.findFile(part)
            dir = when {
                existing == null -> dir.createDirectory(part) ?: return Placed.Failed
                existing.isDirectory -> existing
                else -> return Placed.Failed
            }
            rel = if (rel.isEmpty()) part else "$rel/$part"
        }
        val name = parts.last()
        val existing = dir.findFile(name)
        if (existing != null) {
            if (existing.isDirectory) return Placed.Failed
            val relative = if (rel.isEmpty()) name else "$rel/$name"
            return Placed.Ready(existing, relative)
        }
        val created = dir.createFile("application/octet-stream", name) ?: return Placed.Failed
        val actualName = created.name ?: name
        val relative = if (rel.isEmpty()) actualName else "$rel/$actualName"
        return Placed.Ready(created, relative)
    }

    private fun rootOrNull(): DocumentFile? {
        if (!store.hasAccess()) return null
        val uri = store.uri.value ?: return null
        return DocumentFile.fromTreeUri(context, uri)
    }

    private fun readText(file: DocumentFile, maxBytes: Int): String? {
        val length = file.length()
        if (length > maxBytes) return null
        val bytes = try {
            context.contentResolver.openInputStream(file.uri)?.use { input ->
                val buffer = ByteArray(maxBytes + 1)
                var offset = 0
                while (offset < buffer.size) {
                    val read = input.read(buffer, offset, buffer.size - offset)
                    if (read < 0) break
                    offset += read
                }
                if (offset > maxBytes) return null
                buffer.copyOf(offset)
            }
        } catch (_: IOException) {
            return null
        } ?: return null
        return decodeUtf8Text(bytes)
    }

    private fun writeText(file: DocumentFile, content: String) {
        val stream = context.contentResolver.openOutputStream(file.uri)
            ?: throw IOException("無法開啟輸出")
        stream.use { it.write(content.toByteArray(Charsets.UTF_8)) }
    }

    private fun isSearchable(name: String): Boolean {
        val ext = name.substringAfterLast('.', missingDelimiterValue = "")
        if (ext == name) return true
        return ext.lowercase() in TEXT_EXT
    }

    private sealed interface Located {
        data class Found(val file: DocumentFile, val relative: String) : Located
        data object Missing : Located
        data object Escape : Located
        data object NoWorkspace : Located
    }

    private sealed interface Placed {
        data class Ready(val file: DocumentFile, val relative: String) : Placed
        data object Escape : Placed
        data object Invalid : Placed
        data object Failed : Placed
        data object NoWorkspace : Placed
    }

    companion object {
        const val NO_WORKSPACE = "沒有可用的工作區。請在設定裡重新選擇資料夾。"
        private const val MAX_LIST = 200
        private const val MAX_READ_BYTES = 512_000
        private const val MAX_PREVIEW_BYTES = 100_000L
        private const val MAX_WRITE_CHARS = 200_000
        private const val MAX_SEARCH_BYTES = 65_536L
        private const val MAX_HITS = 40
        private const val MAX_VISIT = 300
        private const val MAX_DEPTH = 8
        private val TEXT_EXT = setOf(
            "txt", "md", "markdown", "kt", "kts", "java", "json", "xml", "gradle",
            "properties", "py", "js", "ts", "tsx", "jsx", "html", "css", "yaml", "yml",
            "toml", "csv", "log", "sh", "c", "cc", "cpp", "h", "hpp", "rs", "go", "rb",
            "swift", "sql", "ini", "cfg", "gitignore", "lua", "php", "dart", "sbt",
        )
    }
}
