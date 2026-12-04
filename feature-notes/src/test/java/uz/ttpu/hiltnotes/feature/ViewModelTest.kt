package uz.ttpu.hiltnotes.feature

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import uz.ttpu.hiltnotes.core.FakeNoteRepository
import uz.ttpu.hiltnotes.core.Logger
import uz.ttpu.hiltnotes.core.Note

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeNoteRepository(listOf(Note(7, "Existing", "Previous body")))

    @Before fun setup() { Dispatchers.setMain(dispatcher) }
    @After fun cleanup() { Dispatchers.resetMain() }

    @Test fun notesViewModelLoadsAndDeletes() = runTest(dispatcher) {
        val model = NotesViewModel(repository)
        try {
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.notes.collect {} }
            runCurrent()
            assertEquals(listOf("Existing"), model.notes.value.map(Note::title))
            model.delete(7)
            runCurrent()
            assertTrue(model.notes.value.isEmpty())
        } finally {
            model.viewModelScope.cancel()
        }
    }

    @Test fun addingTrimsTitleAndKeepsTheBody() = runTest(dispatcher) {
        val model = NotesViewModel(repository)
        try {
            model.add("  My note  ", "Body")
            runCurrent()
            val note = repository.notes.first().first()
            assertEquals("My note", note.title)
            assertEquals("Body", note.body)
        } finally {
            model.viewModelScope.cancel()
        }
    }

    @Test fun rejectsBlankAndOverlongTitles() = runTest(dispatcher) {
        val model = NotesViewModel(repository)
        try {
            model.add("   ")
            assertEquals("Enter a note title.", model.message.value)
            model.add("x".repeat(101))
            assertEquals("Use 100 characters or fewer.", model.message.value)
            assertEquals(1, repository.notes.first().size)
        } finally {
            model.viewModelScope.cancel()
        }
    }

    @Test fun detailUsesTheNoteIdFromSavedStateHandle() = runTest(dispatcher) {
        val model = NoteDetailViewModel(SavedStateHandle(mapOf("noteId" to 7L)), repository)
        try {
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.note.collect {} }
            runCurrent()
            assertEquals(7L, model.noteId)
            assertEquals("Existing", model.note.value?.title)
        } finally {
            model.viewModelScope.cancel()
        }
    }

    @Test fun draftUsesRetainedStateAndCanSave() = runTest(dispatcher) {
        val state = SavedStateHandle(mapOf("title" to "Saved title"))
        val logger = object : Logger { override fun log(message: String) = Unit }
        val model = DraftViewModel(state, repository, logger)
        try {
            assertEquals("Saved title", model.title.value)
            model.setBody("Step two")
            var saved = false
            model.save { saved = true }
            runCurrent()
            assertTrue(saved)
            assertEquals("Step two", repository.notes.first().first().body)
        } finally {
            model.viewModelScope.cancel()
        }
    }
}
