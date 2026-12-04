package uz.ttpu.hiltnotes

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navigation
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import uz.ttpu.hiltnotes.core.Logger
import uz.ttpu.hiltnotes.data.DownloadConnection
import uz.ttpu.hiltnotes.feature.DetailScreen
import uz.ttpu.hiltnotes.feature.DraftViewModel
import uz.ttpu.hiltnotes.feature.EditBody
import uz.ttpu.hiltnotes.feature.EditTitle
import uz.ttpu.hiltnotes.feature.NotesScreen
import uz.ttpu.hiltnotes.feature.UsersScreen

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var logger: Logger
    @Inject lateinit var first: A
    @Inject lateinit var second: A
    @Inject lateinit var unscoped: TransientObject
    @Inject lateinit var appObject: AppObject
    @Inject lateinit var retained: RetainedObject
    @Inject lateinit var downloads: DownloadConnection
    @Inject lateinit var labEvents: LabEvents

    fun ids() = ScopeIds(unscoped.id, appObject.id, retained.id)
    fun modelIds() = ViewModelProvider(this)[ScopeViewModel::class.java].ids

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        logger.log("MainActivity logger injected. A references are equal: ${first === second}")
        val activity = ids()
        val model = modelIds()
        logger.log("MainActivity activity=$activity, viewModel=$model")
        setContent {
            MaterialTheme(
                colorScheme = if (isSystemInDarkTheme()) darkColorScheme(primary = Color(0xFFA9D8C6))
                else lightColorScheme(primary = Color(0xFF286454), surface = Color(0xFFF6FAF7))
            ) {
                HiltNotesApp(
                    lab = {
                        val broadcast by labEvents.last.collectAsStateWithLifecycle()
                        LabScreen(activity, model, downloads.timeoutMillis, broadcast,
                            openSecond = { startActivity(Intent(this, ScopeActivity::class.java)) },
                            sendBroadcast = {
                                sendBroadcast(Intent(this, LabReceiver::class.java).setAction(LabReceiver.ACTION))
                            }
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun HiltNotesApp(lab: @Composable () -> Unit) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val destinations = if (BuildConfig.DEBUG) {
        listOf("notes" to "Notes", "users" to "GitHub", "lab" to "DI lab")
    } else {
        listOf("notes" to "Notes", "users" to "GitHub")
    }

    Scaffold { insets ->
        Column(Modifier.fillMaxSize().padding(insets)) {
            Text(
                if (BuildConfig.FLAVOR == "fake") "Hilt Notes · Samples" else "Hilt Notes",
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.padding(start = 20.dp, top = 16.dp, end = 20.dp)
            )
            Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((route, label) in destinations) {
                    FilterChip(
                        selected = entry?.destination?.route == route,
                        onClick = {
                            if (entry?.destination?.route != route) {
                                nav.navigate(route) {
                                    popUpTo("notes")
                                    launchSingleTop = true
                                }
                            }
                        },
                        label = { Text(label) }
                    )
                }
            }
            NavHost(navController = nav, startDestination = "notes", modifier = Modifier.weight(1f)) {
                composable("notes") {
                    NotesScreen(
                        hiltViewModel(),
                        openNote = { nav.navigate("note/$it") },
                        openDraft = { nav.navigate("edit") }
                    )
                }
                composable("users") { UsersScreen(hiltViewModel()) }
                composable("lab") { if (BuildConfig.DEBUG) lab() }
                composable("note/{noteId}", arguments = listOf(navArgument("noteId") { type = NavType.LongType })) {
                    DetailScreen(hiltViewModel(), goBack = { nav.popBackStack() })
                }
                navigation(startDestination = "edit/title", route = "edit") {
                    composable("edit/title") { child ->
                        val parent = remember(child) { nav.getBackStackEntry("edit") }
                        val draft: DraftViewModel = hiltViewModel(parent)
                        EditTitle(draft, next = { nav.navigate("edit/body") }, cancel = { nav.popBackStack("edit", true) })
                    }
                    composable("edit/body") { child ->
                        val parent = remember(child) { nav.getBackStackEntry("edit") }
                        val draft: DraftViewModel = hiltViewModel(parent)
                        EditBody(draft, saved = { nav.popBackStack("edit", true) }, cancel = { nav.popBackStack("edit", true) })
                    }
                }
            }
        }
    }
}

@Composable
private fun LabScreen(
    activity: ScopeIds,
    model: ScopeIds,
    timeout: Int,
    event: String,
    openSecond: () -> Unit,
    sendBroadcast: () -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Scope instances", style = MaterialTheme.typography.headlineSmall)
        Text("Activity: $activity")
        Text("ViewModel: $model")
        Text("Download timeout: ${timeout / 1_000} seconds")
        Button(onClick = openSecond) { Text("Open second activity") }
        Button(onClick = sendBroadcast) { Text("Send lab broadcast") }
        Text(event)
    }
}
