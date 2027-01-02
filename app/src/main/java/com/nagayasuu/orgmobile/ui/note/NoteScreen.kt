package com.nagayasuu.orgmobile.ui.note

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope.ResizeMode.Companion.RemeasureToBounds
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalFocusManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nagayasuu.orgmobile.data.note.Note

private const val NOTE_TRANSITION_MS = 300

@Composable
fun NoteScreen(model: NoteViewModel, modifier: Modifier = Modifier) {
    val state by model.state.collectAsStateWithLifecycle()
    val scroll = listPosition(state.searching)
    val focus = LocalFocusManager.current
    fun back() {
        focus.clearFocus()
        model.back()
    }
    BackHandler(state.detail != null || state.searching, onBack = ::back)
    NoteDestination(state, scroll, model, ::back, modifier)
}

@Composable
private fun NoteDestination(
    state: NoteUiState,
    scroll: LazyListState,
    model: NoteViewModel,
    back: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NoteTransition(state.detail, modifier) { detail, cardBounds ->
        val onBack = { if (detail?.id == state.detail?.id) back() }
        if (detail == null) {
            NoteListScreen(
                state, scroll, model.listActions(), onBack,
                cardBounds = cardBounds,
            )
        } else {
            NoteDetailScreen(
                note = detail,
                onBack = onBack,
                onPin = { model.togglePin(detail.id) },
                onToggle = { model.toggleItem(id = detail.id, item = it) },
                modifier = cardBounds(detail.id),
            )
        }
    }
}

@Composable
private fun NoteTransition(
    selected: Note?,
    modifier: Modifier = Modifier,
    content: @Composable (Note?, @Composable (String) -> Modifier) -> Unit,
) {
    SharedTransitionLayout(
        modifier.clipToBounds().background(MaterialTheme.colorScheme.surface),
    ) {
        AnimatedContent(
            targetState = selected,
            transitionSpec = {
                fadeIn(tween(NOTE_TRANSITION_MS)) togetherWith
                    fadeOut(tween(NOTE_TRANSITION_MS))
            },
            contentKey = { it?.id },
            label = "Note navigation",
        ) { detail ->
            content(detail) { id ->
                Modifier.sharedBounds(
                    sharedContentState = rememberSharedContentState(id),
                    animatedVisibilityScope = this@AnimatedContent,
                    boundsTransform = { _, _ -> tween(NOTE_TRANSITION_MS) },
                    resizeMode = RemeasureToBounds,
                )
            }
        }
    }
}

@Composable
private fun listPosition(searching: Boolean): LazyListState {
    val list = rememberLazyListState()
    val results = rememberLazyListState()
    return if (searching) results else list
}

private fun NoteViewModel.listActions() = ListActions(
    search = ::search,
    selectTag = ::selectTag,
    open = ::open,
    togglePin = ::togglePin,
)
