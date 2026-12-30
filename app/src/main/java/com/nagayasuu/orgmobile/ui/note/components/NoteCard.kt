package com.nagayasuu.orgmobile.ui.note.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import com.nagayasuu.orgmobile.data.note.Note

@Composable
fun NoteCard(
    note: Note,
    query: String,
    onOpen: () -> Unit,
    onPin: () -> Unit,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onOpen,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(20.dp), Arrangement.spacedBy(10.dp)) {
            CardTitle(note, query, onPin)
            if (note.paragraphs.isEmpty()) {
                NoteChecklist(note.items, onToggle, query = query)
            } else {
                Text(
                    highlighted(note.paragraphs.first(), query),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            NoteTags(note.tags, query = query)
        }
    }
}

@Composable
private fun CardTitle(note: Note, query: String, onPin: () -> Unit) {
    if (note.title == null && !note.pinned) return
    Row(Modifier.fillMaxWidth()) {
        Text(
            highlighted(note.title.orEmpty(), query),
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
        )
        if (note.pinned && query.isBlank()) {
            PinButton(true, onPin, Modifier.size(26.dp))
        }
    }
}

@Composable
fun NoteTags(
    tags: List<String>,
    modifier: Modifier = Modifier,
    query: String = "",
) {
    Row(
        modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        tags.forEach {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Text(
                    highlighted(it, query),
                    Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
internal fun highlighted(text: String, query: String): AnnotatedString {
    val term = query.trim()
    val color = MaterialTheme.colorScheme.outlineVariant
    return buildAnnotatedString {
        append(text)
        if (term.isNotEmpty()) {
            var start = text.indexOf(term, ignoreCase = true)
            while (start >= 0) {
                val end = start + term.length
                addStyle(SpanStyle(background = color), start, end)
                start = text.indexOf(term, end, ignoreCase = true)
            }
        }
    }
}
