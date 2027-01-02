package com.nagayasuu.orgmobile.ui.note

import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.nagayasuu.orgmobile.data.note.InMemoryNoteRepository
import com.nagayasuu.orgmobile.data.note.Note
import com.nagayasuu.orgmobile.ui.theme.OrgMobileTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class NoteScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun noteCardsHaveCompactSpacing() {
        val notes = listOf(
            Note(id = "first", title = "First note", tags = emptyList()),
            Note(id = "second", title = "Second note", tags = emptyList()),
        )

        show(NoteViewModel(InMemoryNoteRepository(notes)))

        val first = compose.onNodeWithText("First note")
            .getUnclippedBoundsInRoot()
        val second = compose.onNodeWithText("Second note")
            .getUnclippedBoundsInRoot()
        val screen = compose.onRoot().getUnclippedBoundsInRoot()
        val gap = second.top - first.bottom
        assertEquals(6f, gap.value, 0.5f)
        assertEquals(8f, (first.left - screen.left).value, 0.5f)
        assertEquals(8f, (screen.right - first.right).value, 0.5f)
    }

    @Test
    fun pinnedHeadingAlignsWithRecentHeading() {
        val notes = listOf(
            Note(
                id = "pinned",
                title = "First note",
                tags = emptyList(),
                pinned = true,
            ),
            Note(id = "recent", title = "Second note", tags = emptyList()),
        )

        show(NoteViewModel(InMemoryNoteRepository(notes)))

        val pinned = compose.onNodeWithText("Pinned").getUnclippedBoundsInRoot()
        val recent = compose.onNodeWithText("Recent Notes")
            .getUnclippedBoundsInRoot()
        assertEquals(recent.left, pinned.left)
    }

    @Test
    fun searchPanelKeepsItsHeightWhenClearAppears() {
        show(NoteViewModel(InMemoryNoteRepository()))
        compose.onNode(hasText("All") and isSelectable())
            .assertHeightIsEqualTo(48.dp)
        compose.onNodeWithText("Search notes…").assertHeightIsEqualTo(48.dp)
            .performTextInput("cafe")
        compose.onNodeWithText("cafe").assertHeightIsEqualTo(48.dp)
    }

    @Test
    fun tagSelectionColorChangesImmediately() {
        show(NoteViewModel(InMemoryNoteRepository()))
        val tag = compose.onNode(hasText("Shopping") and isSelectable())
        val unselected = tag.captureToImage().toPixelMap()
        val x = unselected.width / 16
        val y = unselected.height / 2
        compose.mainClock.autoAdvance = false

        tag.performClick()
        compose.mainClock.advanceTimeByFrame()
        val selectedColor = tag.captureToImage().toPixelMap()[x, y]
        compose.mainClock.autoAdvance = true

        tag.assertIsSelected()
        assertTrue(selectedColor != unselected[x, y])
        assertEquals(tag.captureToImage().toPixelMap()[x, y], selectedColor)
    }

    @Test
    fun listExtendsBehindSearchButLastCardCanScrollAboveIt() {
        show(NoteViewModel(InMemoryNoteRepository()))
        val list = compose.onNode(hasScrollToIndexAction())
        val filters = compose.onNode(hasText("All") and isSelectable())
        val top = filters.getUnclippedBoundsInRoot().top
        assertTrue(list.getUnclippedBoundsInRoot().bottom > top)

        list.performScrollToIndex(9)
        val last = compose.onNodeWithText("Coffee Bean Notes")
        assertTrue(last.getUnclippedBoundsInRoot().bottom < top)
    }

    @Test
    fun openingNoteExpandsFromTheSelectedCard() {
        val notes = listOf(
            Note(id = "first", title = "First note", tags = emptyList()),
            Note(id = "second", title = "Second note", tags = emptyList()),
        )
        show(NoteViewModel(InMemoryNoteRepository(notes)))
        compose.mainClock.autoAdvance = false

        compose.onNodeWithText("Second note").assertIsDisplayed().performClick()
        compose.mainClock.advanceTimeBy(64)

        val back = compose.onNodeWithContentDescription("Back")
        val pin = compose.onNodeWithContentDescription("Pin")
        val enteringBack = back.getUnclippedBoundsInRoot()
        val enteringPin = pin.getUnclippedBoundsInRoot()
        val listNote = compose.onNodeWithText("First note")
        // Check before 300 ms, then allow startup frames for the list to exit.
        compose.mainClock.advanceTimeBy(224)
        listNote.assertExists()
        compose.mainClock.advanceTimeBy(48)
        listNote.assertDoesNotExist()
        compose.mainClock.autoAdvance = true
        val settledBack = back.getUnclippedBoundsInRoot()
        assertTrue(enteringBack.left > settledBack.left)
        assertTrue(enteringBack.top > settledBack.top)
        assertTrue(enteringPin.right < pin.getUnclippedBoundsInRoot().right)
    }

    @Test
    fun openingLastNoteMovesFastestInTheMiddle() {
        show(NoteViewModel(InMemoryNoteRepository()))
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(9)
        val card = compose.onNodeWithText("Coffee Bean Notes")
        compose.mainClock.autoAdvance = false

        card.performClick()
        val back = compose.onNodeWithContentDescription("Back")
        val (start, early, middle, late) = List(4) {
            compose.mainClock.advanceTimeBy(64)
            back.getUnclippedBoundsInRoot().top
        }
        compose.mainClock.autoAdvance = true

        val middleDistance = early - middle
        assertTrue(
            "The card should accelerate",
            middleDistance > (start - early) * 1.5f,
        )
        assertTrue(
            "The card should slow down",
            middleDistance > (middle - late) * 2,
        )
    }

    @Test
    fun returningFromDetailCollapsesTowardTheCard() {
        val note = Note(id = "first", title = "First note", tags = emptyList())
        show(NoteViewModel(InMemoryNoteRepository(listOf(note))))
        val card = compose.onNodeWithText("First note")
        card.performClick()
        val back = compose.onNodeWithContentDescription("Back")
        val open = back.getUnclippedBoundsInRoot()
        compose.mainClock.autoAdvance = false

        back.performClick()

        // Small offsets can round to the same pixel in the first frames.
        compose.mainClock.advanceTimeUntil(timeoutMillis = 500) {
            if (!back.isDisplayed()) return@advanceTimeUntil false
            val closing = back.getUnclippedBoundsInRoot()
            closing.left > open.left && closing.top > open.top
        }
        compose.mainClock.autoAdvance = true
        back.assertDoesNotExist()
        card.assertIsDisplayed()
    }

    @Test
    fun tappingListChecklistOpensDetailWithoutToggling() {
        show(NoteViewModel(InMemoryNoteRepository()))
        compose.onNode(hasText("Shopping") and isSelectable())
            .performClick()

        compose.onNodeWithText("Low-fat milk", useUnmergedTree = true)
            .performScrollTo().performTouchInput { click() }

        compose.onNodeWithContentDescription("Back").assertIsDisplayed()
        val milk = compose.onNodeWithText("Low-fat milk")
        milk.assertIsOff().performClick().assertIsOn()
    }

    @Test
    fun unpinningAnimatesNoteBackToItsOriginalPosition() {
        val card = showSecondNote(initiallyPinned = true)
        val start = card.getUnclippedBoundsInRoot().top
        compose.mainClock.autoAdvance = false

        compose.onNodeWithContentDescription("Unpin").performClick()
        compose.mainClock.advanceTimeBy(128)
        val moving = card.getUnclippedBoundsInRoot().top
        compose.mainClock.autoAdvance = true

        val end = card.getUnclippedBoundsInRoot().top
        assertTrue(start < moving && moving < end)
        val first = compose.onNodeWithText("First note")
        assertTrue(first.getUnclippedBoundsInRoot().top < end)
    }

    @Test
    fun pinningInDetailMovesCardUpAfterClosing() {
        checkDetailPinMovement(initiallyPinned = false)
    }

    @Test
    fun unpinningInDetailMovesCardDownAfterClosing() {
        checkDetailPinMovement(initiallyPinned = true)
    }

    @Test
    fun undoingPinInDetailKeepsCardInPlace() {
        val card = showSecondNote(initiallyPinned = false)
        val start = card.getUnclippedBoundsInRoot().top
        card.performClick()
        compose.onNodeWithContentDescription("Pin").performClick()
        compose.onNodeWithContentDescription("Unpin").performClick()

        closeDetail()
        compose.mainClock.advanceTimeBy(128)
        assertEquals(start, card.getUnclippedBoundsInRoot().top)
        compose.mainClock.autoAdvance = true
        assertEquals(start, card.getUnclippedBoundsInRoot().top)
    }

    private fun checkDetailPinMovement(initiallyPinned: Boolean) {
        val card = showSecondNote(initiallyPinned)
        val start = card.getUnclippedBoundsInRoot().top
        card.performClick()
        val action = if (initiallyPinned) "Unpin" else "Pin"
        compose.onNodeWithContentDescription(action).performClick()

        closeDetail()
        val returned = card.getUnclippedBoundsInRoot().top
        compose.mainClock.advanceTimeBy(128)
        val moving = card.getUnclippedBoundsInRoot().top
        compose.mainClock.autoAdvance = true

        val end = card.getUnclippedBoundsInRoot().top
        assertEquals(start, returned)
        if (initiallyPinned) {
            assertTrue(start < moving && moving < end)
        } else {
            assertTrue(start > moving && moving > end)
        }
    }

    private fun closeDetail() {
        val back = compose.onNodeWithContentDescription("Back")
        back.assertIsDisplayed()
        compose.mainClock.autoAdvance = false
        back.performClick()
        val buttons = compose.onAllNodesWithContentDescription("Back")
        compose.mainClock.advanceTimeUntil(timeoutMillis = 500) {
            buttons.fetchSemanticsNodes().isEmpty()
        }
    }

    private fun showSecondNote(
        initiallyPinned: Boolean,
    ): SemanticsNodeInteraction {
        val notes = listOf(
            Note(id = "first", title = "First note", tags = emptyList()),
            Note(
                id = "second",
                title = "Second note",
                tags = emptyList(),
                pinned = initiallyPinned,
            ),
        )
        show(NoteViewModel(InMemoryNoteRepository(notes)))
        return compose.onNodeWithText("Second note")
    }

    @Test
    fun unpinFromList() {
        show(NoteViewModel(InMemoryNoteRepository()))
        compose.onNode(hasText("Shopping") and isSelectable())
            .performClick()
        compose.onNodeWithText("Grocery Run", useUnmergedTree = true)
            .performClick()
        compose.onNodeWithContentDescription("Pin").performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithContentDescription("Unpin").performClick()
        compose.onNodeWithText("Pinned").assertDoesNotExist()
    }

    @Test
    fun emptyLibrary() {
        show(NoteViewModel(InMemoryNoteRepository(emptyList())))
        compose.onNodeWithText("No notes yet").assertIsDisplayed()
    }

    @Test
    fun searchAndReturnFromDetail() {
        show(NoteViewModel(InMemoryNoteRepository()))
        compose.onNodeWithText("Search notes…").performTextInput("cafe")
        compose.onNode(hasText("Travel") and isSelectable())
            .performClick()
        compose.onNodeWithText("Spring Workation in Kyoto").performClick()
        compose.onNodeWithContentDescription("Pin").performClick()
        compose.onNodeWithText("Packing & Prep").assertExists()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Search Results").assertIsDisplayed()
        compose.onNodeWithContentDescription("Clear search").performClick()
        compose.onNodeWithText("Search notes…").performTextInput("recipe")
        compose.onNodeWithText("No matching notes found").assertIsDisplayed()
    }

    private fun show(model: NoteViewModel) {
        compose.setContent { OrgMobileTheme { NoteScreen(model) } }
    }
}
