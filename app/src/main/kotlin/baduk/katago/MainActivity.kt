package baduk.katago

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlin.time.DurationUnit

class MainActivity : ComponentActivity() {

    private val model: BenchmarkViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Phones slow down when the screen turns off, which would spoil the measure.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Surface(Modifier.fillMaxSize()) { BenchmarkScreen(model) }
            }
        }
    }
}

@Composable
private fun BenchmarkScreen(model: BenchmarkViewModel) {
    // Few file managers know the type of the networks, so every file is offered.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(model::choose)
    }
    val idle = model.activity == null
    Column(
        Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
        if (model.available.isEmpty()) Text(stringResource(R.string.no_network))
        for (file in model.available) {
            NetworkRow(file.name, selected = file == model.network, enabled = idle) { model.select(file) }
        }
        for (network in Network.entries.filter { model.available.none { file -> file.name == it.fileName } }) {
            OutlinedButton(onClick = { model.download(network) }, enabled = idle) {
                Text(stringResource(network.label, network.megabytes))
            }
        }
        OutlinedButton({ picker.launch(arrayOf("*/*")) }, enabled = idle) {
            Text(stringResource(R.string.choose_network))
        }
        Button(model::measure, enabled = idle && model.network != null) {
            Text(stringResource(R.string.measure))
        }
        model.startup?.let { Text(stringResource(R.string.started, it.toDouble(DurationUnit.SECONDS))) }
        for ((visits, threads, move, duration) in model.timings) {
            Text(stringResource(R.string.move, visits, threads, duration.toDouble(DurationUnit.SECONDS), move))
        }
        // Only the download uses the percentage.
        model.activity?.let { Text(stringResource(it, model.progress)) }
        model.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun NetworkRow(name: String, selected: Boolean, enabled: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier.selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected, onClick = null, enabled = enabled)
        Text(name)
    }
}
