package dev.clipy.nutnut.ui.settings

import android.app.Application
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.clipy.nutnut.NutNutApp
import dev.clipy.nutnut.R
import dev.clipy.nutnut.data.provider.Provider
import dev.clipy.nutnut.logic.validateProvider
import dev.clipy.nutnut.ui.PersistableOpenDocumentTree
import dev.clipy.nutnut.ui.ProviderFields
import dev.clipy.nutnut.ui.components.Win98Button
import dev.clipy.nutnut.ui.components.Win98Dialog
import dev.clipy.nutnut.ui.components.WinText
import dev.clipy.nutnut.ui.components.bevel
import dev.clipy.nutnut.ui.fieldErrorText
import dev.clipy.nutnut.ui.theme.Win98Colors
import java.util.UUID

class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as NutNutApp).container
    val providers = container.providers.providers
    val activeId = container.providers.activeId
    val folder = container.workspace.label
    var selectedId by mutableStateOf<String?>(null)
    var editing by mutableStateOf<Provider?>(null)
    var creating by mutableStateOf(false)
    var confirmDelete by mutableStateOf<Provider?>(null)
    var notice by mutableStateOf<String?>(null)

    fun persistFolder(uri: android.net.Uri) {
        runCatching { container.workspace.persist(uri) }
            .onFailure { notice = it.message ?: getApplication<Application>().getString(R.string.err_folder) }
    }

    fun save(provider: Provider) {
        val error = validateProvider(provider.name, provider.baseUrl, provider.model, provider.apiKey)
        if (error != null) {
            notice = fieldErrorText(getApplication(), error)
            return
        }
        container.providers.upsert(
            provider.copy(
                name = provider.name.trim(),
                baseUrl = provider.baseUrl.trim(),
                apiKey = provider.apiKey.trim(),
                model = provider.model.trim(),
            ),
        )
        editing = null
        creating = false
    }

    fun activate(id: String) {
        container.providers.setActive(id)
    }

    fun deleteConfirmed() {
        val provider = confirmDelete ?: return
        container.providers.delete(provider.id)
        confirmDelete = null
    }
}

@Composable
fun SettingsContent(
    onCheckUpdate: () -> Unit,
    checkingUpdate: Boolean,
    vm: SettingsViewModel = viewModel(),
) {
    val providers by vm.providers.collectAsState()
    val active by vm.activeId.collectAsState()
    val selected = vm.selectedId ?: active
    val folder by vm.folder.collectAsState()
    val picker = rememberLauncherForActivityResult(PersistableOpenDocumentTree()) { uri ->
        if (uri != null) vm.persistFolder(uri)
    }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        WinText(stringResource(R.string.settings_provider))
        Spacer(Modifier.height(4.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .background(Win98Colors.canvas)
                .bevel(sunken = true),
        ) {
            if (providers.isEmpty()) {
                WinText(stringResource(R.string.no_providers), modifier = Modifier.padding(8.dp))
            }
            providers.forEach { provider ->
                val mark = if (provider.id == active) " · " + stringResource(R.string.settings_active) else ""
                val chosen = provider.id == selected
                WinText(
                    text = provider.name + mark,
                    color = if (chosen) Win98Colors.white else Win98Colors.text,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (chosen) Win98Colors.navy else Win98Colors.canvas)
                        .clickable { vm.selectedId = provider.id }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row {
            Win98Button(text = stringResource(R.string.add_provider), onClick = { vm.creating = true }, primary = true)
            Spacer(Modifier.weight(1f))
            Win98Button(
                text = stringResource(R.string.use_provider),
                onClick = { selected?.let(vm::activate) },
                enabled = selected != null && selected != active,
            )
        }
        Spacer(Modifier.height(8.dp))
        Row {
            Win98Button(
                text = stringResource(R.string.edit_provider),
                onClick = { providers.firstOrNull { it.id == selected }?.let { vm.editing = it } },
                enabled = selected != null,
            )
            Spacer(Modifier.weight(1f))
            Win98Button(
                text = stringResource(R.string.delete),
                onClick = { providers.firstOrNull { it.id == selected }?.let { vm.confirmDelete = it } },
                enabled = selected != null,
            )
        }
        Spacer(Modifier.height(16.dp))
        WinText(stringResource(R.string.workspace_row))
        Spacer(Modifier.height(4.dp))
        WinText(
            if (folder.isBlank()) stringResource(R.string.folder_none) else stringResource(R.string.folder_chosen, folder),
        )
        Spacer(Modifier.height(8.dp))
        Win98Button(text = stringResource(R.string.change_folder), onClick = { picker.launch(null) })
        Spacer(Modifier.height(16.dp))
        Win98Button(
            text = if (checkingUpdate) stringResource(R.string.checking) else stringResource(R.string.check_update),
            onClick = onCheckUpdate,
            enabled = !checkingUpdate,
        )
        Spacer(Modifier.height(8.dp))
        WinText(stringResource(R.string.help_shell))
    }
    val editor = when {
        vm.creating -> Provider(UUID.randomUUID().toString(), "", "", "", "")
        vm.editing != null -> vm.editing
        else -> null
    }
    if (editor != null) {
        EditorDialog(
            initial = editor,
            onDismiss = {
                vm.creating = false
                vm.editing = null
            },
            onSave = vm::save,
        )
    }
    val pending = vm.confirmDelete
    if (pending != null) {
        Win98Dialog(
            title = stringResource(R.string.delete_provider_title),
            body = stringResource(R.string.delete_provider_body, pending.name),
            onDismiss = { vm.confirmDelete = null },
        ) {
            Win98Button(text = stringResource(R.string.cancel), onClick = { vm.confirmDelete = null })
            Win98Button(text = stringResource(R.string.delete), onClick = vm::deleteConfirmed, primary = true)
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

@Composable
private fun EditorDialog(
    initial: Provider,
    onDismiss: () -> Unit,
    onSave: (Provider) -> Unit,
) {
    var name by remember(initial.id) { mutableStateOf(initial.name) }
    var baseUrl by remember(initial.id) { mutableStateOf(initial.baseUrl) }
    var apiKey by remember(initial.id) { mutableStateOf(initial.apiKey) }
    var model by remember(initial.id) { mutableStateOf(initial.model) }
    var reveal by remember(initial.id) { mutableStateOf(false) }
    Win98Dialog(
        title = stringResource(R.string.provider_dialog_title),
        body = stringResource(R.string.connection_body),
        onDismiss = onDismiss,
        extra = {
            Column(Modifier.padding(horizontal = 12.dp)) {
                ProviderFields(
                    name = name,
                    baseUrl = baseUrl,
                    apiKey = apiKey,
                    model = model,
                    revealKey = reveal,
                    onName = { name = it },
                    onBaseUrl = { baseUrl = it },
                    onApiKey = { apiKey = it },
                    onModel = { model = it },
                    onRevealKey = { reveal = it },
                )
            }
        },
    ) {
        Win98Button(text = stringResource(R.string.cancel), onClick = onDismiss)
        Win98Button(
            text = stringResource(R.string.save),
            onClick = {
                onSave(initial.copy(name = name, baseUrl = baseUrl, apiKey = apiKey, model = model))
            },
            primary = true,
        )
    }
}
