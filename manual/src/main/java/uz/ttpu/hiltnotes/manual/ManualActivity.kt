package uz.ttpu.hiltnotes.manual

import android.app.Application
import android.content.Context
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import kotlinx.coroutines.Dispatchers
import uz.ttpu.hiltnotes.data.AppDatabase
import uz.ttpu.hiltnotes.data.NetworkModule
import uz.ttpu.hiltnotes.data.OfflineUserRepository
import uz.ttpu.hiltnotes.data.RetrofitUserRemote
import uz.ttpu.hiltnotes.data.RoomNoteRepository
import uz.ttpu.hiltnotes.data.RoomUserCache
import uz.ttpu.hiltnotes.feature.DetailScreen
import uz.ttpu.hiltnotes.feature.NoteDetailViewModel
import uz.ttpu.hiltnotes.feature.NotesScreen
import uz.ttpu.hiltnotes.feature.NotesViewModel
import uz.ttpu.hiltnotes.feature.UsersScreen
import uz.ttpu.hiltnotes.feature.UsersViewModel

class ManualApp : Application() {
    val container by lazy { AppContainer(applicationContext) }
}

class AppContainer(context: Context) {
    private val counts = linkedMapOf<String, Int>()
    val creations: Map<String, Int> get() = counts.toMap()

    private val client = create("OkHttpClient") { NetworkModule.apiClient() }
    private val retrofit = create("Retrofit") { NetworkModule.retrofit(client, "https://api.github.com/") }
    private val service = create("GitHubService") { NetworkModule.service(retrofit) }
    private val database = create("AppDatabase") {
        Room.databaseBuilder(context, AppDatabase::class.java, "manual-notes.db").build()
    }
    private val dao = create("NoteDao") { database.noteDao() }

    val notes = create("NoteRepository") { RoomNoteRepository(dao) }
    val users = create("UserRepository") {
        OfflineUserRepository(RetrofitUserRemote(service), RoomUserCache(database), Dispatchers.IO)
    }

    private fun <T> create(name: String, factory: () -> T): T = factory().also {
        val count = counts.getOrDefault(name, 0) + 1
        counts[name] = count
        println("ManualLab: created $name ($count)")
        Log.i("ManualLab", "created $name ($count)")
    }
}

class ManualActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as ManualApp).container
        val factories = viewModelFactory {
            initializer { NotesViewModel(container.notes) }
            initializer { UsersViewModel(container.users) }
        }
        setContent {
            var screen by rememberSaveable { mutableStateOf("Notes") }
            var detailId by rememberSaveable { mutableStateOf<Long?>(null) }

            MaterialTheme {
                Scaffold { insets ->
                    Column(Modifier.padding(insets)) {
                        Text("Manual DI Notes", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(20.dp))
                        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (page in listOf("Notes", "GitHub", "Objects")) {
                                FilterChip(selected = page == screen, onClick = { screen = page; detailId = null }, label = { Text(page) })
                            }
                        }
                        val noteId = detailId
                        when {
                            screen == "Notes" && noteId != null -> {
                                val detail: NoteDetailViewModel = viewModel(
                                    key = "manual-note-$noteId",
                                    factory = viewModelFactory {
                                        initializer { NoteDetailViewModel(SavedStateHandle(mapOf("noteId" to noteId)), container.notes) }
                                    }
                                )
                                DetailScreen(detail) { detailId = null }
                            }
                            screen == "Notes" -> NotesScreen(viewModel(factory = factories), openNote = { detailId = it })
                            screen == "GitHub" -> UsersScreen(viewModel(factory = factories))
                            else -> Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                for ((name, count) in container.creations) Text("$name created $count time(s)")
                            }
                        }
                    }
                }
            }
        }
    }
}
