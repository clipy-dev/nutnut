package dev.clipy.nutnut.ui.sessions

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.clipy.nutnut.NutNutApp
import dev.clipy.nutnut.R
import dev.clipy.nutnut.data.MonotonicClock
import dev.clipy.nutnut.data.db.ChatSession
import dev.clipy.nutnut.ui.components.Win98Button
import dev.clipy.nutnut.ui.components.Win98Dialog
import dev.clipy.nutnut.ui.components.WinText
import dev.clipy.nutnut.ui.components.bevel
import dev.clipy.nutnut.ui.theme.Win98Colors
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

class SessionListViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as NutNutApp).container
    val sessions = container.db.chat().observeSessions()
    var selected by mutableStateOf<String?>(null)
    var confirmDelete by mutableStateOf<ChatSession?>(null)
    var notice by mutableStateOf<String?>(null)

    fun create(onOpen: (String) -> Unit) {
        val provider = container.providers.active()
        if (provider == null) {
            notice = getApplication<Application>().getString(R.string.need_provider)
            return
        }
        viewModelScope.launch {
            val id = UUID.randomUUID().toString()
            val now = MonotonicClock.next()
            val title = getApplication<Application>().getString(R.string.session_default_title)
            container.db.chat().insertSession(
                ChatSession(
                    id = id,
                    title = title,
                    createdAt = now,
                    updatedAt = now,
                    providerId = provider.id,
                ),
            )
            onOpen(id)
        }
    }

    fun deleteSelected() {
        val session = confirmDelete ?: return
        viewModelScope.launch {
            container.db.chat().deleteSession(session.id)
            if (selected == session.id) selected = null
            confirmDelete = null
        }
    }
}

@Composable
fun SessionListContent(
    onOpen: (String) -> Unit,
    vm: SessionListViewModel = viewModel(),
) {
    val sessions by vm.sessions.collectAsState(initial = emptyList())
    Column(Modifier.fillMaxSize()) {
        if (sessions.isEmpty()) {
            WinText(stringResource(R.string.sessions_empty), modifier = Modifier.weight(1f))
        } else {
            LazyColumn(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Win98Colors.canvas)
                    .bevel(sunken = true),
            ) {
                items(sessions, key = { it.id }) { session ->
                    val selected = session.id == vm.selected
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .background(if (selected) Win98Colors.navy else Win98Colors.canvas)
                            .clickable { vm.selected = session.id }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        WinText(
                            session.title,
                            color = if (selected) Win98Colors.white else Win98Colors.text,
                            maxLines = 1,
                        )
                        WinText(
                            formatTime(session.updatedAt),
                            color = if (selected) Win98Colors.white else Win98Colors.shadow,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row {
            Win98Button(
                text = stringResource(R.string.new_session),
                onClick = { vm.create(onOpen) },
                primary = true,
            )
            Spacer(Modifier.weight(1f))
            Win98Button(
                text = stringResource(R.string.open_session),
                onClick = { vm.selected?.let(onOpen) },
                enabled = vm.selected != null,
            )
            Spacer(Modifier.padding(4.dp))
            Win98Button(
                text = stringResource(R.string.delete),
                onClick = {
                    vm.confirmDelete = sessions.firstOrNull { it.id == vm.selected }
                },
                enabled = vm.selected != null,
            )
        }
    }
    val pending = vm.confirmDelete
    if (pending != null) {
        Win98Dialog(
            title = stringResource(R.string.delete_session_title),
            body = stringResource(R.string.delete_session_body, pending.title),
            onDismiss = { vm.confirmDelete = null },
        ) {
            Win98Button(text = stringResource(R.string.cancel), onClick = { vm.confirmDelete = null })
            Win98Button(
                text = stringResource(R.string.delete),
                onClick = vm::deleteSelected,
                primary = true,
            )
        }
    }
    val notice = vm.notice
    if (notice != null) {
        Win98Dialog(
            title = stringResource(R.string.error_title),
            body = notice,
            onDismiss = { vm.notice = null },
        ) {
            Win98Button(text = stringResource(R.string.ok), onClick = { vm.notice = null }, primary = true)
        }
    }
}

private fun formatTime(millis: Long): String {
    val formatter = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm").withLocale(Locale.TAIWAN)
    return formatter.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))
}
