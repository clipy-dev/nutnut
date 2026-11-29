package dev.clipy.nutnut.ui.onboarding

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.clipy.nutnut.NutNutApp
import dev.clipy.nutnut.R
import dev.clipy.nutnut.data.provider.Provider
import dev.clipy.nutnut.data.provider.providerPresets
import dev.clipy.nutnut.logic.validateProvider
import dev.clipy.nutnut.ui.PersistableOpenDocumentTree
import dev.clipy.nutnut.ui.ProviderFields
import dev.clipy.nutnut.ui.components.Win98Button
import dev.clipy.nutnut.ui.components.Win98Dialog
import dev.clipy.nutnut.ui.components.Win98Window
import dev.clipy.nutnut.ui.components.WinText
import dev.clipy.nutnut.ui.components.bevel
import dev.clipy.nutnut.ui.fieldErrorText
import dev.clipy.nutnut.ui.theme.Win98Colors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class OnboardingViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as NutNutApp).container
    var step by mutableIntStateOf(0)
    var presetIndex by mutableIntStateOf(0)
    var name by mutableStateOf(providerPresets.first().name)
    var baseUrl by mutableStateOf(providerPresets.first().baseUrl)
    var apiKey by mutableStateOf("")
    var model by mutableStateOf(providerPresets.first().model)
    var revealKey by mutableStateOf(false)
    var testing by mutableStateOf(false)
    var notice by mutableStateOf<String?>(null)
    var askNotifications by mutableStateOf(false)
    val folderLabel = container.workspace.label

    fun selectPreset(index: Int) {
        presetIndex = index
        val preset = providerPresets[index]
        name = preset.name
        baseUrl = preset.baseUrl
        model = preset.model
    }

    fun persistFolder(uri: android.net.Uri) {
        container.workspace.persist(uri)
    }

    fun next() {
        if (step == 2) {
            val error = validateProvider(name, baseUrl, model, apiKey)
            if (error != null) {
                notice = fieldErrorText(getApplication(), error)
                return
            }
        }
        if (step == 3 && !container.workspace.hasAccess()) {
            notice = getApplication<Application>().getString(R.string.err_folder)
            return
        }
        if (step < 4) step += 1
    }

    fun back() {
        if (step > 0) step -= 1
    }

    fun testConnection() {
        val error = validateProvider(name, baseUrl, model, apiKey)
        if (error != null) {
            notice = fieldErrorText(getApplication(), error)
            return
        }
        testing = true
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                container.client.testConnection(
                    Provider(
                        id = "test",
                        name = name.trim(),
                        baseUrl = baseUrl.trim(),
                        apiKey = apiKey.trim(),
                        model = model.trim(),
                    ),
                )
            }
            testing = false
            notice = result ?: getApplication<Application>().getString(R.string.test_ok)
        }
    }

    fun finish() {
        val error = validateProvider(name, baseUrl, model, apiKey)
        if (error != null) {
            notice = fieldErrorText(getApplication(), error)
            return
        }
        if (!container.workspace.hasAccess()) {
            notice = getApplication<Application>().getString(R.string.err_folder)
            return
        }
        val id = UUID.randomUUID().toString()
        container.providers.upsert(
            Provider(
                id = id,
                name = name.trim(),
                baseUrl = baseUrl.trim(),
                apiKey = apiKey.trim(),
                model = model.trim(),
            ),
        )
        container.providers.setActive(id)
        container.settings.setOnboarded(true)
    }
}

