package baduk.katago

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlin.time.DurationUnit

class MainActivity : ComponentActivity() {

    private val model: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // A download could stop if the phone went to sleep.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    var readingLicenses by rememberSaveable { mutableStateOf(false) }
                    if (readingLicenses) LicensesScreen { readingLicenses = false }
                    else MainScreen(model) { readingLicenses = true }
                }
            }
        }
    }
}

@Composable
private fun MainScreen(model: MainViewModel, onLicenses: () -> Unit) {
    Column(
        Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
        val progress = model.progress
        if (progress != null) {
            Text(stringResource(R.string.downloading, progress))
            LinearProgressIndicator({ progress / 100f }, Modifier.fillMaxWidth())
        } else if (model.missing.isNotEmpty()) {
            Text(stringResource(R.string.missing))
            Button(model::download) {
                Text(stringResource(R.string.download, model.missing.sumOf { it.megabytes }))
            }
        } else {
            Text(stringResource(R.string.ready))
            OutlinedButton(model::test, enabled = !model.isTesting) { Text(stringResource(R.string.test)) }
            if (model.hasStrong) {
                Text(stringResource(R.string.strong_ready))
            } else {
                Text(stringResource(R.string.strong_missing))
                OutlinedButton(model::downloadStrong) {
                    Text(stringResource(R.string.download, Network.STRONG.megabytes))
                }
            }
        }
        if (model.isTesting) Text(stringResource(R.string.testing))
        model.times?.let { (first, second) ->
            Text(stringResource(R.string.tested, first.toDouble(DurationUnit.SECONDS), second.toDouble(DurationUnit.SECONDS)))
        }
        model.error?.let { error ->
            Text(stringResource(error.message), color = MaterialTheme.colorScheme.error)
            error.details?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        TextButton(onLicenses) { Text(stringResource(R.string.licenses)) }
    }
}

/** The licenses of KataGo, its networks and the libraries, which must come with the app. */
@Composable
private fun LicensesScreen(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val assets = LocalContext.current.assets
    // In paragraphs, because a single text this long would be slow to show.
    val paragraphs = remember { assets.open("licenses.txt").bufferedReader().use { it.readText() }.split("\n\n") }
    LazyColumn(Modifier.safeDrawingPadding().padding(horizontal = 24.dp)) {
        items(paragraphs) {
            Text(it, Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.bodySmall)
        }
    }
}
