package uz.ttpu.hiltnotes

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import uz.ttpu.hiltnotes.core.FakeNoteRepository
import uz.ttpu.hiltnotes.core.Note
import uz.ttpu.hiltnotes.core.NoteRepository

@Module
@InstallIn(SingletonComponent::class)
object NotesBinding {
    @Provides @Singleton
    fun notes(): NoteRepository = FakeNoteRepository(
        listOf(
            Note(1, "Plan the seminar", "Review the constructor injection and scopes exercises."),
            Note(2, "Try a fake repository", "This sample build starts with in-memory notes.")
        )
    )
}
