package com.watchdog.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.watchdog.app.ui.theme.Wd

/** `.phone`: scrolling content, with an optional block pinned to the bottom. */
@Composable
fun WdScreen(
    modifier: Modifier = Modifier,
    gap: Dp = 22.dp,
    bottom: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.fillMaxSize().background(Wd.ground).systemBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 28.dp),
    ) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(gap),
            content = content,
        )
        if (bottom != null) {
            Spacer(Modifier.height(gap))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = bottom)
        }
    }
}

@Composable
fun Stack(gap: Dp = 10.dp, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier, verticalArrangement = Arrangement.spacedBy(gap), content = content)

@Composable fun H1(text: String) = Text(text, style = Wd.h1)
@Composable fun Body(text: String) = Text(text, style = Wd.body)
@Composable fun Small(text: String, modifier: Modifier = Modifier) = Text(text, style = Wd.small, modifier = modifier)
@Composable fun FieldLabel(text: String) = Text(text, style = Wd.label)

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, enabled: Boolean = true, minHeight: Dp = 52.dp) {
    Box(
        Modifier.fillMaxWidth().heightIn(min = minHeight).clip(RoundedCornerShape(14.dp))
            .background(if (enabled) Wd.accent else Wd.line)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (enabled) Color.White else Wd.muted, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    Box(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp))
            .background(Wd.surface).border(1.dp, Wd.line, RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (enabled) Wd.ink else Wd.muted, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun LinkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Wd.accent, fontSize = 15.sp, fontWeight = FontWeight.Medium, textDecoration = TextDecoration.Underline)
    }
}

@Composable
fun WdChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier.heightIn(min = 44.dp).clip(shape)
            .background(if (selected) Wd.accentTint else Wd.surface)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) Wd.accent else Wd.line, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            fontSize = 14.sp,
            color = if (selected) Wd.accent else Wd.ink,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Chips(content: @Composable () -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }

/** Letter tile standing in for an app icon. */
@Composable
fun Tile(label: String, size: Dp = 44.dp, background: Color = Wd.tint, foreground: Color = Wd.ink) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(if (size > 44.dp) 14.dp else 12.dp)).background(background),
        contentAlignment = Alignment.Center,
    ) {
        Text(tileLetters(label), color = foreground, fontWeight = FontWeight.SemiBold, fontSize = if (size > 44.dp) 16.sp else 15.sp)
    }
}

fun tileLetters(label: String): String {
    val words = label.trim().split(' ').filter { it.isNotEmpty() }
    return when {
        words.isEmpty() -> "?"
        words.size == 1 -> words[0].take(1).uppercase()
        else -> (words[0].take(1) + words[1].take(1)).uppercase()
    }
}

@Composable
fun StepProgress(step: Int, of: Int = 3) {
    Stack {
        Small("Step $step of $of")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(of) { i ->
                Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(if (i < step) Wd.accent else Wd.line))
            }
        }
    }
}

@Composable
fun Note(text: String, fontSize: Int = 14) {
    Text(
        text,
        fontSize = fontSize.sp,
        lineHeight = (fontSize * 1.45).sp,
        color = Wd.ink,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Wd.tint)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    )
}

@Composable
fun Card(modifier: Modifier = Modifier, horizontalAlignment: Alignment.Horizontal = Alignment.Start, gap: Dp = 14.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Wd.surface)
            .border(1.dp, Wd.line, RoundedCornerShape(16.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(gap),
        horizontalAlignment = horizontalAlignment,
        content = content,
    )
}

/** `.list` with `.item` rows separated by lines. */
@Composable
fun <T> ListCard(items: List<T>, key: (T) -> Any, onClick: ((T) -> Unit)? = null, row: @Composable RowScope.(T) -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Wd.surface)
            .border(1.dp, Wd.line, RoundedCornerShape(16.dp)),
    ) {
        items.forEachIndexed { i, item ->
            androidx.compose.runtime.key(key(item)) {
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Wd.line))
                Row(
                    Modifier.fillMaxWidth()
                        .then(if (onClick != null) Modifier.clickable(role = Role.Button) { onClick(item) } else Modifier)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) { row(item) }
            }
        }
    }
}

@Composable
fun ItemName(text: String, modifier: Modifier) =
    Text(text, style = Wd.itemName, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier)

data class SegOption(val label: String, val selectedBg: Color, val selectedFg: Color)

@Composable
fun Segmented(options: List<SegOption>, selected: Int, onSelect: (Int) -> Unit, description: String) {
    val shape = RoundedCornerShape(10.dp)
    Row(Modifier.width(168.dp).clip(shape).border(1.dp, Wd.line, shape).semantics { contentDescription = description }) {
        options.forEachIndexed { i, o ->
            if (i > 0) Box(Modifier.width(1.dp).height(36.dp).background(Wd.line))
            val on = i == selected
            Box(
                Modifier.weight(1f).height(36.dp).background(if (on) o.selectedBg else Wd.surface)
                    .clickable(role = Role.RadioButton) { onSelect(i) }
                    .semantics { this.selected = on },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    o.label,
                    fontSize = 11.5.sp,
                    color = if (on) o.selectedFg else Wd.ink,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
fun WdSwitch(checked: Boolean, onChange: (Boolean) -> Unit, description: String) {
    Box(
        Modifier.size(width = 46.dp, height = 28.dp).clip(RoundedCornerShape(14.dp))
            .background(if (checked) Wd.accent else Wd.line)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .semantics { contentDescription = description },
    ) {
        Box(
            Modifier.offset(x = if (checked) 21.dp else 3.dp, y = 3.dp).size(22.dp)
                .clip(RoundedCornerShape(11.dp)).background(Color.White),
        )
    }
}

/** `.field`: 1.5 px accent border, 14 radius. */
@Composable
fun WdField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    multiline: Boolean = false,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default,
    keyboardActions: androidx.compose.foundation.text.KeyboardActions = androidx.compose.foundation.text.KeyboardActions.Default,
    textStyle: TextStyle = TextStyle(fontSize = if (multiline) 16.sp else 17.sp, lineHeight = if (multiline) 23.sp else 22.sp, color = Wd.ink),
) {
    val shape = RoundedCornerShape(14.dp)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = !multiline,
        minLines = if (multiline) 3 else 1,
        textStyle = textStyle,
        cursorBrush = SolidColor(Wd.accent),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        modifier = modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(shape).background(Wd.surface)
                    .border(BorderStroke(1.5.dp, Wd.accent), shape)
                    .padding(horizontal = 16.dp, vertical = if (multiline) 14.dp else 0.dp),
                contentAlignment = Alignment.CenterStart,
            ) { inner() }
        },
    )
}
