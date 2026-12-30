package com.nagayasuu.orgmobile.ui.note

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle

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
    val detail = state.detail
    if (detail == null) {
        NoteListScreen(state, scroll, model.listActions(), ::back, modifier)
    } else {
        NoteDetailScreen(
            note = detail,
            onBack = ::back,
            onPin = { model.togglePin(detail.id) },
            onToggle = { model.toggleItem(id = detail.id, item = it) },
            modifier = modifier,
        )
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
    toggleItem = ::toggleItem,
    togglePin = ::togglePin,
)
