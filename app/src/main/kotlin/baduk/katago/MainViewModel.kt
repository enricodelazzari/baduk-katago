package baduk.katago

import android.app.Application
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.time.Duration
import kotlin.time.TimeSource
import kotlin.time.measureTime

/** What went wrong, with the technical [details], which are not translated. */
class Failure(@param:StringRes val message: Int, val details: String?)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val installation = Installation(application)

    /** The networks still to be downloaded: when there are none, KataGo is ready. */
    var missing by mutableStateOf(installation.missing())
        private set

    /** Whether the network for the deep analysis is there too. */
    var hasStrong by mutableStateOf(installation.has(Network.STRONG))
        private set

    /** The percentage of the download, or null when there is none. */
    var progress by mutableStateOf<Int?>(null)
        private set
    var isTesting by mutableStateOf(false)
        private set

    /** How long the first two moves took. */
    var times by mutableStateOf<Pair<Duration, Duration>?>(null)
        private set
    var error by mutableStateOf<Failure?>(null)
        private set

    fun download() = download(missing)

    fun downloadStrong() = download(listOf(Network.STRONG))

    private fun download(networks: List<Network>) {
        if (progress != null) return
        progress = 0
        error = null
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    installation.prepareFolder()
                    val total = networks.sumOf { it.megabytes }
                    var done = 0
                    for (network in networks) {
                        download(network.url, network.sha256, installation.file(network)) {
                            progress = (done * 100 + network.megabytes * it) / total
                        }
                        done += network.megabytes
                    }
                }
            } catch (e: IOException) {
                error = Failure(R.string.download_failed, e.message)
            } finally {
                missing = installation.missing()
                hasStrong = installation.has(Network.STRONG)
                progress = null
            }
        }
    }

    fun test() {
        if (isTesting) return
        isTesting = true
        error = null
        times = null
        viewModelScope.launch {
            try {
                times = withContext(Dispatchers.IO) {
                    val beginning = TimeSource.Monotonic.markNow()
                    installation.start().use { engine ->
                        engine.run("10k", "genmove B")
                        beginning.elapsedNow() to measureTime { engine.run("10k", "genmove W") }
                    }
                }
            } catch (e: IOException) {
                error = Failure(R.string.test_failed, e.message)
            } finally {
                isTesting = false
            }
        }
    }
}
