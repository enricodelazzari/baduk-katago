package baduk.katago

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.time.Duration
import kotlin.time.measureTime

class BenchmarkViewModel(private val app: Application) : AndroidViewModel(app) {

    private val folder = app.filesDir
    private val networks = File(folder, "networks").apply { mkdirs() }

    /** The networks on the phone, the last added first. */
    var available by mutableStateOf(findNetworks())
        private set
    var network by mutableStateOf(available.firstOrNull())
        private set
    var progress by mutableIntStateOf(0)
        private set

    /** What is going on, or null when idle. */
    @get:StringRes
    var activity by mutableStateOf<Int?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var startup by mutableStateOf<Duration?>(null)
        private set
    val timings = mutableStateListOf<Timing>()

    @Volatile
    private var engine: Engine? = null

    fun select(file: File) {
        network = file
    }

    fun download(wanted: Network) = run(R.string.downloading) {
        progress = 0
        val file = File(networks, wanted.fileName)
        withContext(Dispatchers.IO) { download(wanted.url, wanted.sha256, file) { progress = it } }
        added(file)
    }

    private fun added(file: File) {
        available = findNetworks()
        network = file
    }

    private fun findNetworks(): List<File> =
        networks.listFiles().orEmpty().filter { it.name.endsWith(SUFFIX) }.sortedByDescending(File::lastModified)

    fun choose(uri: Uri) = run(R.string.copying) {
        val name = displayName(uri)
        // KataGo tells the format from the end of the name.
        if (name == null || !name.endsWith(SUFFIX)) throw IOException(app.getString(R.string.wrong_file))
        val file = File(networks, File(name).name)
        withContext(Dispatchers.IO) {
            val copy = File(networks, "copy")
            val source = app.contentResolver.openInputStream(uri) ?: throw IOException(name)
            source.use { input -> copy.outputStream().use(input::copyTo) }
            if (!copy.renameTo(file)) throw IOException(name)
        }
        added(file)
    }

    fun measure() = run(R.string.starting) {
        val network = network ?: return@run
        withContext(Dispatchers.IO) {
            val config = File(folder, "engine.cfg")
            app.assets.open("engine.cfg").use { input -> config.outputStream().use(input::copyTo) }
            val program = File(app.applicationInfo.nativeLibraryDir, "libkatago.so")
            val cores = Runtime.getRuntime().availableProcessors()
            Engine(kataGo(program, network, config, folder, cores), folder).use { started ->
                engine = started
                // The first answer comes once the network is loaded.
                startup = measureTime { started.send("name") }
                activity = R.string.thinking
                benchmark(started, cores) { timings += it }
            }
        }
    }

    private fun run(@StringRes what: Int, action: suspend () -> Unit) {
        if (activity != null) return
        activity = what
        error = null
        startup = null
        timings.clear()
        viewModelScope.launch {
            try {
                action()
            } catch (e: IOException) {
                error = e.message
            } finally {
                engine = null
                activity = null
            }
        }
    }

    private fun displayName(uri: Uri): String? =
        app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }

    /** Reading from the engine cannot be cancelled, so it is stopped for good. */
    override fun onCleared() {
        engine?.close()
    }

    private companion object {
        const val SUFFIX = ".bin.gz"
    }
}
