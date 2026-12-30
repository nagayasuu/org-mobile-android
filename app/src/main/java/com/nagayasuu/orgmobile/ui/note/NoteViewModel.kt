package com.nagayasuu.orgmobile.ui.note

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nagayasuu.orgmobile.data.note.NoteRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class NoteViewModel(private val repository: NoteRepository) : ViewModel() {
    private val current = MutableStateFlow(NoteUiState())
    val state = current.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeNotes().collect { notes ->
                current.update { it.copy(library = notes) }
            }
        }
    }

    fun search(query: String) = current.update { it.copy(query = query) }

    fun selectTag(tag: String?) = current.update { it.copy(tag = tag) }

    fun open(id: String) = current.update { it.copy(selected = id) }

    fun back() = current.update {
        if (it.selected != null) it.copy(selected = null)
        else it.copy(query = "")
    }

    fun togglePin(id: String) {
        viewModelScope.launch { repository.togglePinned(id) }
    }

    fun toggleItem(id: String, item: String) {
        viewModelScope.launch {
            repository.toggleChecklistItem(noteId = id, itemId = item)
        }
    }
}
