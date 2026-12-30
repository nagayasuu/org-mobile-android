package com.nagayasuu.orgmobile.ui.note

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nagayasuu.orgmobile.R
import com.nagayasuu.orgmobile.data.note.Note
import com.nagayasuu.orgmobile.ui.note.components.BackButton
import com.nagayasuu.orgmobile.ui.note.components.NoteCard
import com.nagayasuu.orgmobile.ui.note.components.NoteEmptyState
import com.nagayasuu.orgmobile.ui.note.components.NoteSearchBar

@Composable
internal fun NoteListScreen(
    state: NoteUiState,
    scroll: LazyListState,
    actions: ListActions,
    back: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier.imePadding(),
        topBar = {
            if (state.searching) BackButton(back, Modifier.statusBarsPadding())
        },
        bottomBar = { SearchPanel(state, actions) },
    ) { padding ->
        val content = Modifier.padding(horizontal = 14.dp)
        if (state.notes.isEmpty()) {
            NoteEmptyState(state.library.isEmpty(), content.padding(padding))
        } else {
            NoteList(state, scroll, actions, padding, content)
        }
    }
}

@Composable
private fun NoteList(
    state: NoteUiState,
    scroll: LazyListState,
    actions: ListActions,
    padding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
        contentPadding = PaddingValues(
            bottom = padding.calculateBottomPadding(),
        ),
        state = scroll,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        state.sections().forEach { (title, notes) ->
            item(key = title) { SectionTitle(title) }
            items(notes, key = { it.id }) { note ->
                NoteCard(
                    note, state.query,
                    onOpen = { actions.open(note.id) },
                    onToggle = { actions.toggleItem(note.id, it) },
                    onPin = { actions.togglePin(note.id) },
                )
            }
        }
    }
}

private fun NoteUiState.sections(): Map<Int, List<Note>> {
    if (searching) return mapOf(R.string.results to notes)
    val (pinned, recent) = notes.partition { it.pinned }
    return mapOf(
        R.string.pinned to pinned,
        R.string.recent to recent,
    ).filterValues { it.isNotEmpty() }
}

@Composable
private fun SectionTitle(title: Int) {
    Row(
        Modifier.padding(top = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (title == R.string.pinned) {
            Icon(painterResource(R.drawable.ic_pin), null, Modifier.size(18.dp))
        }
        Text(stringResource(title), style = MaterialTheme.typography.labelLarge)
    }
}

internal class ListActions(
    val search: (String) -> Unit,
    val selectTag: (String?) -> Unit,
    val open: (String) -> Unit,
    val toggleItem: (String, String) -> Unit,
    val togglePin: (String) -> Unit,
)

@Composable
private fun SearchPanel(state: NoteUiState, actions: ListActions) {
    NoteSearchBar(
        query = state.query,
        tag = state.tag,
        tags = state.tags,
        onSearch = actions.search,
        onSelect = actions.selectTag,
    )
}
