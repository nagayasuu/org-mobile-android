package com.nagayasuu.orgmobile.data.note

import kotlinx.coroutines.flow.Flow

interface NoteRepository {
    fun observeNotes(): Flow<List<Note>>
    suspend fun togglePinned(noteId: String)
    suspend fun toggleChecklistItem(noteId: String, itemId: String)
}
