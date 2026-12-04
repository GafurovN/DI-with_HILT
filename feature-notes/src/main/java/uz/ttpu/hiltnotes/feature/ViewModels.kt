package uz.ttpu.hiltnotes.feature

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.ttpu.hiltnotes.core.Logger
import uz.ttpu.hiltnotes.core.NoteRepository
import uz.ttpu.hiltnotes.core.UserRepository

@HiltViewModel
class NotesViewModel @Inject constructor(private val repository: NoteRepository) : ViewModel() {
    val notes = repository.notes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private val status = MutableStateFlow<String?>(null)
    private val saving = MutableStateFlow(false)
    val message = status.asStateFlow()
    val isSaving = saving.asStateFlow()

    fun add(title: String, body: String = "", onSaved: () -> Unit = {}) {
        val cleaned = title.trim()
        if (cleaned.isEmpty() || cleaned.length > 100) {
            status.value = if (cleaned.isEmpty()) "Enter a note title." else "Use 100 characters or fewer."
            return
        }
        if (!saving.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            try {
                repository.add(cleaned, body)
                status.value = null
                onSaved()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                status.value = "Couldn’t save the note."
            } finally {
                saving.value = false
            }
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            try {
                repository.delete(id)
                status.value = null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                status.value = "Couldn’t delete the note."
            }
        }
    }
}

@HiltViewModel
class NoteDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    repository: NoteRepository
) : ViewModel() {
    val noteId = checkNotNull(savedStateHandle.get<Long>("noteId")) { "Missing noteId argument" }
    val note = repository.find(noteId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@HiltViewModel
class DraftViewModel @Inject constructor(
    private val state: SavedStateHandle,
    private val repository: NoteRepository,
    private val logger: Logger
) : ViewModel() {
    val title = state.getStateFlow("title", "")
    val body = state.getStateFlow("body", "")
    private val status = MutableStateFlow<String?>(null)
    private val saving = MutableStateFlow(false)
    val message = status.asStateFlow()
    val isSaving = saving.asStateFlow()

    fun setTitle(value: String) { state["title"] = value }
    fun setBody(value: String) { state["body"] = value }

    fun save(onSaved: () -> Unit) {
        val cleaned = title.value.trim()
        if (cleaned.isEmpty() || cleaned.length > 100) {
            status.value = "Enter a title with 1–100 characters."
            return
        }
        if (!saving.compareAndSet(expect = false, update = true)) return
        val content = body.value
        viewModelScope.launch {
            try {
                repository.add(cleaned, content)
                onSaved()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                status.value = "Couldn’t save the draft."
            } finally {
                saving.value = false
            }
        }
    }

    override fun onCleared() {
        logger.log("DraftViewModel cleared")
        super.onCleared()
    }
}

@HiltViewModel
class UsersViewModel @Inject constructor(private val repository: UserRepository) : ViewModel() {
    val users = repository.users.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private val loading = MutableStateFlow(false)
    private val status = MutableStateFlow<String?>(null)
    val refreshing = loading.asStateFlow()
    val message = status.asStateFlow()

    init { refresh() }

    fun refresh() {
        if (!loading.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            status.value = null
            try {
                repository.refresh()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                status.value = "Refresh failed. Saved users remain available."
            } finally {
                loading.value = false
            }
        }
    }
}
