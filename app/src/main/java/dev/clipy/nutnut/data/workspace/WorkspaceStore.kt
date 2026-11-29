package dev.clipy.nutnut.data.workspace

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class WorkspaceStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("nutnut.settings", Context.MODE_PRIVATE)
    private val _uri = MutableStateFlow(read())
    val uri: StateFlow<Uri?> = _uri.asStateFlow()
    private val _label = MutableStateFlow(labelOf(_uri.value))
    val label: StateFlow<String> = _label.asStateFlow()

    fun hasAccess(): Boolean {
        val current = _uri.value ?: return false
        return context.contentResolver.persistedUriPermissions.any { permission ->
            permission.uri == current && permission.isReadPermission && permission.isWritePermission
        }
    }

    fun persist(uri: Uri) {
        val resolver = context.contentResolver
        val previous = _uri.value
        if (previous != null && previous != uri) {
            runCatching {
                resolver.releasePersistableUriPermission(previous, PERSIST_FLAGS)
            }
        }
        resolver.takePersistableUriPermission(uri, PERSIST_FLAGS)
        prefs.edit().putString(KEY_URI, uri.toString()).apply()
        _uri.value = uri
        _label.value = labelOf(uri)
    }

    private fun read(): Uri? {
        val raw = prefs.getString(KEY_URI, null) ?: return null
        return runCatching { Uri.parse(raw) }.getOrNull()
    }

    companion object {
        private const val KEY_URI = "workspace_uri"
        const val PERSIST_FLAGS =
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION

        fun labelOf(uri: Uri?): String {
            if (uri == null) return ""
            val segment = uri.lastPathSegment ?: return "工作區"
            val decoded = Uri.decode(segment)
            return decoded.substringAfter(':').ifBlank { decoded }
        }
    }
}
