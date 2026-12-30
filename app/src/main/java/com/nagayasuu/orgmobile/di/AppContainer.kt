package com.nagayasuu.orgmobile.di

import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nagayasuu.orgmobile.data.note.InMemoryNoteRepository
import com.nagayasuu.orgmobile.ui.note.NoteViewModel

object AppContainer {
    private val repository = InMemoryNoteRepository()
    val factory = viewModelFactory {
        initializer { NoteViewModel(repository) }
    }
}
