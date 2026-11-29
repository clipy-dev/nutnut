package dev.clipy.nutnut.ui

import android.app.Application
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.clipy.nutnut.BuildConfig
import dev.clipy.nutnut.NutNutApp
import dev.clipy.nutnut.R
import dev.clipy.nutnut.ui.chat.ChatContent
import dev.clipy.nutnut.ui.components.Win98Button
import dev.clipy.nutnut.ui.components.Win98Dialog
import dev.clipy.nutnut.ui.components.Win98Menu
import dev.clipy.nutnut.ui.components.Win98Window
import dev.clipy.nutnut.ui.files.FileViewer
import dev.clipy.nutnut.ui.files.FilesContent
import dev.clipy.nutnut.ui.onboarding.OnboardingScreen
import dev.clipy.nutnut.ui.sessions.SessionListContent
import dev.clipy.nutnut.ui.settings.SettingsContent
import dev.clipy.nutnut.ui.theme.NutNutTheme
import dev.clipy.nutnut.ui.theme.Win98Colors
import dev.clipy.nutnut.update.UpdateChecker
import dev.clipy.nutnut.update.UpdateOffer
import dev.clipy.nutnut.update.UpdateResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object Links {
    const val GITHUB = "https://github.com/clipy-dev/nutnut"
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as NutNutApp).container
    var offer by mutableStateOf<UpdateOffer?>(null)
    var notice by mutableStateOf<String?>(null)
    var checking by mutableStateOf(false)

    init {
        refresh(manual = false)
    }

    fun refresh(manual: Boolean) {
        if (checking) return
        checking = true
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { container.updates.check() }
            checking = false
            when (result) {
                is UpdateResult.Available -> offer = result.offer
                UpdateResult.UpToDate -> if (manual) {
                    notice = getApplication<Application>().getString(R.string.update_current)
                }
                UpdateResult.Failed -> if (manual) {
                    notice = getApplication<Application>().getString(R.string.update_failed)
                }
                UpdateResult.NoRelease -> if (manual) {
                    notice = getApplication<Application>().getString(R.string.update_none)
                }
            }
        }
    }

    fun download() {
        val current = offer ?: return
        val ok = UpdateChecker.enqueueDownload(getApplication(), current)
        offer = null
        notice = getApplication<Application>().getString(
            if (ok) R.string.download_started else R.string.download_failed,
        )
    }

    fun openRelease() {
        val page = offer?.pageUrl ?: return
        val ok = UpdateChecker.openPage(getApplication(), page)
        if (!ok) notice = getApplication<Application>().getString(R.string.no_browser)
    }

    fun openGithub() {
        val ok = UpdateChecker.openPage(getApplication(), Links.GITHUB)
        if (!ok) notice = getApplication<Application>().getString(R.string.no_browser)
    }
}

@Composable
fun NutNutRoot(main: MainViewModel = viewModel()) {
    val app = LocalContext.current.applicationContext as NutNutApp
    val onboarded by app.container.settings.onboarded.collectAsState()
    val busy by app.container.agent.busySession.collectAsState()
    NutNutTheme {
        Box(
            Modifier
                .fillMaxSize()
                .background(Win98Colors.desktop)
                .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.ime))
                .padding(6.dp),
        ) {
            if (!onboarded) {
                OnboardingScreen()
            } else {
                MainShell(busy != null)
            }
        }
        val offer = main.offer
        if (offer != null) {
            Win98Dialog(
                title = stringResource(R.string.update_title),
                body = stringResource(R.string.update_body, BuildConfig.VERSION_NAME, offer.versionName),
                onDismiss = { main.offer = null },
            ) {
                Win98Button(text = stringResource(R.string.open_release), onClick = main::openRelease)
                Win98Button(text = stringResource(R.string.later), onClick = { main.offer = null })
                Win98Button(text = stringResource(R.string.download), onClick = main::download, primary = true)
            }
        }
        val notice = main.notice
        if (notice != null) {
            Win98Dialog(
                title = stringResource(R.string.error_title),
                body = notice,
                onDismiss = { main.notice = null },
            ) {
                Win98Button(text = stringResource(R.string.ok), onClick = { main.notice = null }, primary = true)
            }
        }
    }
}

@Composable
private fun MainShell(busy: Boolean) {
    val app = LocalContext.current.applicationContext as NutNutApp
    val main: MainViewModel = viewModel()
    var serialized by rememberSaveable { mutableStateOf("sessions") }
    val stack = serialized.split('\u0001')
    fun show(route: String) {
        serialized = route
    }
    fun push(route: String) {
        if (stack.lastOrNull() == route) return
        serialized = (stack + route).joinToString("\u0001")
    }
    fun pop() {
        if (stack.size > 1) serialized = stack.dropLast(1).joinToString("\u0001")
    }
    val pending by app.container.openSession.collectAsState()
    LaunchedEffect(pending) {
        val id = pending ?: return@LaunchedEffect
        serialized = "sessions\u0001chat:$id"
        app.container.openSession.value = null
    }
    BackHandler(enabled = stack.size > 1) { pop() }
    val route = stack.last()
    var about by remember { mutableStateOf(false) }
    val title = when {
        route.startsWith("chat:") -> stringResource(R.string.chat_title)
        route == "settings" -> stringResource(R.string.settings_title)
        route.startsWith("file:") -> stringResource(R.string.file_title)
        route == "files" -> stringResource(R.string.files_title)
        else -> stringResource(R.string.sessions_title)
    }
    val status = if (busy) stringResource(R.string.status_running) else stringResource(R.string.status_ready)
    Win98Window(
        title = title,
        status = status,
        busy = busy,
        onClose = if (stack.size > 1) {
            { pop() }
        } else {
            null
        },
        menu = {
            Win98Menu(
                listOf(
                    stringResource(R.string.menu_sessions) to { show("sessions") },
                    stringResource(R.string.menu_files) to { push("files") },
                    stringResource(R.string.menu_settings) to { push("settings") },
                    stringResource(R.string.menu_help) to { about = true },
                ),
            )
        },
    ) {
        when {
            route == "sessions" -> SessionListContent(onOpen = { push("chat:$it") })
            route == "settings" -> SettingsContent(
                onCheckUpdate = { main.refresh(manual = true) },
                checkingUpdate = main.checking,
            )
            route == "files" -> FilesContent(onOpenFile = { push("file:" + Uri.encode(it)) })
            route.startsWith("chat:") -> ChatContent(route.removePrefix("chat:"))
            route.startsWith("file:") -> FileViewer(Uri.decode(route.removePrefix("file:")))
        }
    }
    if (about) {
        Win98Dialog(
            title = stringResource(R.string.about),
            body = stringResource(R.string.about_body, BuildConfig.VERSION_NAME),
            onDismiss = { about = false },
        ) {
            Win98Button(text = stringResource(R.string.open_github), onClick = main::openGithub)
            Win98Button(text = stringResource(R.string.ok), onClick = { about = false }, primary = true)
        }
    }
}
