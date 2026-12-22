package baduk.katago

import android.content.Context
import java.io.File
import java.io.IOException

/** The files of KataGo on this phone. */
class Installation(private val context: Context) {

    private val folder = context.filesDir
    private val networks = File(folder, "networks")

    /** The networks still to be downloaded before KataGo can play. */
    fun missing(): List<Network> = Network.entries.filterNot { it.isOptional || has(it) }

    fun has(network: Network): Boolean = file(network).exists()

    fun file(network: Network) = File(networks, network.fileName)

    /** Makes room for the networks: those of older versions are no longer needed. */
    fun prepareFolder() {
        networks.mkdirs()
        val wanted = Network.entries.map { it.fileName }
        networks.listFiles().orEmpty().filter { it.name !in wanted }.forEach(File::delete)
    }

    /** The networks on the phone. */
    fun installed(): List<Network> = Network.entries.filter(::has)

    fun delete(network: Network) {
        file(network).delete()
    }

    /** Starts KataGo to play or, if [isDeep], for the deep analysis. */
    fun start(isDeep: Boolean = false): Engine {
        val network = if (isDeep) Network.STRONG else Network.NORMAL
        val human = if (isDeep) null else Network.HUMAN
        if (!has(network) || human != null && !has(human)) throw IOException("The networks are missing")
        val config = File(folder, "engine.cfg")
        context.assets.open("engine.cfg").use { input -> config.outputStream().use(input::copyTo) }
        // Android only runs programs installed with the app: see app/build.gradle.kts.
        val program = File(context.applicationInfo.nativeLibraryDir, "libkatago.so")
        return Engine(kataGo(program, file(network), human?.let(::file), config, folder), folder)
    }
}

/** The command that starts KataGo; without the [human] network it can only analyze. */
fun kataGo(program: File, network: File, human: File?, config: File, folder: File): List<String> = buildList {
    add(program.path)
    add("gtp")
    addAll(listOf("-model", network.path))
    if (human != null) addAll(listOf("-human-model", human.path))
    addAll(listOf("-config", config.path))
    val settings = listOf("homeDataDir=${folder.path}") + if (human == null) emptyList() else HUMAN_SETTINGS
    addAll(listOf("-override-config", settings.joinToString(",")))
}

/** Not in engine.cfg, because KataGo refuses them without the human network. */
private val HUMAN_SETTINGS = listOf(
    "humanSLProfile=rank_10k",
    "humanSLChosenMoveProp=1.0",
    "humanSLChosenMoveIgnorePass=true",
    "humanSLChosenMovePiklLambda=100000000",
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
