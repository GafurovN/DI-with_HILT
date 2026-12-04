package uz.ttpu.hiltnotes

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.scopes.ActivityRetainedScoped
import dagger.hilt.android.scopes.ViewModelScoped
import dagger.hilt.components.SingletonComponent
import java.io.IOException
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import uz.ttpu.hiltnotes.core.Logger

@Singleton
class LogcatLogger @Inject constructor() : Logger {
    override fun log(message: String) {
        Log.i("HiltLab", message)
    }
}

@Singleton
class FileLogger @Inject constructor(@ApplicationContext private val context: Context) : Logger {
    private val writer = Executors.newSingleThreadExecutor()
    override fun log(message: String) {
        writer.execute {
            try {
                context.filesDir.resolve("hilt-notes.log").appendText(message + "\n")
            } catch (failure: IOException) {
                Log.w("HiltLab", "Couldn’t write the lab log", failure)
            }
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class LoggingModule {
    @Binds abstract fun logger(impl: LogcatLogger): Logger
}

class C @Inject constructor(logger: Logger) {
    init { logger.log("constructed C") }
}

class B @Inject constructor(val c: C, logger: Logger) {
    init { logger.log("constructed B") }
}

class A @Inject constructor(val b: B, logger: Logger) {
    init { logger.log("constructed A") }
}

private val unscopedCount = AtomicInteger()
private val singletonCount = AtomicInteger()
private val retainedCount = AtomicInteger()
private val viewModelCount = AtomicInteger()

class TransientObject @Inject constructor() {
    val id = unscopedCount.incrementAndGet()
}

@Singleton
class AppObject @Inject constructor() {
    val id = singletonCount.incrementAndGet()
}

@ActivityRetainedScoped
class RetainedObject @Inject constructor() {
    val id = retainedCount.incrementAndGet()
}

@ViewModelScoped
class ModelObject @Inject constructor() {
    val id = viewModelCount.incrementAndGet()
}

data class ScopeIds(val unscoped: Int, val app: Int, val retained: Int, val model: Int? = null)

@HiltViewModel
class ScopeViewModel @Inject constructor(
    unscoped: TransientObject,
    app: AppObject,
    retained: RetainedObject,
    model: ModelObject
) : ViewModel() {
    val ids = ScopeIds(unscoped.id, app.id, retained.id, model.id)
}

@Singleton
class LabEvents @Inject constructor() {
    private val event = MutableStateFlow("No lab broadcast received.")
    val last = event.asStateFlow()
    fun delivered() { event.value = "Lab broadcast received and logged." }
}

abstract class LabReceiverBase : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Unit
}

@AndroidEntryPoint
class LabReceiver : LabReceiverBase() {
    @Inject lateinit var logger: Logger
    @Inject lateinit var events: LabEvents

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION) {
            logger.log("LabReceiver handled the explicit broadcast")
            events.delivered()
        }
    }

    companion object {
        const val ACTION = "uz.ttpu.hiltnotes.LAB_BROADCAST"
    }
}

@AndroidEntryPoint
class ScopeActivity : ComponentActivity() {
    @Inject lateinit var unscoped: TransientObject
    @Inject lateinit var appObject: AppObject
    @Inject lateinit var retained: RetainedObject
    @Inject lateinit var logger: Logger

    fun ids() = ScopeIds(unscoped.id, appObject.id, retained.id)
    fun modelIds() = ViewModelProvider(this)[ScopeViewModel::class.java].ids

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val activity = ids()
        val model = modelIds()
        logger.log("ScopeActivity activity=$activity, viewModel=$model")
        setContent {
            MaterialTheme {
                Scaffold { insets ->
                    Column(Modifier.fillMaxSize().padding(insets).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Second activity", style = MaterialTheme.typography.headlineSmall)
                        Text("Activity: $activity")
                        Text("ViewModel: $model")
                    }
                }
            }
        }
    }
}
