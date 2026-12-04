package uz.ttpu.hiltnotes.data

import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.ttpu.hiltnotes.core.User

@OptIn(ExperimentalCoroutinesApi::class)
class OfflineUserRepositoryTest {
    private class Cache(initial: List<User>) : UserCache {
        override val users = MutableStateFlow(initial)
        var writes = 0
        override suspend fun replace(users: List<User>) {
            writes++
            this.users.value = users
        }
    }

    @Test fun startsWithTheExistingCacheWithoutFetching() = runTest {
        val saved = listOf(User(1, "local"))
        val cache = Cache(saved)
        val remote = object : UserRemote {
            override suspend fun fetch(): List<User> = error("Cache reads must not fetch")
        }
        val repository = OfflineUserRepository(remote, cache, StandardTestDispatcher(testScheduler))
        assertEquals(saved, repository.users.first())
        assertEquals(0, cache.writes)
    }

    @Test fun replacesCacheOnSuccessUsingTheInjectedDispatcher() = runTest {
        val cache = Cache(listOf(User(1, "previous")))
        val fresh = listOf(User(2, "octocat"))
        val remote = object : UserRemote { override suspend fun fetch() = fresh }
        val repository = OfflineUserRepository(remote, cache, StandardTestDispatcher(testScheduler))
        repository.refresh()
        assertEquals(fresh, repository.users.first())
        assertEquals(1, cache.writes)
    }

    @Test fun failedFetchLeavesTheCacheUntouched() = runTest {
        val saved = listOf(User(1, "local"))
        val cache = Cache(saved)
        val remote = object : UserRemote {
            override suspend fun fetch(): List<User> = throw IOException("Offline")
        }
        val repository = OfflineUserRepository(remote, cache, StandardTestDispatcher(testScheduler))
        assertTrue(runCatching { repository.refresh() }.exceptionOrNull() is IOException)
        assertEquals(saved, repository.users.first())
        assertEquals(0, cache.writes)
    }
}
