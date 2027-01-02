package com.nagayasuu.orgmobile.ui.note

import com.nagayasuu.orgmobile.data.note.InMemoryNoteRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NoteViewModelTest {
    @Before
    fun prepare() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun reset() = Dispatchers.resetMain()

    @Test
    fun searchCombinesTextAndTags() = runTest {
        val model = NoteViewModel(InMemoryNoteRepository())
        model.search("  CAFE ")
        assertEquals(listOf("kyoto", "books"), model.ids())
        model.selectTag("Travel")
        assertEquals(listOf("kyoto"), model.ids())
        model.search("recipe")
        assertTrue(model.ids().isEmpty())
        model.search("  ")
        assertEquals(setOf("packing", "kyoto"), model.ids().toSet())
    }

    @Test
    fun pinningKeepsEveryNoteExactlyOnce() = runTest {
        val model = NoteViewModel(InMemoryNoteRepository())
        val original = model.ids()
        assertEquals(8, original.size)
        assertEquals(2, model.state.value.notes.count { it.pinned })
        model.togglePin("kyoto")
        assertEquals(3, model.state.value.notes.count { it.pinned })
        assertEquals(original.sorted(), model.ids().sorted())
        model.togglePin("kyoto")
        assertEquals(original, model.ids())
    }

    @Test
    fun detailAndListShareCheckState() = runTest {
        val model = NoteViewModel(InMemoryNoteRepository())
        model.search("milk")
        model.open("grocery")
        model.toggleItem(id = "grocery", item = "milk")
        assertTrue(model.state.value.detail!!.items.first().checked)
        model.back()
        assertTrue(model.state.value.notes.single().items.first().checked)
    }

    private fun NoteViewModel.ids() = state.value.notes.map { it.id }
}
