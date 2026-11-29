package dev.clipy.nutnut.ui.chat

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.clipy.nutnut.NutNutApp
import dev.clipy.nutnut.R
import dev.clipy.nutnut.agent.toolLabel
import dev.clipy.nutnut.data.MonotonicClock
import dev.clipy.nutnut.data.db.ChatMessage
import dev.clipy.nutnut.data.db.MessageStatus
import dev.clipy.nutnut.data.db.Role
import dev.clipy.nutnut.data.provider.Provider
import dev.clipy.nutnut.ui.components.Win98Button
import dev.clipy.nutnut.ui.components.Win98Dialog
import dev.clipy.nutnut.ui.components.Win98Field
import dev.clipy.nutnut.ui.components.WinText
import dev.clipy.nutnut.ui.components.bevel
import dev.clipy.nutnut.ui.theme.Win98Colors
import kotlinx.coroutines.launch
import java.util.UUID

class ChatViewModel(app: Application, val sessionId: String) : AndroidViewModel(app) {
    private val container = (app as NutNutApp).container
    val messages = container.db.chat().observeMessages(sessionId)
    val session = container.db.chat().observeSession(sessionId)
    val providers = container.providers.providers
    val busySession = container.agent.busySession
    var draft by mutableStateOf("")
    var notice by mutableStateOf<String?>(null)
    var pickingProvider by mutableStateOf(false)

    fun send() {
        val text = draft.trim()
        if (text.isEmpty()) {
            notice = getApplication<Application>().getString(R.string.need_message)
            return
        }
        viewModelScope.launch {
            val current = container.db.chat().getSession(sessionId) ?: return@launch
            if (container.providers.byId(current.providerId) == null) {
                notice = getApplication<Application>().getString(R.string.err_provider_missing)
                return@launch
            }
            val token = container.agent.tryAcquire(sessionId)
            if (token == null) {
                notice = getApplication<Application>().getString(R.string.busy_elsewhere)
                return@launch
            }
            try {
                val defaultTitle = getApplication<Application>().getString(R.string.session_default_title)
                val title = if (current.title == defaultTitle) {
                    text.lineSequence().first().trim().take(18).ifBlank { defaultTitle }
                } else {
                    current.title
                }
                val now = MonotonicClock.next()
                container.db.chat().updateSessionMeta(sessionId, title, now)
                container.db.chat().insertMessage(
                    ChatMessage(
                        id = UUID.randomUUID().toString(),
                        sessionId = sessionId,
                        role = Role.USER,
                        content = text,
                        toolCallId = null,
                        toolName = null,
                        toolCallsJson = null,
                        createdAt = MonotonicClock.next(),
                        status = MessageStatus.COMPLETE,
                    ),
                )
                container.agent.startService(sessionId, token)
                draft = ""
            } catch (error: Exception) {
                container.agent.cancel()
                notice = error.message ?: "無法傳送"
            }
        }
    }

    fun stop() {
        container.agent.cancel()
    }

    fun useProvider(provider: Provider) {
        viewModelScope.launch {
            container.db.chat().setProvider(sessionId, provider.id, MonotonicClock.next())
            pickingProvider = false
        }
    }
}

@Composable
fun ChatContent(
    sessionId: String,
    vm: ChatViewModel = viewModel(
        key = sessionId,
        factory = chatFactory(sessionId),
    ),
) {
    val messages by vm.messages.collectAsState(initial = emptyList())
    val session by vm.session.collectAsState(initial = null)
    val providers by vm.providers.collectAsState()
    val busyId by vm.busySession.collectAsState()
    val runningHere = busyId == sessionId
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, messages.lastOrNull()?.content) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }
    val provider = providers.firstOrNull { it.id == session?.providerId }
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            WinText(
                text = provider?.let { "${it.name} · ${it.model}" }
                    ?: stringResource(R.string.provider_missing_short),
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            Win98Button(
                text = stringResource(R.string.switch_provider),
                onClick = { vm.pickingProvider = true },
                enabled = !runningHere,
                compact = true,
            )
        }
        Spacer(Modifier.heightIn(min = 6.dp))
        if (messages.isEmpty()) {
            WinText(
                stringResource(R.string.chat_empty),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Win98Colors.canvas)
                    .bevel(sunken = true)
                    .padding(8.dp),
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Win98Colors.canvas)
                    .bevel(sunken = true),
            ) {
                items(messages, key = { it.id }) { message ->
                    MessageRow(message)
                }
            }
        }
        Spacer(Modifier.heightIn(min = 6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Win98Field(
                value = vm.draft,
                onValueChange = { vm.draft = it },
                label = stringResource(R.string.draft_hint),
                singleLine = false,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            if (runningHere) {
                Win98Button(text = stringResource(R.string.stop), onClick = vm::stop, primary = true)
            } else {
                Win98Button(
                    text = stringResource(R.string.send),
                    onClick = vm::send,
                    enabled = busyId == null,
                    primary = true,
                )
            }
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
    if (vm.pickingProvider) {
        ProviderPickDialog(
            providers = providers,
            onPick = vm::useProvider,
            onClose = { vm.pickingProvider = false },
        )
    }
}

@Composable
private fun ProviderPickDialog(
    providers: List<Provider>,
    onPick: (Provider) -> Unit,
    onClose: () -> Unit,
) {
    Win98Dialog(
        title = stringResource(R.string.provider_dialog_title),
        body = if (providers.isEmpty()) {
            stringResource(R.string.no_providers)
        } else {
            stringResource(R.string.switch_provider)
        },
        onDismiss = onClose,
        extra = {
            Column(Modifier.padding(horizontal = 12.dp)) {
                providers.forEach { provider ->
                    WinText(
                        text = "${provider.name} · ${provider.model}",
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(provider) }
                            .padding(vertical = 6.dp),
                    )
                }
            }
        },
    ) {
        Win98Button(text = stringResource(R.string.cancel), onClick = onClose)
    }
}

@Composable
private fun MessageRow(message: ChatMessage) {
    val label = when (message.role) {
        Role.USER -> stringResource(R.string.role_user)
        Role.TOOL -> stringResource(R.string.role_tool) + " " + toolLabel(message.toolName ?: "")
        else -> stringResource(R.string.role_assistant)
    }
    val body = when {
        message.status == MessageStatus.STREAMING && message.content.isBlank() ->
            stringResource(R.string.streaming_placeholder)
        message.role == Role.ASSISTANT && message.content.isBlank() ->
            stringResource(R.string.empty_reply)
        else -> message.content
    }
    var expanded by remember(message.id) { mutableStateOf(message.role != Role.TOOL) }
    Column(
        Modifier
            .fillMaxWidth()
            .background(if (message.role == Role.USER) Win98Colors.face else Win98Colors.canvas)
            .clickable(enabled = message.role == Role.TOOL) { expanded = !expanded }
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        WinText(label, color = Win98Colors.navy, maxLines = 1)
        SelectionContainer {
            WinText(body, maxLines = if (expanded) Int.MAX_VALUE else 4)
        }
    }
}

private fun chatFactory(sessionId: String): androidx.lifecycle.ViewModelProvider.Factory {
    return object : androidx.lifecycle.ViewModelProvider.Factory {
        override fun <T : androidx.lifecycle.ViewModel> create(
            modelClass: Class<T>,
            extras: androidx.lifecycle.viewmodel.CreationExtras,
        ): T {
            val app = checkNotNull(
                extras[androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY],
            ) as Application
            @Suppress("UNCHECKED_CAST")
            return ChatViewModel(app, sessionId) as T
        }
    }
}
