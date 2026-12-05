package fr.pepshome.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

internal val pageTint = staticCompositionLocalOf { Color(0xfff28473) }
private val binding = RoundedCornerShape(topStart = 3.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 3.dp)
private val cover = Color(0xfffff2d8)
private val confirmStyle = compositionLocalOf { false }

@Composable
internal fun AtelierButton(onClick: () -> Unit, enabled: Boolean = true, content: @Composable () -> Unit) {
    ActionSurface(onClick, enabled, true, content)
}

@Composable
internal fun AtelierOutline(onClick: () -> Unit, enabled: Boolean = true, content: @Composable () -> Unit) {
    ActionSurface(onClick, enabled, false, content)
}

@Composable
private fun ActionSurface(onClick: () -> Unit, enabled: Boolean, filled: Boolean, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val background = when {
        !enabled -> colors.surfaceVariant
        filled -> colors.primary
        else -> colors.surface
    }
    Surface(shape = binding, color = background, contentColor = when {
        !enabled -> colors.onSurfaceVariant
        filled -> colors.onPrimary
        else -> colors.primary
    }, border = BorderStroke(1.dp, if (enabled && filled) colors.primary else colors.outline)) {
        Row(Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge, content)
        }
    }
}

@Composable
internal fun AtelierLink(onClick: () -> Unit, enabled: Boolean = true, content: @Composable () -> Unit) {
    if (confirmStyle.current) {
        AtelierButton(onClick, enabled, content)
        return
    }
    Box(Modifier.clip(RoundedCornerShape(6.dp)).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .heightIn(min = 48.dp).padding(horizontal = 8.dp, vertical = 8.dp), contentAlignment = Alignment.CenterStart) {
        val color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        CompositionLocalProvider(LocalContentColor provides color) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge.copy(textDecoration = TextDecoration.Underline), content)
        }
    }
}

@Composable
internal fun AtelierPanel(modifier: Modifier = Modifier, enabled: Boolean = true, onClick: (() -> Unit)? = null,
                          content: @Composable () -> Unit) {
    Surface(modifier, shape = binding, color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Column(if (onClick == null) Modifier else Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)) {
            Spacer(Modifier.size(width = 56.dp, height = 4.dp).background(pageTint.current))
            content()
        }
    }
}

@Composable
internal fun AtelierField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier,
                         label: @Composable () -> Unit, singleLine: Boolean = false, isError: Boolean = false,
                         visualTransformation: VisualTransformation = VisualTransformation.None,
                         keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
                         supportingText: (@Composable () -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(6.dp)
    BasicTextField(value, onValueChange, modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }
        .semantics { if (isError) error("Valeur invalide") },
        singleLine = singleLine, visualTransformation = visualTransformation, keyboardOptions = keyboardOptions,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary), decorationBox = { input ->
            Column(Modifier.fillMaxWidth().background(colors.surface, shape)
                .border(if (focused) 2.dp else 1.dp, when { isError -> colors.error; focused -> colors.primary; else -> colors.outline }, shape)
                .padding(horizontal = 14.dp, vertical = 9.dp)) {
                CompositionLocalProvider(LocalContentColor provides colors.onSurfaceVariant) {
                    ProvideTextStyle(MaterialTheme.typography.labelMedium, label)
                }
                Spacer(Modifier.height(3.dp))
                input()
                if (supportingText != null) ProvideTextStyle(MaterialTheme.typography.bodySmall, supportingText)
            }
        })
}

@Composable
internal fun AtelierDialog(onDismissRequest: () -> Unit, title: (@Composable () -> Unit)? = null,
                          text: (@Composable () -> Unit)? = null, confirmButton: @Composable () -> Unit,
                          dismissButton: (@Composable () -> Unit)? = null) {
    Dialog(onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(12.dp),
            contentAlignment = Alignment.Center) {
        Spacer(Modifier.matchParentSize().clickable(
            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
            indication = null, onClick = onDismissRequest
        ).clearAndSetSemantics {})
        Surface(Modifier.widthIn(max = 520.dp).fillMaxWidth().heightIn(max = maxHeight), shape = binding, color = MaterialTheme.colorScheme.surface) {
            Column {
                Column(Modifier.fillMaxWidth().background(plum)) {
                    Spacer(Modifier.fillMaxWidth().height(5.dp).background(pageTint.current))
                    CompositionLocalProvider(LocalContentColor provides cover) {
                        Box(Modifier.padding(16.dp).semantics { heading() }) {
                            ProvideTextStyle(MaterialTheme.typography.titleLarge) { if (title == null) Text("PepsHome") else title() }
                        }
                    }
                }
                if (text != null) Box(Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) { text() }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    dismissButton?.invoke()
                    CompositionLocalProvider(confirmStyle provides true, content = confirmButton)
                }
            }
        }
        }
    }
}

@Composable
internal fun AtelierMenu(expanded: Boolean, onDismissRequest: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    DropdownMenu(expanded, onDismissRequest, shape = binding, containerColor = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), tonalElevation = 0.dp) {
        Spacer(Modifier.size(48.dp, 4.dp).background(pageTint.current))
        content()
    }
}

@Composable
internal fun AtelierOption(text: @Composable () -> Unit, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
        .heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        ProvideTextStyle(MaterialTheme.typography.bodyLarge, text)
    }
}

@Composable
internal fun AtelierMark(selected: Boolean) {
    Box(Modifier.size(24.dp).background(if (selected) pageTint.current else MaterialTheme.colorScheme.surface, RoundedCornerShape(5.dp))
        .border(1.dp, if (selected) plum else MaterialTheme.colorScheme.outline, RoundedCornerShape(5.dp))
        .clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        if (selected) Text("✓", color = plum, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
internal fun AtelierCheck(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox, onValueChange = onCheckedChange)
        .heightIn(min = 48.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        AtelierMark(checked)
        Spacer(Modifier.width(10.dp))
        Text(label)
    }
}

@Composable
internal fun AtelierBar(fraction: Float) {
    val ratio = fraction.coerceIn(0f, 1f)
    Box(Modifier.fillMaxWidth().height(10.dp).progressSemantics(ratio).clip(RoundedCornerShape(3.dp))
        .background(MaterialTheme.colorScheme.surfaceVariant)) {
        Spacer(Modifier.fillMaxWidth(ratio).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
    }
}

@Composable
internal fun AtelierNotice(message: String, error: Boolean = false) {
    if (message.isBlank()) return
    val scheme = MaterialTheme.colorScheme
    val ink = if (error) scheme.onErrorContainer else scheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().background(if (error) scheme.errorContainer else scheme.surfaceVariant, binding)
        .semantics { liveRegion = LiveRegionMode.Polite }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (error) Text("!", Modifier.padding(end = 8.dp).clearAndSetSemantics {}, color = ink)
        Text(message, color = ink, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun AtelierDanger(onClick: () -> Unit, enabled: Boolean = true, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    MaterialTheme(colorScheme = scheme.copy(primary = scheme.error, onPrimary = scheme.onError)) {
        AtelierLink(onClick, enabled, content)
    }
}
