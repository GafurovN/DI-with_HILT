package uz.ttpu.hiltnotes.data

import androidx.room.withTransaction
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import uz.ttpu.hiltnotes.core.Note
import uz.ttpu.hiltnotes.core.NoteRepository
import uz.ttpu.hiltnotes.core.User
import uz.ttpu.hiltnotes.core.UserRepository

class RoomNoteRepository @Inject constructor(private val dao: NoteDao) : NoteRepository {
    override val notes: Flow<List<Note>> = dao.observe().map { rows -> rows.map { it.toNote() } }
    override fun find(id: Long): Flow<Note?> = dao.observe(id).map { it?.toNote() }
    override suspend fun add(title: String, body: String): Long = dao.insert(NoteEntity(title = title, body = body))
    override suspend fun delete(id: Long) = dao.delete(id)

    private fun NoteEntity.toNote() = Note(id, title, body)
}

interface UserRemote {
    suspend fun fetch(): List<User>
}

interface UserCache {
    val users: Flow<List<User>>
    suspend fun replace(users: List<User>)
}

class RetrofitUserRemote @Inject constructor(private val service: GitHubService) : UserRemote {
    override suspend fun fetch(): List<User> = service.users().map { User(it.id, it.login) }
}

class RoomUserCache @Inject constructor(private val database: AppDatabase) : UserCache {
    private val dao = database.userDao()
    override val users: Flow<List<User>> = dao.observe().map { rows -> rows.map { User(it.id, it.login) } }

    override suspend fun replace(users: List<User>) = database.withTransaction {
        dao.clear()
        dao.insert(users.map { UserEntity(it.id, it.login) })
    }
}

class OfflineUserRepository @Inject constructor(
    private val remote: UserRemote,
    private val cache: UserCache,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : UserRepository {
    private val lock = Mutex()
    override val users: Flow<List<User>> = cache.users

    override suspend fun refresh() = withContext(ioDispatcher) {
        lock.withLock { cache.replace(remote.fetch()) }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class UserRepositoryModule {
    @Binds abstract fun remote(impl: RetrofitUserRemote): UserRemote
    @Binds abstract fun cache(impl: RoomUserCache): UserCache
    @Binds @Singleton abstract fun users(impl: OfflineUserRepository): UserRepository
}
