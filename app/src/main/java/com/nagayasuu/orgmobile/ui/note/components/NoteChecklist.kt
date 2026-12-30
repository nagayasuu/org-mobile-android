package com.nagayasuu.orgmobile.ui.note.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.nagayasuu.orgmobile.data.note.CheckItem

@Composable
fun NoteChecklist(
    items: List<CheckItem>,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
    query: String = "",
) {
    Column(modifier) {
        items.forEach { item ->
            val strike = TextDecoration.LineThrough
            Row(
                Modifier.fillMaxWidth().heightIn(min = 40.dp).toggleable(
                    value = item.checked,
                    role = Role.Checkbox,
                    onValueChange = { onToggle(item.id) },
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Checkbox(item.checked, onCheckedChange = null)
                Text(
                    highlighted(item.label, query),
                    textDecoration = if (item.checked) strike else null,
                )
            }
        }
    }
}
