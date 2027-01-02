package com.nagayasuu.orgmobile.ui.note

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.nagayasuu.orgmobile.data.note.CheckItem
import com.nagayasuu.orgmobile.data.note.Note
import com.nagayasuu.orgmobile.ui.note.components.BackButton
import com.nagayasuu.orgmobile.ui.note.components.NoteChecklist
import com.nagayasuu.orgmobile.ui.note.components.NoteTags
import com.nagayasuu.orgmobile.ui.note.components.PinButton
import com.nagayasuu.orgmobile.ui.theme.OrgMobileTheme

@Composable
internal fun NoteDetailScreen(
    note: Note,
    onBack: () -> Unit,
    onPin: () -> Unit,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                BackButton(onBack)
                PinButton(note.pinned, onPin)
            }
        },
    ) { padding ->
        NoteBody(note, onToggle, Modifier.padding(padding))
    }
}

@Composable
private fun NoteBody(
    note: Note,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        note.title?.let {
            Text(it, style = MaterialTheme.typography.headlineMedium)
        }
        NoteTags(note.tags)
        note.paragraphs.forEach { Text(it) }
        note.checklistTitle?.let { Heading(it) }
        if (note.items.isNotEmpty()) {
            NoteChecklist(note.items, onToggle = onToggle)
        }
        note.bullets?.let { bullets ->
            Heading(bullets.heading)
            Column {
                bullets.lines.forEach { Text("• $it") }
            }
        }
    }
}

@Composable
private fun Heading(title: String) {
    Text(
        title, Modifier.padding(top = 8.dp),
        style = MaterialTheme.typography.labelLarge,
    )
}

@Preview
@Composable
internal fun DetailPreview() {
    val note = Note(
        id = "id", title = "Grocery Run", tags = listOf("Shopping"),
        items = listOf(CheckItem(id = "milk", label = "Low-fat milk")),
    )
    OrgMobileTheme { NoteDetailScreen(note, {}, {}, {}) }
}