@Composable
fun OnboardingScreen(vm: OnboardingViewModel = viewModel()) {
    val context = LocalContext.current
    val folder by vm.folderLabel.collectAsState()
    val picker = rememberLauncherForActivityResult(PersistableOpenDocumentTree()) { uri ->
        if (uri != null) vm.persistFolder(uri)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.finish()
    }
    Box(Modifier.fillMaxSize()) {
    val titles = listOf(
        stringResource(R.string.welcome_title),
        stringResource(R.string.provider_step_title),
        stringResource(R.string.connection_title),
        stringResource(R.string.workspace_title),
        stringResource(R.string.summary_title),
    )
    Win98Window(
        title = titles[vm.step],
        status = stringResource(R.string.status_step, vm.step + 1, 5),
    ) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            when (vm.step) {
                0 -> WinText(stringResource(R.string.welcome_body))
                1 -> PresetList(vm.presetIndex, vm::selectPreset)
                2 -> {
                    WinText(stringResource(R.string.connection_body))
                    Spacer(Modifier.height(8.dp))
                    ProviderFields(
                        name = vm.name,
                        baseUrl = vm.baseUrl,
                        apiKey = vm.apiKey,
                        model = vm.model,
                        revealKey = vm.revealKey,
                        onName = { vm.name = it },
                        onBaseUrl = { vm.baseUrl = it },
                        onApiKey = { vm.apiKey = it },
                        onModel = { vm.model = it },
                        onRevealKey = { vm.revealKey = it },
                    )
                    Spacer(Modifier.height(8.dp))
                    WinText(stringResource(R.string.test_hint))
                    Spacer(Modifier.height(8.dp))
                    Win98Button(
                        text = if (vm.testing) stringResource(R.string.testing) else stringResource(R.string.test_connection),
                        onClick = vm::testConnection,
                        enabled = !vm.testing,
                    )
                }
                3 -> {
                    WinText(stringResource(R.string.workspace_body))
                    Spacer(Modifier.height(12.dp))
                    Win98Button(
                        text = stringResource(R.string.pick_folder),
                        onClick = { picker.launch(null) },
                        primary = true,
                    )
                    Spacer(Modifier.height(8.dp))
                    WinText(
                        if (folder.isBlank()) {
                            stringResource(R.string.folder_none)
                        } else {
                            stringResource(R.string.folder_chosen, folder)
                        },
                    )
                }
                else -> WinText(
                    stringResource(
                        R.string.summary_body,
                        vm.name.trim(),
                        vm.model.trim(),
                        folder.ifBlank { stringResource(R.string.folder_none) },
                    ),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            if (vm.step > 0) {
                Win98Button(text = stringResource(R.string.previous), onClick = vm::back)
                Spacer(Modifier.weight(1f))
            } else {
                Spacer(Modifier.weight(1f))
            }
            if (vm.step < 4) {
                Win98Button(text = stringResource(R.string.next), onClick = vm::next, primary = true)
            } else {
                Win98Button(
                    text = stringResource(R.string.finish),
                    onClick = {
                        val needed = Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                            PackageManager.PERMISSION_GRANTED
                        if (needed) vm.askNotifications = true else vm.finish()
                    },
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
    if (vm.askNotifications) {
        Win98Dialog(
            title = stringResource(R.string.notif_permission_title),
            body = stringResource(R.string.notif_permission_body),
            onDismiss = { vm.askNotifications = false },
        ) {
            Win98Button(
                text = stringResource(R.string.not_now),
                onClick = {
                    vm.askNotifications = false
                    vm.finish()
                },
            )
            Win98Button(
                text = stringResource(R.string.allow),
                onClick = {
                    vm.askNotifications = false
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                },
                primary = true,
            )
        }
    }
    }
}

@Composable
private fun PresetList(selected: Int, onSelect: (Int) -> Unit) {
    WinText(stringResource(R.string.provider_step_body))
    Spacer(Modifier.height(8.dp))
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 180.dp, max = 280.dp)
            .background(Win98Colors.canvas)
            .bevel(sunken = true)
            .verticalScroll(rememberScrollState()),
    ) {
        providerPresets.forEachIndexed { index, preset ->
            val bg = if (index == selected) Win98Colors.navy else Win98Colors.canvas
            val fg = if (index == selected) Win98Colors.white else Win98Colors.text
            WinText(
                text = preset.name,
                color = fg,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(bg)
                    .clickable { onSelect(index) }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    WinText(stringResource(R.string.preset_hint_label) + "：" + providerPresets[selected].hint)
}
