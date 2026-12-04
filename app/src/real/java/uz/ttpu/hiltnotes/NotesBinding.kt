package uz.ttpu.hiltnotes

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import uz.ttpu.hiltnotes.core.NoteRepository
import uz.ttpu.hiltnotes.data.RoomNoteRepository

@Module
@InstallIn(SingletonComponent::class)
abstract class NotesBinding {
    @Binds @Singleton abstract fun notes(impl: RoomNoteRepository): NoteRepository
}
