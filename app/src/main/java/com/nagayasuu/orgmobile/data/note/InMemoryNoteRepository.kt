package com.nagayasuu.orgmobile.data.note

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class InMemoryNoteRepository(
    initial: List<Note> = sampleNotes,
) : NoteRepository {
    private val notes = MutableStateFlow(initial)

    override fun observeNotes() = notes.asStateFlow()

    override suspend fun togglePinned(noteId: String) {
        change(noteId) { it.copy(pinned = !it.pinned) }
    }

    override suspend fun toggleChecklistItem(noteId: String, itemId: String) {
        change(noteId) { note ->
            val items = note.items.map {
                if (it.id == itemId) it.copy(checked = !it.checked) else it
            }
            note.copy(items = items)
        }
    }

    private fun change(id: String, transform: (Note) -> Note) {
        notes.update { current ->
            current.map { if (it.id == id) transform(it) else it }
        }
    }
}
