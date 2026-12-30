package com.nagayasuu.orgmobile.ui.note

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.nagayasuu.orgmobile.data.note.Note
import com.nagayasuu.orgmobile.ui.theme.OrgMobileTheme

private val examples = listOf(
    Note(
        id = "kyoto",
        title = "Spring Workation in Kyoto",
        tags = listOf("Work", "Travel", "Ideas"),
        paragraphs = listOf("Spend the afternoon exploring cafes."),
    ),
    Note(
        id = "books",
        title = "Books to Read This Month",
        tags = listOf("Ideas"),
        paragraphs = listOf(
            "Spend a few hours reading at a cafe this weekend.",
        ),
        pinned = true,
    ),
)

@Composable
private fun ListPreview(state: NoteUiState) {
    OrgMobileTheme {
        NoteListScreen(
            state, rememberLazyListState(),
            ListActions({}, {}, {}, { _, _ -> }, {}), {},
        )
    }
}

@Preview
@Composable
internal fun NotesPreview() = ListPreview(NoteUiState(examples))

@Preview
@Composable
internal fun ResultsPreview() = ListPreview(NoteUiState(examples, "cafe"))

@Preview
@Composable
internal fun NoResultsPreview() = ListPreview(NoteUiState(examples, "recipe"))

@Preview
@Composable
internal fun EmptyPreview() = ListPreview(NoteUiState())
