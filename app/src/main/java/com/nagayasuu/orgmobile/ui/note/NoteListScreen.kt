package com.nagayasuu.orgmobile.ui.note

import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nagayasuu.orgmobile.R
import com.nagayasuu.orgmobile.data.note.Note
import com.nagayasuu.orgmobile.ui.note.components.BackButton
import com.nagayasuu.orgmobile.ui.note.components.NoteCard
import com.nagayasuu.orgmobile.ui.note.components.NoteEmptyState
import com.nagayasuu.orgmobile.ui.note.components.NoteSearchBar

private const val PIN_DURATION_MS = 300

@Composable
internal fun NoteListScreen(
    state: NoteUiState,
    scroll: LazyListState,
    actions: ListActions,
    back: () -> Unit,
    modifier: Modifier = Modifier,
    cardBounds: @Composable (String) -> Modifier = { Modifier },
    originalPin: OriginalPinState? = null,
) {
    Scaffold(
        modifier.imePadding(),
        topBar = {
            if (state.searching) BackButton(back, Modifier.statusBarsPadding())
        },
        bottomBar = { SearchPanel(state, actions) },
    ) { padding ->
        if (state.notes.isEmpty()) {
            val content = Modifier.padding(horizontal = 14.dp).padding(padding)
            NoteEmptyState(state.library.isEmpty(), content)
        } else {
            val content = Modifier.padding(horizontal = 8.dp)
            NoteList(
                state, scroll, actions, padding, cardBounds,
                content, originalPin,
            )
        }
    }
}

@Composable
private fun NoteList(
    state: NoteUiState,
    scroll: LazyListState,
    actions: ListActions,
    padding: PaddingValues,
    cardBounds: @Composable (String) -> Modifier,
    modifier: Modifier = Modifier,
    originalPin: OriginalPinState? = null,
) {
    LazyColumn(
        modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
        contentPadding = PaddingValues(
            bottom = padding.calculateBottomPadding(),
        ),
        state = scroll,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        state.sections(originalPin).forEach { (title, notes) ->
            item(key = title) {
                SectionTitle(title, Modifier.pinMovement(this))
            }
            items(notes, key = { it.id }) { note ->
                NoteCard(
                    note, state.query,
                    onOpen = { actions.open(note.id) },
                    onPin = { actions.togglePin(note.id) },
                    modifier = cardBounds(note.id).pinMovement(this),
                )
            }
        }
    }
}

private fun Modifier.pinMovement(scope: LazyItemScope): Modifier = with(scope) {
    animateItem(
        fadeInSpec = null,
        placementSpec = tween(PIN_DURATION_MS),
        fadeOutSpec = null,
    )
}

private fun NoteUiState.sections(
    originalPin: OriginalPinState?,
): Map<Int, List<Note>> {
    if (searching) return mapOf(R.string.results to notes)
    val (pinned, recent) = notes.partition {
        if (it.id == originalPin?.id) originalPin.pinned else it.pinned
    }
    return mapOf(
        R.string.pinned to pinned,
        R.string.recent to recent,
    ).filterValues { it.isNotEmpty() }
}

@Composable
private fun SectionTitle(title: Int, modifier: Modifier = Modifier) {
    Text(
        stringResource(title),
        modifier = modifier.padding(top = 14.dp),
        style = MaterialTheme.typography.labelLarge,
    )
}

internal class ListActions(
    val search: (String) -> Unit,
    val selectTag: (String?) -> Unit,
    val open: (String) -> Unit,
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
