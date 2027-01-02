package com.nagayasuu.orgmobile.data.note

data class Note(
    val id: String,
    val title: String?,
    val tags: List<String>,
    val paragraphs: List<String> = emptyList(),
    val items: List<CheckItem> = emptyList(),
    val checklistTitle: String? = null,
    val bullets: BulletList? = null,
    val pinned: Boolean = false,
) {
    fun searchableText() = listOfNotNull(
        title,
        paragraphs.joinToString(" "),
        checklistTitle,
        items.joinToString(" ") { it.label },
        bullets?.heading,
        bullets?.lines?.joinToString(" "),
        tags.joinToString(" "),
    ).joinToString(" ")
}

data class BulletList(val heading: String, val lines: List<String>)

data class CheckItem(
    val id: String,
    val label: String,
    val checked: Boolean = false,
)
