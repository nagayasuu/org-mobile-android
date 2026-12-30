package com.nagayasuu.orgmobile.ui.note.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nagayasuu.orgmobile.R

@Composable
fun BackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onBack, modifier = modifier) {
        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
    }
}

@Composable
fun PinButton(
    pinned: Boolean,
    onPin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(onClick = onPin, modifier = modifier) {
        val icon = if (pinned) R.drawable.ic_pinned else R.drawable.ic_pin
        val label = if (pinned) R.string.unpin else R.string.pin
        Icon(painterResource(icon), stringResource(label))
    }
}

@Composable
fun NoteEmptyState(empty: Boolean, modifier: Modifier = Modifier) {
    val icon = if (empty) R.drawable.ic_notes else R.drawable.ic_no_results
    val label = if (empty) R.string.empty else R.string.no_results
    Column(
        modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(shape = CircleShape) {
            Icon(painterResource(icon), null, Modifier.padding(18.dp))
        }
        Text(
            stringResource(label),
            Modifier.padding(top = 16.dp),
            style = MaterialTheme.typography.titleMedium,
        )
    }
}
