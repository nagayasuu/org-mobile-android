package com.nagayasuu.orgmobile.ui.note

import com.nagayasuu.orgmobile.data.note.Note

private val defaultTags = listOf("Shopping", "Work", "Travel", "Ideas")

data class NoteUiState(
    val library: List<Note> = emptyList(),
    val query: String = "",
    val tag: String? = null,
    val selected: String? = null,
) {
    val tags = library.flatMap { it.tags }.distinct().ifEmpty { defaultTags }
        .sortedBy { defaultTags.indexOf(it) }
    val detail = library.find { it.id == selected }
    val searching = query.isNotBlank()
    val notes = library.filter {
        (tag == null || tag in it.tags) &&
            (!searching || it.searchableText().contains(query.trim(), true))
    }
}
