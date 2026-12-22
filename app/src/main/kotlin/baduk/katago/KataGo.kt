package baduk.katago

import android.content.Context
import java.io.File
import java.io.IOException

/** The files of KataGo on this phone. */
class Installation(private val context: Context) {

    private val folder = context.filesDir
    private val networks = File(folder, "networks")

    /** The networks still to be downloaded. */
    fun missing(): List<Network> = Network.entries.filterNot { file(it).exists() }

    fun file(network: Network) = File(networks, network.fileName)

    /** Makes room for the networks: those of older versions are no longer needed. */
    fun prepareFolder() {
        networks.mkdirs()
        val wanted = Network.entries.map { it.fileName }
        networks.listFiles().orEmpty().filter { it.name !in wanted }.forEach(File::delete)
    }

    fun start(): Engine {
        if (missing().isNotEmpty()) throw IOException("The networks are missing")
        val config = File(folder, "engine.cfg")
        context.assets.open("engine.cfg").use { input -> config.outputStream().use(input::copyTo) }
        // Android only runs programs installed with the app: see app/build.gradle.kts.
        val program = File(context.applicationInfo.nativeLibraryDir, "libkatago.so")
        return Engine(kataGo(program, file(Network.NORMAL), file(Network.HUMAN), config, folder), folder)
    }
}

/** The command that starts KataGo. */
fun kataGo(program: File, normal: File, human: File, config: File, folder: File): List<String> = listOf(
    program.path, "gtp", "-model", normal.path, "-human-model", human.path,
    "-config", config.path, "-override-config", "homeDataDir=${folder.path}",
)

/** KataGo's own play, without imitating people: far stronger than all the other levels. */
private const val STRONGEST = "KataGo"

/** From 20 kyu to 9 dan, the ranks that the human network knows. */
val LEVELS: List<String> = (20 downTo 1).map { "${it}k" } + (1..9).map { "${it}d" } + STRONGEST

/** How KataGo searches: when it imitates people the search only judges, so it is kept simple. */
private fun search(visits: Int, threads: Int, isRefined: Boolean) = mapOf(
    "maxVisits" to "$visits",
    "numSearchThreads" to "$threads",
    "useNoisePruning" to "$isRefined",
    "useUncertainty" to "$isRefined",
    "useLcbForSelection" to "$isRefined",
    "subtreeValueBiasFactor" to if (isRefined) "0.45" else "0",
)

/** Sets the [level], sends the [commands], one per line, and returns the last answer. */
fun Engine.run(level: String, commands: String): String {
    require(level in LEVELS) { "Unknown level: $level" }
    val strongest = level == STRONGEST
    val settings = search(visits = 40, threads = 2, isRefined = false) + mapOf(
        "humanSLProfile" to if (strongest) "rank_9d" else "rank_$level",
        "humanSLChosenMoveProp" to if (strongest) "0" else "1",
        // People do not always play their best move; KataGo nearly does.
        "chosenMoveTemperatureEarly" to if (strongest) "0.2" else "0.85",
        "chosenMoveTemperature" to if (strongest) "0.1" else "0.70",
    )
    return send(settings, commands)
}

/** Like [run], for the analysis: without the human network, which would only slow it down. */
fun Engine.analyze(commands: String): String =
    send(search(visits = 50, threads = 4, isRefined = true) + ("humanSLProfile" to ""), commands)

private fun Engine.send(settings: Map<String, String>, commands: String): String {
    for ((name, value) in settings) send("kata-set-param $name $value".trim())
    return commands.lines().filter { it.isNotBlank() }.map(::send).last()
}
