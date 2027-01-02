package com.nagayasuu.orgmobile.ui.note

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SharedTransitionScope.ResizeMode.Companion.RemeasureToBounds
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalFocusManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nagayasuu.orgmobile.data.note.Note

private const val OPEN_DURATION_MS = 300
private const val CLOSE_DURATION_MS = 300
private const val LIST_FADE_OUT_MS = 120
private const val DETAIL_FADE_DELAY_MS = 60
private const val DETAIL_FADE_IN_MS = 180
private val OpenEasing = CubicBezierEasing(a = 0.48f, b = 0f, c = 0.28f, d = 1f)
private val DetailFadeIn = fadeIn(
    tween(DETAIL_FADE_IN_MS, delayMillis = DETAIL_FADE_DELAY_MS),
)
private val ListFadeOut = fadeOut(tween(LIST_FADE_OUT_MS))
private val CloseFade = tween<Float>(CLOSE_DURATION_MS)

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
    NoteDestination(state, scroll, model, ::back, modifier)
}

internal data class OriginalPinState(val id: String, val pinned: Boolean)

@Composable
private fun NoteDestination(
    state: NoteUiState,
    scroll: LazyListState,
    model: NoteViewModel,
    back: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NoteTransition(state, modifier) { detail, originalPin, cardBounds ->
        val onBack = { if (detail?.id == state.detail?.id) back() }
        if (detail == null) {
            NoteListScreen(
                state, scroll, model.listActions(), onBack,
                cardBounds = cardBounds,
                // Keep the original section until the card has collapsed.
                originalPin = originalPin,
            )
        } else {
            NoteDetailScreen(
                note = detail,
                onBack = onBack,
                onPin = { model.togglePin(detail.id) },
                onToggle = { model.toggleItem(id = detail.id, item = it) },
                modifier = cardBounds(detail.id),
            )
        }
    }
}

@Composable
private fun rememberNoteNavigation(
    detail: Note?,
): Transition<OriginalPinState?> {
    // Changes inside the detail screen must preserve its starting section.
    val selected = remember(detail?.id) {
        detail?.let { OriginalPinState(it.id, it.pinned) }
    }
    return updateTransition(selected, label = "Note navigation")
}

@Composable
private fun NoteTransition(
    state: NoteUiState,
    modifier: Modifier = Modifier,
    content: @Composable (
        Note?,
        OriginalPinState?,
        @Composable (String) -> Modifier,
    ) -> Unit,
) {
    val navigation = rememberNoteNavigation(state.detail)
    SharedTransitionLayout(
        modifier.clipToBounds().background(MaterialTheme.colorScheme.surface),
    ) {
        navigation.AnimatedContent(
            transitionSpec = {
                if (targetState != null) DetailFadeIn togetherWith ListFadeOut
                else fadeIn(CloseFade) togetherWith fadeOut(CloseFade)
            },
            contentKey = { it?.id },
        ) { destination ->
            val detail = destination?.let { pin ->
                state.library.find { it.id == pin.id }
            }
            content(detail, navigation.currentState) { id ->
                Modifier.noteCardBounds(
                    id, this@SharedTransitionLayout, this@AnimatedContent,
                    opening = navigation.targetState != null,
                )
            }
        }
    }
}

@Composable
private fun Modifier.noteCardBounds(
    id: String,
    sharedScope: SharedTransitionScope,
    visibilityScope: AnimatedVisibilityScope,
    opening: Boolean,
): Modifier = with(sharedScope) {
    this@noteCardBounds.sharedBounds(
        sharedContentState = rememberSharedContentState(id),
        animatedVisibilityScope = visibilityScope,
        enter = if (opening) DetailFadeIn else fadeIn(),
        exit = if (opening) ListFadeOut else fadeOut(),
        boundsTransform = { _, _ ->
            if (opening) {
                tween(OPEN_DURATION_MS, easing = OpenEasing)
            } else {
                tween(CLOSE_DURATION_MS)
            }
        },
        resizeMode = RemeasureToBounds,
    )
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
    togglePin = ::togglePin,
)
