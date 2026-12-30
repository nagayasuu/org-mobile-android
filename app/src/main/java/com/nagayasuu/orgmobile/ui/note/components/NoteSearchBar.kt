package com.nagayasuu.orgmobile.ui.note.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.nagayasuu.orgmobile.R

private const val PANEL_OPACITY = 0.98f
private const val FADE_MIDPOINT_ALPHA = 0.4f

@Composable
fun NoteSearchBar(
    query: String,
    tag: String?,
    tags: List<String>,
    onSearch: (String) -> Unit,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val paper = MaterialTheme.colorScheme.background
    val fade = Brush.verticalGradient(listOf(
        paper.copy(alpha = 0f),
        paper.copy(alpha = FADE_MIDPOINT_ALPHA),
        paper.copy(alpha = PANEL_OPACITY),
    ))
    Surface(
        modifier.background(fade).navigationBarsPadding()
            .padding(14.dp),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.surface.copy(alpha = PANEL_OPACITY),
        shadowElevation = 8.dp,
    ) {
        Column(Modifier.padding(10.dp)) {
            TagFilter(tags, tag, onSelect)
            SearchField(query, onSearch)
        }
    }
}

@Composable
private fun TagFilter(
    tags: List<String>,
    tag: String?,
    onSelect: (String?) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        (listOf(null) + tags).forEach { item ->
            val selected = item == tag
            Box(
                Modifier.heightIn(min = 48.dp).selectable(
                    selected = selected,
                    onClick = { onSelect(item) },
                ),
                contentAlignment = Alignment.Center,
            ) {
                TagLabel(item ?: stringResource(R.string.all), selected)
            }
        }
    }
}

@Composable
private fun TagLabel(label: String, selected: Boolean) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = if (selected) colors.primary else Color.Transparent,
        contentColor = if (selected) {
            colors.onPrimary
        } else {
            colors.onSurfaceVariant
        },
        shape = CircleShape,
    ) {
        Text(
            label,
            Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun SearchField(query: String, onSearch: (String) -> Unit) {
    val focus = LocalFocusManager.current
    val field = rememberTextFieldState(query)
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.collect { onSearch(it) }
    }
    LaunchedEffect(query) {
        if (query.isEmpty()) field.clearText()
    }
    val colors = MaterialTheme.colorScheme
    BasicTextField(
        modifier = Modifier.searchFieldStyle(),
        state = field,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            color = colors.onSurface,
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onKeyboardAction = { focus.clearFocus() },
        decorator = { input ->
            SearchRow(field.text.toString(), input) { field.clearText() }
        },
    )
}

@Composable
private fun Modifier.searchFieldStyle(): Modifier {
    var focused by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val shape = CircleShape
    val outline = if (focused) colors.primary else Color.Transparent
    return onFocusChanged { focused = it.isFocused }
        .background(colors.surfaceVariant, shape)
        .border(1.dp, outline, shape)
}

@Composable
private fun SearchRow(
    query: String,
    input: @Composable () -> Unit,
    onClear: () -> Unit,
) {
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val search = painterResource(R.drawable.ic_search)
        Icon(search, null, tint = tint)
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    stringResource(R.string.search),
                    color = tint,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            input()
        }
        if (query.isNotEmpty()) {
            ClearSearchButton(onClear)
        }
    }
}

@Composable
private fun ClearSearchButton(onClear: () -> Unit) {
    IconButton(onClick = onClear) {
        Icon(
            painterResource(R.drawable.ic_clear),
            stringResource(R.string.clear),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
