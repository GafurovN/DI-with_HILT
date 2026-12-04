package uz.ttpu.hiltnotes.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "note")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String
)

@Entity(tableName = "github_user")
data class UserEntity(@PrimaryKey val id: Long, val login: String)

@Dao
interface NoteDao {
    @Query("SELECT * FROM note ORDER BY id DESC")
    fun observe(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM note WHERE id = :id")
    fun observe(id: Long): Flow<NoteEntity?>

    @Insert suspend fun insert(note: NoteEntity): Long

    @Query("DELETE FROM note WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface UserDao {
    @Query("SELECT * FROM github_user ORDER BY login COLLATE NOCASE, id")
    fun observe(): Flow<List<UserEntity>>

    @Query("DELETE FROM github_user")
    suspend fun clear()

    @Insert suspend fun insert(users: List<UserEntity>)
}

@Database(entities = [NoteEntity::class, UserEntity::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun userDao(): UserDao
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "hilt-notes.db").build()

    @Provides
    fun noteDao(database: AppDatabase): NoteDao = database.noteDao()
}
