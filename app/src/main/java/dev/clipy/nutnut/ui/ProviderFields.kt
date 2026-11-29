package dev.clipy.nutnut.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.clipy.nutnut.R
import dev.clipy.nutnut.ui.components.Win98Check
import dev.clipy.nutnut.ui.components.Win98Field

@Composable
fun ProviderFields(
    name: String,
    baseUrl: String,
    apiKey: String,
    model: String,
    revealKey: Boolean,
    onName: (String) -> Unit,
    onBaseUrl: (String) -> Unit,
    onApiKey: (String) -> Unit,
    onModel: (String) -> Unit,
    onRevealKey: (Boolean) -> Unit,
) {
    Column {
        Win98Field(
            value = name,
            onValueChange = onName,
            label = stringResource(R.string.field_name),
        )
        Spacer(Modifier.height(8.dp))
        Win98Field(
            value = baseUrl,
            onValueChange = onBaseUrl,
            label = stringResource(R.string.field_base_url),
            hint = stringResource(R.string.base_url_hint),
        )
        Spacer(Modifier.height(8.dp))
        Win98Field(
            value = apiKey,
            onValueChange = onApiKey,
            label = stringResource(R.string.field_api_key),
            secret = !revealKey,
        )
        Spacer(Modifier.height(4.dp))
        Win98Check(
            checked = revealKey,
            label = stringResource(R.string.show_key),
            onToggle = { onRevealKey(!revealKey) },
        )
        Spacer(Modifier.height(8.dp))
        Win98Field(
            value = model,
            onValueChange = onModel,
            label = stringResource(R.string.field_model),
        )
    }
}
