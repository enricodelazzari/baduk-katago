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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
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
        Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.app_name),
            Modifier.padding(top = 8.dp, bottom = 12.dp),
            style = MaterialTheme.typography.displaySmall,
        )
        val progress = model.progress
        if (progress != null) {
            Section(stringResource(R.string.downloading, progress)) {
                LinearProgressIndicator({ progress / 100f }, Modifier.fillMaxWidth())
            }
        } else if (model.missing.isNotEmpty()) {
            Section(stringResource(R.string.missing)) {
                Button(model::download, Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.download, model.missing.sumOf { it.megabytes }))
                }
            }
        } else {
            Section(stringResource(R.string.ready)) {
                WideOutlinedButton(model::test, enabled = !model.isTesting) { Text(stringResource(R.string.test)) }
                if (model.isTesting) Text(stringResource(R.string.testing))
                model.times?.let { (first, second) ->
                    Text(stringResource(R.string.tested, first.toDouble(DurationUnit.SECONDS), second.toDouble(DurationUnit.SECONDS)))
                }
            }
            if (!model.hasStrong) {
                Section(stringResource(R.string.strong_missing)) {
                    WideOutlinedButton(model::downloadStrong) {
                        Text(stringResource(R.string.download, Network.STRONG.megabytes))
                    }
                }
            }
        }
        if (progress == null && model.installed.isNotEmpty()) Networks(model)
        Section(stringResource(R.string.versions)) {
            Text("Baduk KataGo ${model.version}\nKataGo $KATAGO_VERSION")
            WideOutlinedButton(model::checkForUpdates, enabled = !model.isChecking) {
                Text(stringResource(R.string.check))
            }
            model.latest?.let {
                Text(
                    if (isNewer(it, KATAGO_VERSION)) stringResource(R.string.newer, it)
                    else stringResource(R.string.up_to_date),
                )
            }
        }
        model.error?.let { error ->
            Text(
                stringResource(error.message),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.titleMedium,
            )
            error.details?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        TextButton(onLicenses, contentPadding = PaddingValues(0.dp)) { Text(stringResource(R.string.licenses)) }
    }
}

/** The networks on the phone, which can be deleted one by one. */
@Composable
private fun Networks(model: MainViewModel) {
    var toDelete by rememberSaveable { mutableStateOf<Network?>(null) }
    Section(stringResource(R.string.networks)) {
        for (network in model.installed) {
            Row(verticalAlignment = Alignment.CenterVertically) {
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
                IconButton({ toDelete = network }, enabled = !model.isTesting) {
                    Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete))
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

/** A part of KataGo, with its state and what can be done about it. */
@Composable
private fun Section(text: String, content: @Composable ColumnScope.() -> Unit) = Surface(
    Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(text, style = MaterialTheme.typography.bodyLarge)
        content()
    }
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
