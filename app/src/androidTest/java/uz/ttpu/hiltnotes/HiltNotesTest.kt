package uz.ttpu.hiltnotes

import android.util.Log
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.HttpException
import uz.ttpu.hiltnotes.core.NoteRepository
import uz.ttpu.hiltnotes.core.UserRepository
import uz.ttpu.hiltnotes.data.AppDatabase

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class HiltNotesTest {
    @get:Rule(order = 0) val hilt = HiltAndroidRule(this)
    @get:Rule(order = 1) val compose = createEmptyComposeRule()

    @Inject lateinit var notes: NoteRepository
    @Inject lateinit var users: UserRepository
    @Inject lateinit var database: AppDatabase
    @Inject lateinit var server: MockWebServer

    @Before fun setup() {
        assumeTrue(BuildConfig.FLAVOR == "real")
        hilt.inject()
    }

    @After fun closeFixtures() {
        if (::database.isInitialized) database.close()
        if (::server.isInitialized) server.shutdown()
    }

    @Test fun injectsTheRealRepositoryWithAnEmptyMemoryDatabase() = runBlocking<Unit> {
        assertTrue(notes.notes.first().isEmpty())
        val id = notes.add("Injected note")
        assertEquals("Injected note", notes.find(id).first()?.title)
    }

    @Test fun firstUiRunStartsEmptyAndAddsANote() = addFromEmptyScreen("First instrumented note")
    @Test fun secondUiRunAlsoStartsEmptyAndAddsANote() = addFromEmptyScreen("Second instrumented note")

    @Test fun noteIdSurvivesActivityRecreation() {
        val id = runBlocking { notes.add("Restorable note", "Detail argument") }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.onNodeWithText("Restorable note").performClick()
            compose.onNodeWithText("Back to notes").assertIsDisplayed()
            scenario.recreate()
            compose.onNodeWithText("Back to notes").assertIsDisplayed()
            compose.onNodeWithText("Detail argument").assertIsDisplayed()
            assertEquals("Restorable note", runBlocking { notes.find(id).first()?.title })
        }
    }

    @Test fun nestedDestinationsShareDraftAndLeaveTheGraph() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Two-step draft").performClick()
            compose.onNodeWithText("Draft note title").performTextInput("Shared title")
            compose.onNodeWithText("Next").performClick()
            compose.onNodeWithText("Shared title").assertIsDisplayed()
            compose.onNodeWithText("Draft note body").performTextInput("Shared body")
            compose.onNodeWithText("Save draft").performClick()
            compose.onNodeWithText("Shared title").assertIsDisplayed()
            assertEquals("Shared body", runBlocking { notes.notes.first().single().body })
        }
    }

    @Test fun mockNetworkReplacesTheCacheAnd404KeepsIt() = runBlocking<Unit> {
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody("""[{"id":9,"login":"local-octocat"}]"""))
        server.enqueue(MockResponse().setResponseCode(404))
        users.refresh()
        assertEquals("/users", server.takeRequest().path)
        assertEquals(listOf("local-octocat"), users.users.first().map { it.login })
        val failure = runCatching { users.refresh() }.exceptionOrNull() as? HttpException
        assertEquals(404, failure?.code())
        assertEquals(listOf("local-octocat"), users.users.first().map { it.login })
    }

    @Test fun scopesRespectTheActivityAndViewModelLifetimes() {
        ActivityScenario.launch(MainActivity::class.java).use { first ->
            lateinit var activityBefore: ScopeIds
            lateinit var modelBefore: ScopeIds
            first.onActivity {
                activityBefore = it.ids()
                modelBefore = it.modelIds()
                assertTrue(it.first !== it.second)
                assertEquals(activityBefore.retained, modelBefore.retained)
            }
            first.recreate()
            first.onActivity {
                assertNotEquals(activityBefore.unscoped, it.ids().unscoped)
                assertEquals(activityBefore.retained, it.ids().retained)
                assertEquals(activityBefore.app, it.ids().app)
                assertEquals(modelBefore, it.modelIds())
                Log.i("HiltLabTest", "First before=$activityBefore, after=${it.ids()}, model=${it.modelIds()}")
            }
            ActivityScenario.launch(ScopeActivity::class.java).use { second ->
                second.onActivity {
                    assertEquals(activityBefore.app, it.ids().app)
                    assertNotEquals(activityBefore.retained, it.ids().retained)
                    assertNotEquals(modelBefore.model, it.modelIds().model)
                    Log.i("HiltLabTest", "Second activity ${it.ids()}, model ${it.modelIds()}")
                }
            }
        }
    }

    @Test fun injectedBroadcastReceiverReportsDelivery() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("DI lab").performClick()
            compose.onNodeWithText("Send lab broadcast").performClick()
            compose.waitUntil(timeoutMillis = 5_000) {
                compose.onAllNodes(androidx.compose.ui.test.hasText("Lab broadcast received and logged."))
                    .fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Lab broadcast received and logged.").assertIsDisplayed()
        }
    }

    private fun addFromEmptyScreen(text: String) {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("No notes yet.").assertIsDisplayed()
            compose.onNodeWithText("Note title").performTextInput(text)
            compose.onNodeWithText("Add note").performClick()
            compose.onNodeWithText(text).assertIsDisplayed()
            assertEquals(listOf(text), runBlocking { notes.notes.first().map { it.title } })
        }
    }
}
