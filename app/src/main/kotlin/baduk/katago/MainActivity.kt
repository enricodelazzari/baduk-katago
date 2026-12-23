package baduk.katago

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.time.DurationUnit

class MainActivity : ComponentActivity() {

    private val model: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Otherwise Android draws a white strip behind its three buttons.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false
        // A download could stop if the phone went to sleep.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            AppTheme {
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
fun MainScreen(model: MainViewModel, onLicenses: () -> Unit) {
    Column(
        Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.app_name),
            Modifier.fillMaxWidth().padding(16.dp),
            style = MaterialTheme.typography.displaySmall,
        )
        StatusBand(model)
        Column(Modifier.widthIn(max = 640.dp)) {
            Actions(model)
            if (model.progress == null) Networks(model)
            HorizontalDivider()
            Versions(model)
            HorizontalDivider()
            Text(
                stringResource(R.string.licenses),
                Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onLicenses).padding(16.dp, 18.dp),
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

/** Whether KataGo can play, all the width of the screen as in the problems of Baduk. */
@Composable
private fun StatusBand(model: MainViewModel) {
    val progress = model.progress
    val error = model.error?.takeIf { it.message != R.string.check_failed }
    val isReady = progress == null && error == null && model.missing.isEmpty() && !model.isTesting
    val (text, background) = when {
        progress != null -> stringResource(R.string.downloading, progress) to null
        model.isTesting -> stringResource(R.string.testing) to null
        error != null -> stringResource(error.message) to Vermilion
        isReady -> stringResource(R.string.ready) to Green
        else -> stringResource(R.string.missing) to null
    }
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .background(background ?: MaterialTheme.colorScheme.surfaceContainerHighest)
                .heightIn(min = 60.dp)
                .padding(16.dp, 10.dp)
                // The percentage would be read aloud all the time.
                .semantics(mergeDescendants = true) { if (progress == null) liveRegion = LiveRegionMode.Polite },
            Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically,
        ) {
            val color = if (background == null) MaterialTheme.colorScheme.onSurface else Color.White
            if (isReady) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(28.dp), color)
            if (error != null && background != null) Icon(painterResource(R.drawable.ic_close), null, Modifier.size(28.dp), color)
            Text(text, color = color, style = MaterialTheme.typography.titleLarge)
        }
        if (progress != null) LinearProgressIndicator({ progress / 100f }, Modifier.fillMaxWidth(), gapSize = 0.dp, drawStopIndicator = {})
    }
}

/** What can be done now, under the band. */
@Composable
private fun Actions(model: MainViewModel) = Column(Modifier.padding(16.dp), Arrangement.spacedBy(14.dp)) {
    val error = model.error?.takeIf { it.message != R.string.check_failed }
    error?.details?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    if (model.progress != null) return@Column
    if (model.missing.isNotEmpty()) {
        Button(model::download, Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Text(stringResource(R.string.download, model.missing.sumOf { it.megabytes }))
        }
        return@Column
    }
    if (error == null) Text(stringResource(R.string.ready_details))
    model.times?.let { (first, second) ->
        Numbers(
            stringResource(R.string.seconds, first.toDouble(DurationUnit.SECONDS)) to stringResource(R.string.test_first),
            stringResource(R.string.seconds, second.toDouble(DurationUnit.SECONDS)) to stringResource(R.string.test_second),
        )
    }
    WideOutlinedButton(model::test, enabled = !model.isTesting) { Text(stringResource(R.string.test)) }
}

@Composable
private fun Versions(model: MainViewModel) = Column(Modifier.padding(16.dp), Arrangement.spacedBy(14.dp)) {
    Text(stringResource(R.string.versions), style = MaterialTheme.typography.titleLarge)
    Numbers(KATAGO_VERSION to "KataGo", model.version to stringResource(R.string.app_name))
    val latest = model.latest
    val result = when {
        model.error?.message == R.string.check_failed -> stringResource(R.string.check_failed)
        latest == null -> null
        isNewer(latest, KATAGO_VERSION) -> stringResource(R.string.newer, latest)
        else -> stringResource(R.string.up_to_date)
    }
    if (result != null) Text(result, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    WideOutlinedButton(model::checkForUpdates, enabled = !model.isChecking) { Text(stringResource(R.string.check)) }
}

/** Large, side by side, each over its label. */
@Composable
private fun Numbers(vararg numbers: Pair<String, String>) = Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    for ((value, label) in numbers) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
            Text(value, style = MaterialTheme.typography.headlineMedium)
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** The networks on the phone, which can be deleted one by one. */
@Composable
private fun Networks(model: MainViewModel) {
    var toDelete by rememberSaveable { mutableStateOf<Network?>(null) }
    val offersStrong = !model.hasStrong && model.missing.isEmpty()
    if (model.installed.isNotEmpty()) {
        HorizontalDivider()
        Column(Modifier.padding(top = 16.dp, bottom = if (offersStrong) 16.dp else 8.dp)) {
            Text(stringResource(R.string.networks), Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleLarge)
            for (network in model.installed) NetworkRow(network, canDelete = !model.isTesting) { toDelete = network }
            if (offersStrong) {
                Column(Modifier.padding(16.dp, 8.dp, 16.dp, 0.dp), Arrangement.spacedBy(14.dp)) {
                    Text(stringResource(R.string.strong_missing))
                    WideOutlinedButton(model::downloadStrong, enabled = !model.isTesting) {
                        Text(stringResource(R.string.download, Network.STRONG.megabytes))
                    }
                }
            }
        }
    }
    toDelete?.let { network ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(stringResource(R.string.delete_network, network.label)) },
            text = {
                Text(stringResource(if (network.isOptional) R.string.delete_strong else R.string.delete_needed))
            },
            confirmButton = {
                TextButton({ model.delete(network); toDelete = null }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton({ toDelete = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun NetworkRow(network: Network, canDelete: Boolean, onDelete: () -> Unit) = Row(
    Modifier.heightIn(min = 64.dp).padding(start = 16.dp, end = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f)) {
        Text(network.label, style = MaterialTheme.typography.titleMedium)
        val use = when (network) {
            Network.NORMAL -> R.string.network_normal
            Network.HUMAN -> R.string.network_human
            Network.STRONG -> R.string.network_strong
        }
        Text(
            stringResource(R.string.network_size, stringResource(use), network.megabytes),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    IconButton(onDelete, enabled = canDelete) { Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete)) }
}

@Composable
private fun WideOutlinedButton(onClick: () -> Unit, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    val color = MaterialTheme.colorScheme.onSurface
    OutlinedButton(
        onClick,
        Modifier.fillMaxWidth().heightIn(min = 56.dp),
        enabled,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color),
        border = BorderStroke(2.dp, if (enabled) color else MaterialTheme.colorScheme.outlineVariant),
        content = content,
    )
}

/** The licenses of KataGo, its networks and the libraries, which must come with the app. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LicensesScreen(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val assets = LocalContext.current.assets
    // In paragraphs, because a single text this long would be slow to show.
    val paragraphs = remember { assets.open("licenses.txt").bufferedReader().use { it.readText() }.split("\n\n") }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.licenses)) },
                navigationIcon = {
                    IconButton(onClose) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) }
                },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(horizontal = 16.dp)) {
            items(paragraphs) {
                Text(it, Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
