package dev.clipy.nutnut.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.clipy.nutnut.ui.theme.LocalWinType
import dev.clipy.nutnut.ui.theme.Win98Colors

@Composable
fun WinText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Win98Colors.text,
    maxLines: Int = Int.MAX_VALUE,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = LocalWinType.current.copy(color = color),
        maxLines = maxLines,
        overflow = TextOverflow.Clip,
    )
}

@Composable
fun Win98Button(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
    compact: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val minHeight = if (compact) 28.dp else 48.dp
    val shell = if (primary) {
        Modifier.background(Win98Colors.frame).padding(1.dp)
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .then(shell)
            .defaultMinSize(minWidth = if (compact) 28.dp else 88.dp, minHeight = minHeight)
            .background(Win98Colors.face)
            .bevel(sunken = pressed && enabled)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        WinText(
            text = text,
            modifier = Modifier.padding(horizontal = if (compact) 6.dp else 12.dp, vertical = 4.dp),
            color = if (enabled) Win98Colors.text else Win98Colors.disabled,
        )
    }
}

@Composable
fun Win98Field(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    secret: Boolean = false,
    hint: String? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        WinText(label)
        Spacer(Modifier.height(2.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            textStyle = LocalWinType.current,
            cursorBrush = SolidColor(Win98Colors.frame),
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions.Default,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (singleLine) 36.dp else 72.dp)
                .background(Win98Colors.canvas)
                .bevel(sunken = true),
            decorationBox = { inner ->
                Box(Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                    if (value.isEmpty() && hint != null) {
                        WinText(hint, color = Win98Colors.shadow, maxLines = 1)
                    }
                    inner()
                }
            },
        )
    }
}

@Composable
fun Win98Check(
    checked: Boolean,
    label: String,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Checkbox,
                onClick = onToggle,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .background(Win98Colors.canvas)
                .bevel(sunken = true),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) WinText("x")
        }
        Spacer(Modifier.width(8.dp))
        WinText(label)
    }
}

@Composable
fun Win98Window(
    title: String,
    status: String,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    onClose: (() -> Unit)? = null,
    menu: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxSize()
            .background(Win98Colors.face)
            .bevel(sunken = false),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .background(Brush.horizontalGradient(listOf(Win98Colors.navy, Win98Colors.navyLight)))
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(14.dp)
                    .background(Win98Colors.face)
                    .bevel(sunken = false),
            )
            Spacer(Modifier.width(6.dp))
            WinText(
                text = title,
                color = Win98Colors.white,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            if (onClose != null) {
                Win98Button(text = "X", onClick = onClose, compact = true)
            }
        }
        menu()
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(6.dp),
        ) {
            content()
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .padding(horizontal = 4.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .background(Win98Colors.face)
                    .bevel(sunken = true)
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                WinText(status, maxLines = 1)
            }
            if (busy) {
                Spacer(Modifier.width(6.dp))
                Box(
                    Modifier
                        .width(72.dp)
                        .fillMaxSize()
                        .background(Win98Colors.face)
                        .bevel(sunken = true),
                ) {
                    val shift = rememberMarquee()
                    Box(
                        Modifier
                            .padding(2.dp)
                            .fillMaxSize(),
                    ) {
                        Box(
                            Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = (64 * shift).dp)
                                .width(18.dp)
                                .height(8.dp)
                                .background(Win98Colors.navy),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun Win98Menu(items: List<Pair<String, () -> Unit>>) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Win98Colors.face)
            .padding(horizontal = 2.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items.forEach { (label, action) ->
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            Box(
                modifier = Modifier
                    .heightIn(min = 36.dp)
                    .widthIn(min = 64.dp)
                    .bevel(sunken = pressed)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Button,
                        onClick = action,
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                WinText(label)
            }
        }
    }
}

@Composable
fun Win98Dialog(
    title: String,
    body: String,
    onDismiss: () -> Unit,
    extra: @Composable () -> Unit = {},
    buttons: @Composable () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
        ),
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x88000000)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .background(Win98Colors.face)
                .bevel(sunken = false)
                .padding(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(Win98Colors.navy, Win98Colors.navyLight)))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                WinText(title, color = Win98Colors.white, maxLines = 1)
            }
            WinText(
                text = body,
                modifier = Modifier.padding(12.dp),
            )
            extra()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                buttons()
            }
        }
    }
    }
}

fun Modifier.bevel(sunken: Boolean): Modifier = this
    .drawBehind { drawBevel(sunken) }
    .padding(2.dp)

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBevel(sunken: Boolean) {
    val stroke = 1.dp.toPx()
    if (size.width <= stroke * 4 || size.height <= stroke * 4) return
    val top = if (sunken) Win98Colors.shadow else Win98Colors.white
    val topInner = if (sunken) Win98Colors.frame else Win98Colors.faceLight
    val bottom = if (sunken) Win98Colors.white else Win98Colors.frame
    val bottomInner = if (sunken) Win98Colors.faceLight else Win98Colors.shadow
    drawRect(top, Offset.Zero, Size(size.width, stroke))
    drawRect(top, Offset.Zero, Size(stroke, size.height))
    drawRect(bottom, Offset(0f, size.height - stroke), Size(size.width, stroke))
    drawRect(bottom, Offset(size.width - stroke, 0f), Size(stroke, size.height))
    drawRect(topInner, Offset(stroke, stroke), Size(size.width - stroke * 2, stroke))
    drawRect(topInner, Offset(stroke, stroke), Size(stroke, size.height - stroke * 2))
    drawRect(bottomInner, Offset(stroke, size.height - stroke * 2), Size(size.width - stroke * 2, stroke))
    drawRect(bottomInner, Offset(size.width - stroke * 2, stroke), Size(stroke, size.height - stroke * 2))
}

@Composable
private fun rememberMarquee(): Float {
    val transition = rememberInfiniteTransition(label = "marquee")
    val value by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 900,
                easing = LinearEasing,
            ),
        ),
        label = "shift",
    )
    return value
}
