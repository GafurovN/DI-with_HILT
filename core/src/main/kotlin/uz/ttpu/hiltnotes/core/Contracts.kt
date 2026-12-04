package uz.ttpu.hiltnotes.core

import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

data class Note(val id: Long = 0, val title: String, val body: String = "")
data class User(val id: Long, val login: String)

interface NoteRepository {
    val notes: Flow<List<Note>>
    fun find(id: Long): Flow<Note?>
    suspend fun add(title: String, body: String = ""): Long
    suspend fun delete(id: Long)
}

interface UserRepository {
    val users: Flow<List<User>>
    suspend fun refresh()
}

interface Logger {
    fun log(message: String)
}

class FakeNoteRepository(samples: List<Note> = emptyList()) : NoteRepository {
    private val nextId = AtomicLong((samples.maxOfOrNull(Note::id) ?: 0L) + 1)
    private val rows = MutableStateFlow(samples.sortedByDescending(Note::id))
    override val notes: Flow<List<Note>> = rows
    override fun find(id: Long): Flow<Note?> = rows.map { it.find { note -> note.id == id } }
    override suspend fun add(title: String, body: String): Long {
        val id = nextId.getAndIncrement()
        rows.update { notes -> (notes + Note(id, title, body)).sortedByDescending(Note::id) }
        return id
    }
    override suspend fun delete(id: Long) {
        rows.update { notes -> notes.filterNot { it.id == id } }
    }
}
